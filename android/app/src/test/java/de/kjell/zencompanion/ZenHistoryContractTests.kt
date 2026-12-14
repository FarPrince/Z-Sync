package de.kjell.zencompanion

import de.kjell.zencompanion.data.BrowserVisit
import de.kjell.zencompanion.data.withSyncedHistory
import de.kjell.zencompanion.sync.ZenHistory
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract conformance for the Firefox Sync `history` collection (SPEC §7.7):
 * the decode table and the upload plan, plus the apps' own rules for folding
 * the desktop's history into the phone's list.
 */
class ZenHistoryContractTests {
    private fun fail(message: String): Nothing = throw AssertionError(message)

    /** Deep, key-order-independent JSON form with every number as a double. */
    private fun normalize(value: Any?): Any? = when {
        value == null || value === JSONObject.NULL -> null
        value is JSONObject -> value.keys().asSequence().sorted().associateWith { normalize(value.opt(it)) }
        value is JSONArray -> (0 until value.length()).map { normalize(value.opt(it)) }
        value is Number -> value.toDouble()
        else -> value
    }

    @Test
    fun decodeTableMatchesEveryCase() {
        val cases = FixtureLoader.cases("wire-history-decode-table")
        assertTrue("wire-history-decode-table has no cases", cases.length() > 0)
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val label = "wire-history-decode-table/${case.getString("id")}"
            val expect = case.getJSONObject("expect")
            val decoded = ZenHistory.decode(case.getJSONObject("input"))
            when (expect.getString("decodesAs")) {
                "tombstone" -> {
                    val tombstone = decoded as? ZenHistory.Decoded.Tombstone ?: fail("$label must be a tombstone")
                    assertEquals(label, expect.getString("id"), tombstone.id)
                }
                "dropped" -> {
                    val dropped = decoded as? ZenHistory.Decoded.Dropped ?: fail("$label must be dropped")
                    val reason = when (expect.getString("reason")) {
                        "missingId" -> ZenHistory.DropReason.MISSING_ID
                        "notWebPage" -> ZenHistory.DropReason.NOT_WEB_PAGE
                        else -> fail("$label: unknown reason")
                    }
                    assertEquals(label, reason, dropped.reason)
                }
                "entry" -> {
                    val entry = (decoded as? ZenHistory.Decoded.Page)?.entry ?: fail("$label must decode")
                    assertEquals(label, expect.getString("id"), entry.id)
                    assertEquals(label, expect.getString("url"), entry.url)
                    assertEquals(label, expect.getString("title"), entry.title)
                    assertEquals(label, expect.getInt("visitCount"), entry.visitCount)
                    if (expect.isNull("lastVisitedMs")) {
                        assertNull(label, entry.lastVisitedMs)
                    } else {
                        assertEquals(label, expect.getLong("lastVisitedMs"), entry.lastVisitedMs)
                    }
                }
                else -> fail("$label: unknown decodesAs")
            }
        }
    }

    @Test
    fun uploadPlanMatchesEveryCase() {
        val cases = FixtureLoader.cases("wire-history-upload-plan")
        assertTrue("wire-history-upload-plan has no cases", cases.length() > 0)
        for (index in 0 until cases.length()) {
            val case = cases.getJSONObject(index)
            val label = "wire-history-upload-plan/${case.getString("id")}"
            val input = case.getJSONObject("input")
            val local = input.getJSONArray("local").let { array ->
                (0 until array.length()).map {
                    val page = array.getJSONObject(it)
                    ZenHistory.LocalPage(
                        url = page.getString("url"),
                        title = page.getString("title"),
                        lastVisitedMs = page.getLong("lastVisitedMs"),
                        guid = page.optString("guid").takeIf { guid -> guid.isNotEmpty() },
                    )
                }
            }
            val remote = input.getJSONArray("remote").let { array -> (0 until array.length()).map { array.getJSONObject(it) } }
            val ids = input.getJSONArray("newIds").let { array -> (0 until array.length()).map { array.getString(it) } }.iterator()
            val plan = ZenHistory.uploadPlan(local, input.getLong("watermarkMs"), remote) { ids.next() }
            val expected = case.getJSONObject("expect").getJSONArray("records")
            assertEquals(label, normalize(expected), normalize(JSONArray(plan)))
        }
    }

    @Test
    fun writesNeedAPositiveVersionOneHistoryEngine() {
        fun meta(engines: String) = """{"storageVersion":5,"engines":$engines}"""
        assertTrue(ZenHistory.isWritable(meta("""{"history":{"version":1}}""")))
        assertFalse(ZenHistory.isWritable(null))
        assertFalse(ZenHistory.isWritable("not json"))
        assertFalse(ZenHistory.isWritable(meta("""{"history":{"version":2}}""")))
        assertFalse(ZenHistory.isWritable(meta("""{"history":{"version":"1"}}""")))
        assertFalse(ZenHistory.isWritable(meta("""{"bookmarks":{"version":2}}""")))
        assertFalse(ZenHistory.isWritable("""{"storageVersion":4,"engines":{"history":{"version":1}}}"""))
    }

    private fun entry(id: String, url: String, last: Long?, count: Int = 1, title: String = "") =
        ZenHistory.Entry(id, url, title, last, count)

    @Test
    fun aPageTheDesktopKnowsIsAddedAndAKnownOneUpdated() {
        val local = listOf(BrowserVisit("https://a.example/", "Old", 1_000L, 2, "g1"))
        val merged = withSyncedHistory(
            local,
            listOf(
                entry("g1", "https://a.example/", 5_000L, 3, "New"),
                entry("g2", "https://b.example/", 2_000L, 4, "B"),
            ),
            deleted = emptySet(),
        )
        assertEquals(
            listOf(
                BrowserVisit("https://a.example/", "New", 5_000L, 3, "g1"),
                BrowserVisit("https://b.example/", "B", 2_000L, 4, "g2"),
            ),
            merged,
        )
    }

    @Test
    fun readingTheSameRecordTwiceNeverAddsAVisit() {
        val once = withSyncedHistory(emptyList(), listOf(entry("g1", "https://a.example/", 5_000L, 3)), emptySet())
        val twice = withSyncedHistory(once, listOf(entry("g1", "https://a.example/", 5_000L, 3)), emptySet())
        assertEquals(once, twice)
    }

    @Test
    fun theLocalPageKeepsItsTitleAndNewerTime() {
        val local = listOf(BrowserVisit("https://a.example/", "Mine", 9_000L, 5))
        val merged = withSyncedHistory(local, listOf(entry("g1", "https://a.example/", 4_000L, 2, "Theirs")), emptySet())
        assertEquals(listOf(BrowserVisit("https://a.example/", "Mine", 9_000L, 5, "g1")), merged)
    }

    @Test
    fun aDeletedRecordRemovesItsPageAndOthersStay() {
        val local = listOf(
            BrowserVisit("https://a.example/", "A", 3_000L, 1, "g1"),
            BrowserVisit("https://b.example/", "B", 2_000L, 1, null),
        )
        assertEquals(
            listOf(BrowserVisit("https://b.example/", "B", 2_000L, 1, null)),
            withSyncedHistory(local, emptyList(), deleted = setOf("g1")),
        )
    }

    @Test
    fun anEntryWithoutAVisitOrAWebAddressIsSkipped() {
        val merged = withSyncedHistory(
            emptyList(),
            listOf(entry("g1", "https://a.example/", null, 0), entry("g2", "ftp://b.example/", 1_000L)),
            emptySet(),
        )
        assertTrue(merged.isEmpty())
    }
}
