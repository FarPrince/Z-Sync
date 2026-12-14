package de.kjell.zencompanion.data

import de.kjell.zencompanion.sync.BookmarkNode
import de.kjell.zencompanion.sync.BookmarkNodeKind
import de.kjell.zencompanion.sync.ZenSpaces

/**
 * Where an address-bar row comes from. The label says it, so a bookmark, an
 * open tab and a page from the history can sit in one list.
 *
 * iOS port: `AddressKind` in `Browser/AddressSources.swift`.
 */
enum class AddressKind(val label: String) {
    OPEN_TAB("Tab"),
    ZEN_TAB("Zen tab"),
    BOOKMARK("Bookmark"),
    HISTORY("History"),
    ACTION("Action"),
    SPACE("Space"),
}

/**
 * A word that narrows the address field to one source, as in Firefox: the
 * first word of the text, then the words to look for. The long form and the
 * short symbol do the same.
 */
enum class AddressScope(val word: String, val symbol: String, val kinds: Set<AddressKind>) {
    BOOKMARKS("@bookmarks", "*", setOf(AddressKind.BOOKMARK)),
    TABS("@tabs", "%", setOf(AddressKind.OPEN_TAB, AddressKind.ZEN_TAB)),
    HISTORY("@history", "^", setOf(AddressKind.HISTORY)),
    ACTIONS("@actions", ">", setOf(AddressKind.ACTION)),
    SPACES("@spaces", "`", setOf(AddressKind.SPACE)),
}

/** The text of the address field, split into its scope and what to look for. */
data class AddressQuery(val scope: AddressScope?, val text: String) {
    companion object {
        /**
         * A scope is the first word and nothing else: "*" or "@tabs" alone, or
         * followed by a space and the search. "100%" and "a > b" are text.
         */
        fun parse(raw: String): AddressQuery {
            val trimmed = raw.trimStart()
            val first = trimmed.takeWhile { !it.isWhitespace() }
            val scope = AddressScope.entries.firstOrNull {
                first.equals(it.word, ignoreCase = true) || first == it.symbol
            } ?: return AddressQuery(null, raw)
            return AddressQuery(scope, trimmed.drop(first.length).trim())
        }
    }
}

/**
 * One thing the address field can offer besides a search phrase: a page of
 * one of the sources, or a command. [url] is empty for a command or a space,
 * and [command] then names what the row does.
 */
data class AddressEntry(
    val kind: AddressKind,
    val title: String,
    val url: String = "",
    val command: String? = null,
) {
    /** The page's address without its scheme, as the history prints it. */
    val displayAddress: String
        get() = url.substringAfter("://", url).removePrefix("www.").removeSuffix("/")
}

/** The page commands the field can run, by their [AddressEntry.command]. */
object AddressActions {
    const val RELOAD = "reload"
    const val FIND = "find"
    const val SHARE = "share"
    const val COPY_LINK = "copyLink"
    const val DOWNLOADS = "downloads"

    /** The commands in the order they list, with the words they answer to. */
    val all: List<AddressEntry> = listOf(
        AddressEntry(AddressKind.ACTION, "Reload page", command = RELOAD),
        AddressEntry(AddressKind.ACTION, "Find in page", command = FIND),
        AddressEntry(AddressKind.ACTION, "Share page", command = SHARE),
        AddressEntry(AddressKind.ACTION, "Copy link", command = COPY_LINK),
        AddressEntry(AddressKind.ACTION, "Downloads", command = DOWNLOADS),
    )
}

/**
 * Matching the field's text against the entries of every source. Pure, so the
 * ranking is testable without a screen.
 */
object AddressSearch {
    /** Rows per source beside the history while the field searches everything. */
    const val PER_SOURCE = 2

    /** Rows once the field is narrowed to one scope: the user asked to browse it. */
    const val SCOPED_LIMIT = 8

    /**
     * The rows [entries] contribute for [query]. Without a scope only the
     * pages of the tabs and the bookmarks join in, [PER_SOURCE] of each kind,
     * and only for a real match (every typed word starts a word of the title
     * or address). With a scope its kinds list alone, all of them for empty
     * text. The page that is already open and any address listed before are
     * left out, so the first source to name a page keeps it.
     */
    fun match(entries: List<AddressEntry>, query: AddressQuery, current: String? = null): List<AddressEntry> {
        val open = historyAddress(current)
        val typed = typedWords(query.text)
        val scope = query.scope
        if (scope == null && typed.sumOf { it.length } < MINIMUM_TYPED_LETTERS) return emptyList()
        val kinds = scope?.kinds ?: UNSCOPED_KINDS
        val seen = HashSet<String>()
        val found = entries
            .filter { it.kind in kinds }
            .filter { it.url.isEmpty() || it.address() != open }
            .filter { typed.isEmpty() || it.isCloseMatch(typed) }
            .filter { it.url.isEmpty() || seen.add(it.address()) }
            .map { it to (typed.isNotEmpty() && it.namesSite(typed.first())) }
        // A site whose name starts with the text comes first; the sources keep their order.
        val ranked = found.sortedByDescending { it.second }.map { it.first }
        if (scope != null) return ranked.take(SCOPED_LIMIT)
        return ranked.groupBy { it.kind }.values.flatMap { it.take(PER_SOURCE) }
    }

    private val UNSCOPED_KINDS = setOf(AddressKind.OPEN_TAB, AddressKind.ZEN_TAB, AddressKind.BOOKMARK)

    /** The key two entries for the same page share. */
    private fun AddressEntry.address(): String = historyAddress(url) ?: url

    private fun AddressEntry.isCloseMatch(typed: List<String>): Boolean {
        val words = tokens(title) + tokens(displayAddress.substringBefore('?'))
        return typed.all { word -> words.any { it.startsWith(word) } }
    }

    private fun AddressEntry.namesSite(first: String): Boolean =
        hostOf(url).lowercase().startsWith(first) || (url.isEmpty() && title.lowercase().startsWith(first))

    /** Every bookmark of the trees, folders opened, one entry each. */
    fun bookmarkEntries(trees: Collection<List<BookmarkNode>>): List<AddressEntry> {
        val out = ArrayList<AddressEntry>()
        fun walk(nodes: List<BookmarkNode>) {
            nodes.forEach { node ->
                if (node.kind == BookmarkNodeKind.BOOKMARK && !node.url.isNullOrEmpty()) {
                    out += AddressEntry(AddressKind.BOOKMARK, node.title.ifEmpty { hostOf(node.url) }, node.url)
                }
                walk(node.children)
            }
        }
        trees.forEach(::walk)
        return out
    }

    /** The pinned and normal tabs of every space, folders opened. */
    fun zenTabEntries(spaces: List<ZenSpaces.ZenSpace>): List<AddressEntry> {
        val out = ArrayList<AddressEntry>()
        fun tab(t: ZenSpaces.ZenTab) {
            if (t.url.isNotEmpty()) out += AddressEntry(AddressKind.ZEN_TAB, t.displayTitle, t.url)
        }
        fun folder(f: ZenSpaces.ZenFolder) {
            f.tabs.forEach(::tab)
            f.subfolders?.forEach(::folder)
        }
        fun item(i: ZenSpaces.ZenItem) {
            when (i) {
                is ZenSpaces.ZenItem.Tab -> tab(i.tab)
                is ZenSpaces.ZenItem.Folder -> folder(i.folder)
                is ZenSpaces.ZenItem.Split -> Unit
            }
        }
        spaces.forEach { space ->
            space.pinned.forEach(::item)
            space.tabs.forEach(::item)
        }
        return out
    }

    /** One entry per space; [command] is the space's index, as the app selects it. */
    fun spaceEntries(spaces: List<ZenSpaces.ZenSpace>): List<AddressEntry> =
        spaces.mapIndexed { index, space ->
            AddressEntry(AddressKind.SPACE, space.name, command = index.toString())
        }
}
