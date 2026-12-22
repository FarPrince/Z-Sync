package de.kjell.zencompanion.sync

import android.content.Context
import de.kjell.zencompanion.data.KeptPagesPolicy
import de.kjell.zencompanion.data.OpenPage
import de.kjell.zencompanion.data.SaveKind
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Where [OpenTabMirror] writes: Zen's normal tabs. A fake in tests; the real
 * one is [SpacesSyncService] ([OpenTabMirror.remoteFor]).
 */
interface OpenTabMirrorRemote {
    /** Adds a normal tab to [spaceId] and returns its record id. Never pins. */
    suspend fun add(url: String, title: String, spaceId: String): String
    suspend fun update(recordId: String, url: String, title: String)
    suspend fun delete(recordId: String)
}

/**
 * Keeps the pages open on this phone as normal tabs in a Zen space, when
 * "Sync open tabs" is on: a page that opens becomes a tab, the tab follows its
 * address and title, and it goes when the page closes. A page's record id is
 * saved with the page's id in [file], so a restart carries on where it was.
 *
 * Only what the mirror wrote is ever updated or removed: a tab the user made
 * in Zen is never touched. A tab the user closed in Zen is not brought back
 * for the same page. Private pages never leave the phone. iOS port:
 * `OpenTabMirror` in `Shared/Data/OpenTabMirror.swift`.
 */
class OpenTabMirror(private val file: File) {
    /** The tab written for one page. */
    data class Entry(val recordId: String, val spaceId: String, val url: String, val title: String)

    /** What a pass did, so the caller knows whether to try again. */
    enum class Outcome { DONE, RETRY, UNAVAILABLE }

    private val entries = LinkedHashMap<String, Entry>()

    /** Pages left alone for good: open before the switch went on, or closed in Zen. */
    private val released = LinkedHashSet<String>()
    private var active = false

    /** The space each page opened in, kept until its tab is written there. */
    private val seen = LinkedHashMap<String, String>()

    init {
        read()
    }

    val isActive: Boolean get() = active

    /**
     * Turns the mirror on. The pages open now stay on the phone; only pages
     * that open from now on are written, as with the history switch.
     */
    @Synchronized
    fun enable(openPageIds: Collection<String>) {
        if (active) return
        active = true
        released.addAll(openPageIds)
        write()
    }

    /** Turns the mirror off. Tabs already in Zen stay; they are no longer ours. */
    @Synchronized
    fun disable() {
        if (!active && entries.isEmpty() && released.isEmpty()) return
        active = false
        entries.clear()
        released.clear()
        seen.clear()
        write()
    }

    @Synchronized
    fun entry(pageId: String): Entry? = entries[pageId]

    /** Tabs this mirror deleted lately: a snapshot taken before may still list them. */
    private val removed = LinkedHashSet<String>()

    /** Whether a tab is one this mirror wrote, or deleted a moment ago. */
    @Synchronized
    fun isMirrorRecord(recordId: String): Boolean =
        recordId in removed || entries.values.any { it.recordId == recordId }

    /**
     * Notes the space the pages in [pageIds] opened in, the first time each is
     * seen. A tab is written a few seconds later, and the reader may have
     * swiped to another space by then: it still belongs to the first one.
     * [spaceOf] is the space a page recorded when it opened, where it has one.
     */
    @Synchronized
    fun noteSeen(
        pageIds: Collection<String>,
        spaceOf: (String) -> String? = { null },
        currentSpace: () -> String?,
    ) {
        if (!active) return
        val current = currentSpace()
        var changed = false
        for (id in pageIds) {
            if (id in entries || id in released || id in seen) continue
            seen[id] = spaceOf(id) ?: current ?: continue
            changed = true
        }
        if (seen.keys.retainAll(pageIds.toSet())) changed = true
        if (changed) write()
    }

    /**
     * One pass over the open [pages]: writes what changed since the last one.
     * [spaceFor] names the space a new tab joins, or null when none is known.
     */
    suspend fun sync(
        pages: List<OpenPage>,
        remote: OpenTabMirrorRemote,
        spaceFor: () -> String?,
    ): Outcome =
        // A newer page list must not cut a pass off after the server took a
        // write but before its record id was saved: that would leave a tab
        // nothing points at. It waits its turn instead.
        withContext(NonCancellable) { passLock.withLock { pass(pages, remote, spaceFor) } }

    private val passLock = Mutex()

    private suspend fun pass(
        pages: List<OpenPage>,
        remote: OpenTabMirrorRemote,
        spaceFor: () -> String?,
    ): Outcome {
        if (!active) return Outcome.DONE
        val wanted = pages.filter(::isMirrorable)
        val wantedIds = wanted.map { it.id }.toSet()
        var outcome = Outcome.DONE
        fun failed(error: Exception) {
            if (error is CancellationException) throw error
            if (error is SyncError.NormalTabsUnavailable) outcome = Outcome.UNAVAILABLE
            else if (outcome != Outcome.UNAVAILABLE) outcome = Outcome.RETRY
        }

        synchronized(this) {
            // A page that is gone cannot come back under its id.
            if (released.retainAll(pages.map { it.id }.toSet())) write()
        }

        // The pages that closed (or stopped qualifying) take their tab along.
        for ((pageId, entry) in snapshot()) {
            if (pageId in wantedIds) continue
            try {
                remote.delete(entry.recordId)
                noteRemoved(entry.recordId)
                forget(pageId)
            } catch (e: Exception) {
                failed(e)
            }
        }

        for (page in wanted) {
            if (outcome == Outcome.UNAVAILABLE) break
            val title = page.title.ifBlank { page.url }
            val (isReleased, known) = synchronized(this) { (page.id in released) to entries[page.id] }
            if (isReleased) continue
            try {
                if (known == null) {
                    val spaceId = synchronized(this) { seen[page.id] } ?: spaceFor() ?: continue
                    val recordId = remote.add(page.url, title, spaceId)
                    remember(page.id, Entry(recordId, spaceId, page.url, title))
                } else if (known.url != page.url || known.title != title) {
                    remote.update(known.recordId, page.url, title)
                    remember(page.id, known.copy(url = page.url, title = title))
                }
            } catch (e: SyncError.TargetMissing) {
                // Closed in Zen: it stays closed for this page.
                if (known != null) release(page.id)
                else outcome = Outcome.RETRY
            } catch (e: Exception) {
                failed(e)
            }
        }
        return outcome
    }

    @Synchronized
    private fun snapshot(): List<Pair<String, Entry>> = entries.map { it.key to it.value }

    @Synchronized
    private fun remember(pageId: String, entry: Entry) {
        entries[pageId] = entry
        seen.remove(pageId)
        write()
    }

    @Synchronized
    private fun noteRemoved(recordId: String) {
        removed.add(recordId)
        while (removed.size > RemovedKept) removed.remove(removed.first())
    }

    @Synchronized
    private fun forget(pageId: String) {
        entries.remove(pageId)
        write()
    }

    @Synchronized
    private fun release(pageId: String) {
        entries.remove(pageId)
        released.add(pageId)
        write()
    }

    private fun read() {
        val root = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return
        active = root.optBoolean("active", false)
        root.optJSONArray("entries")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val page = item.optString("page")
                val id = item.optString("id")
                if (page.isEmpty() || id.isEmpty()) continue
                entries[page] = Entry(id, item.optString("space"), item.optString("url"), item.optString("title"))
            }
        }
        root.optJSONObject("seen")?.let { o -> o.keys().forEach { k -> seen[k] = o.optString(k) } }
        root.optJSONArray("released")?.let { array ->
            for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotEmpty() }?.let(released::add)
        }
    }

    private fun write() {
        val root = JSONObject().put("active", active)
        root.put(
            "entries",
            JSONArray().also { array ->
                for ((page, e) in entries) {
                    array.put(
                        JSONObject().put("page", page).put("id", e.recordId).put("space", e.spaceId)
                            .put("url", e.url).put("title", e.title),
                    )
                }
            },
        )
        root.put("released", JSONArray(released.toList()))
        root.put("seen", JSONObject(seen as Map<*, *>))
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.path + ".tmp")
            temp.writeText(root.toString())
            if (!temp.renameTo(file)) file.writeText(root.toString())
        }
    }

    companion object {
        /** How many deleted tab ids are remembered for the sidebar. */
        private const val RemovedKept = 50

        /**
         * A page that is a tab in Zen: a web address, not private or Little Tara, not a
         * space's own tab and not the page a pin was made from (its pinned
         * copy is already in Zen).
         */
        fun isMirrorable(page: OpenPage): Boolean =
            page.syncsToSpace &&
                !page.openedFromSpace &&
                page.pinnedUrl == null &&
                KeptPagesPolicy.isWebAddress(page.url)

        /** The space a new tab joins: the last one in use if it still exists, else the first. */
        fun spaceFor(lastSpaceId: String?, spaceIds: List<String>): String? =
            lastSpaceId?.takeIf { it in spaceIds } ?: spaceIds.firstOrNull()

        @Volatile private var shared: OpenTabMirror? = null

        fun shared(context: Context): OpenTabMirror =
            shared ?: synchronized(this) {
                shared ?: OpenTabMirror(File(context.applicationContext.noBackupFilesDir, "open_tab_mirror.json"))
                    .also { shared = it }
            }

        /** The real Zen account (or the demo's cache) behind the mirror. */
        fun remoteFor(context: Context): OpenTabMirrorRemote = object : OpenTabMirrorRemote {
            override suspend fun add(url: String, title: String, spaceId: String): String =
                SpacesSyncService.addTab(
                    context = context,
                    url = url,
                    title = title,
                    spaceId = spaceId,
                    kind = SaveKind.NORMAL,
                    pinFallback = false,
                ).recordId

            override suspend fun update(recordId: String, url: String, title: String) =
                SpacesSyncService.updateTabAddress(context, recordId, url, title)

            override suspend fun delete(recordId: String) = SpacesSyncService.deleteTab(context, recordId)
        }
    }
}
