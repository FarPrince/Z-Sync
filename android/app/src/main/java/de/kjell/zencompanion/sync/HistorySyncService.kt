package de.kjell.zencompanion.sync

import android.content.Context
import de.kjell.zencompanion.data.AccountStore
import de.kjell.zencompanion.data.BrowserHistory
import de.kjell.zencompanion.data.BrowserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject

/**
 * Reads the desktop's browsing history into the phone's list and, while
 * "Sync history" is on, writes the pages opened here to the Firefox Sync
 * `history` collection (SPEC §7.7). Nothing leaves the phone with the option
 * off, and turning it on shares only the pages opened from then on.
 *
 * iOS port: `HistorySyncService` in `Shared/Data/DeviceHistory.swift`.
 */
object HistorySyncService {
    /** A sync that follows another one sooner than this is skipped, unless it is forced. */
    private const val MIN_INTERVAL_MS = 5 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = Mutex()

    @Volatile
    private var lastRunAt = 0L

    /**
     * Starts a sync in the background when the option is on and one is due.
     * Cheap to call from anywhere: a closed option, a missing account and a
     * recent sync all return at once.
     */
    fun requestSync(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        if (!isActive(app)) return
        if (!force && System.currentTimeMillis() - lastRunAt < MIN_INTERVAL_MS) return
        scope.launch {
            if (!running.tryLock()) return@launch
            try {
                lastRunAt = System.currentTimeMillis()
                AccountStore.withClient(app) { client -> sync(app, client) }
            } catch (_: Exception) {
                // The next sync tries again; the list on the phone is untouched.
            } finally {
                running.unlock()
            }
        }
    }

    /** One sync: the desktop's newest records come in, the pages opened since the last one go out. */
    internal fun sync(context: Context, client: SyncClient) {
        val cleartexts = client.getRecentRecords(ZenHistory.COLLECTION, ZenHistory.READ_LIMIT).mapNotNull { record ->
            val id = record.optString("id")
            if (id.isEmpty()) return@mapNotNull null
            val cleartext = runCatching { client.decryptRecord(ZenHistory.COLLECTION, record) }.getOrNull()
                ?: return@mapNotNull null
            // The record id also rides on the envelope; the cleartext may leave it out.
            if (cleartext.opt("id") !is String) cleartext.put("id", id)
            cleartext
        }
        val entries = mutableListOf<ZenHistory.Entry>()
        val deleted = mutableSetOf<String>()
        cleartexts.forEach { cleartext ->
            when (val decoded = ZenHistory.decode(cleartext)) {
                is ZenHistory.Decoded.Page -> entries += decoded.entry
                is ZenHistory.Decoded.Tombstone -> deleted += decoded.id
                is ZenHistory.Decoded.Dropped -> Unit
            }
        }
        // A sign-out or a switch-off while the read ran: nothing of it is kept.
        if (!isActive(context)) return
        BrowserHistory.mergeSynced(entries, deleted)
        if (ZenHistory.isWritable(client.metaGlobalPayload())) upload(context, client, entries, cleartexts)
    }

    private fun upload(
        context: Context,
        client: SyncClient,
        entries: List<ZenHistory.Entry>,
        cleartexts: List<JSONObject>,
    ) {
        val through = BrowserSettings.getHistoryUploadedThrough(context)
        val candidates = BrowserHistory.visits.value.filter { it.lastVisited > through }
        if (candidates.isEmpty()) return
        // A page the desktop read from this phone, or visited later itself, is already there.
        val remoteLast = entries.associate { it.id to (it.lastVisitedMs ?: 0L) }
        val pending = candidates
            .filter { visit -> visit.guid == null || (remoteLast[visit.guid] ?: -1L) < visit.lastVisited }
            .map { ZenHistory.LocalPage(it.url, it.title, it.lastVisited, it.guid) }
        val plan = ZenHistory.uploadPlan(pending, through, cleartexts, ZenBookmarksWriter::newBookmarkId)
        var everythingApplied = true
        val written = mutableMapOf<String, String>()
        plan.chunked(ZenHistory.MAX_RECORDS_PER_POST).forEach { chunk ->
            val appliedIds = when (val outcome = client.postRecords(ZenHistory.COLLECTION, chunk)) {
                is PostOutcome.Applied -> chunk.map { it.getString("id") }
                is PostOutcome.PartialFailure -> outcome.success.toList()
                is PostOutcome.PreconditionFailed -> emptyList()
            }
            if (appliedIds.size != chunk.size) everythingApplied = false
            chunk.filter { it.getString("id") in appliedIds }.forEach { written[it.getString("histUri")] = it.getString("id") }
        }
        if (!isActive(context)) return
        // A retry names the records that did land by the same ids.
        BrowserHistory.assignGuids(written)
        if (everythingApplied) {
            BrowserSettings.setHistoryUploadedThrough(context, candidates.maxOf { it.lastVisited })
        }
    }

    /** A page deleted on the phone: the record it was written under is tombstoned, best effort. */
    fun forget(context: Context, guid: String?) {
        val app = context.applicationContext
        if (guid == null || !isActive(app)) return
        scope.launch {
            try {
                AccountStore.withClient(app) { client ->
                    if (ZenHistory.isWritable(client.metaGlobalPayload())) {
                        client.putTombstone(ZenHistory.COLLECTION, guid)
                    }
                }
            } catch (_: Exception) {
                // The page stays in the desktop's history; the phone's list is already clean.
            }
        }
    }

    /** The account is gone: its record ids go, and pages opened while signed out are never shared. */
    fun accountEnded(context: Context) {
        BrowserSettings.setHistoryUploadedThrough(context, System.currentTimeMillis())
        BrowserHistory.forgetGuids()
    }

    private fun isActive(context: Context): Boolean =
        BrowserSettings.getSyncHistory(context) &&
            AccountStore.isSignedIn(context) &&
            !AccountStore.isDemo(context)
}
