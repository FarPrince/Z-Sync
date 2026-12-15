package de.kjell.zencompanion.sync

import org.json.JSONArray
import org.json.JSONObject

/**
 * The Firefox Sync `history` collection (SPEC §7.7): decoding one record and
 * planning which local pages are written back. Pure functions over cleartext
 * records, so the contract fixtures `wire-history-decode-table` and
 * `wire-history-upload-plan` can pin them without a network.
 *
 * iOS port: `ZenHistory` in `Shared/Data/DeviceHistory.swift`.
 */
object ZenHistory {
    const val COLLECTION = "history"

    /** The newest records one sync reads; the collection is too large to page through. */
    const val READ_LIMIT = 500

    /** Record ids named in one read, so the address stays short. */
    const val IDS_PER_REQUEST = 50

    const val MAX_RECORDS_PER_POST = 100

    /** Firefox's own cap on the visits one record keeps. */
    const val MAX_VISITS_PER_RECORD = 20

    /** The Places transition type of a followed link. */
    private const val LINK_VISIT_TYPE = 1

    private const val HISTORY_ENGINE_VERSION = 1.0
    private const val STORAGE_VERSION = 5.0

    /** One page of the desktop's history as the collection holds it. */
    data class Entry(
        val id: String,
        val url: String,
        val title: String,
        /** The newest counted visit, or null when the record has none. */
        val lastVisitedMs: Long?,
        val visitCount: Int,
    )

    enum class DropReason { MISSING_ID, NOT_WEB_PAGE }

    sealed interface Decoded {
        data class Page(val entry: Entry) : Decoded

        /** A delete: recognized so it is not mistaken for corruption. */
        data class Tombstone(val id: String) : Decoded

        data class Dropped(val reason: DropReason) : Decoded
    }

    /** One local page, as the upload plan sees it. */
    data class LocalPage(
        val url: String,
        val title: String,
        val lastVisitedMs: Long,
        /** The record id the page was last written under or read from. */
        val guid: String? = null,
    )

    fun decode(cleartext: JSONObject): Decoded {
        // Only the JSON boolean makes a tombstone, and it wins over every other field.
        if (cleartext.opt("deleted") == true) return Decoded.Tombstone(cleartext.optString("id"))
        val id = cleartext.opt("id") as? String
        if (id.isNullOrEmpty()) return Decoded.Dropped(DropReason.MISSING_ID)
        val url = cleartext.opt("histUri") as? String
        val scheme = url?.substringBefore(':', "")?.lowercase()
        if (url == null || (scheme != "http" && scheme != "https")) return Decoded.Dropped(DropReason.NOT_WEB_PAGE)
        val dates = countedDates(cleartext.opt("visits"))
        return Decoded.Page(
            Entry(
                id = id,
                url = url,
                title = cleartext.opt("title") as? String ?: "",
                lastVisitedMs = dates.maxOrNull()?.let(::toMilliseconds),
                visitCount = dates.size,
            ),
        )
    }

    /**
     * What the plan sends: one record for each local page newer than
     * [watermarkMs], in the given order. [remote] holds the cleartext records of
     * the last read; [newId] hands out an id for a page nothing names yet.
     */
    fun uploadPlan(
        local: List<LocalPage>,
        watermarkMs: Long,
        remote: List<JSONObject>,
        newId: () -> String,
    ): List<JSONObject> {
        val live = remote.filter { it.opt("deleted") != true && !(it.opt("id") as? String).isNullOrEmpty() }
        val byId = live.associateBy { it.getString("id") }
        val byAddress = live.filter { it.opt("histUri") is String }.associateBy { it.getString("histUri") }
        return local.filter { it.lastVisitedMs > watermarkMs }.map { page ->
            val id = page.guid ?: byAddress[page.url]?.getString("id") ?: newId()
            val base = byId[id]
            val record = if (base != null) JSONObject(base.toString()) else JSONObject()
            val title = page.title.ifEmpty { base?.opt("title") as? String ?: "" }
            val newDate = page.lastVisitedMs * 1000
            val kept = visitsOf(base?.opt("visits")).filter { it.first != newDate.toDouble() }
            val visits = (listOf(newDate.toDouble() to JSONObject().put("date", newDate).put("type", LINK_VISIT_TYPE)) + kept)
                .sortedByDescending { it.first }
                .take(MAX_VISITS_PER_RECORD)
            record
                .put("id", id)
                .put("histUri", page.url)
                .put("title", title)
                .put("visits", JSONArray(visits.map { it.second }))
        }
    }

    /**
     * The history write gate (SPEC §7.7): a positive `engines.history.version`
     * of `1` inside a `storageVersion: 5` meta/global. Anything else is read-only.
     */
    fun isWritable(metaGlobal: String?): Boolean {
        val payload = metaGlobal ?: return false
        val meta = runCatching { JSONObject(payload) }.getOrNull() ?: return false
        fun number(raw: Any?): Double? = if (raw is Number) raw.toDouble() else null
        if (meta.has("storageVersion") && number(meta.opt("storageVersion")) != STORAGE_VERSION) return false
        val engines = meta.opt("engines") as? JSONObject ?: return false
        val history = engines.opt("history") as? JSONObject ?: return false
        return number(history.opt("version")) == HISTORY_ENGINE_VERSION
    }

    /** A visit date in microseconds: a finite number above zero, or text that reads as one. */
    private fun microseconds(raw: Any?): Double? {
        val value = when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        }
        return value?.takeIf { it.isFinite() && it > 0 && it < 9.0e21 }
    }

    private fun toMilliseconds(microseconds: Double): Long = (microseconds / 1000).toLong()

    /** Every counted visit date of a record's `visits`, in microseconds. */
    private fun countedDates(visits: Any?): List<Double> = visitsOf(visits).map { it.first }

    /** The visits that count, each with its raw object so unknown fields survive a rewrite. */
    private fun visitsOf(visits: Any?): List<Pair<Double, JSONObject>> {
        val array = visits as? JSONArray ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val visit = array.opt(index) as? JSONObject ?: return@mapNotNull null
            microseconds(visit.opt("date"))?.let { it to visit }
        }
    }
}
