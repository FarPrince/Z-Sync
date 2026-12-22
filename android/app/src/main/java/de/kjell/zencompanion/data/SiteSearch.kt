package de.kjell.zencompanion.data

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * A site the address field can search directly, as in Zen: type its name and
 * press Tab (or tap the row), then the rest of the text is searched on that
 * site. [keyword] is a short word that starts the search at once when it is
 * followed by a space, such as "yt cats".
 */
data class SiteSearch(
    val name: String,
    val template: String,
    val keyword: String? = null,
) {
    /** The site's results page for [query]. */
    fun formatQuery(query: String): String =
        template.replace(SearchEngines.PLACEHOLDER, URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name()))

    /** The site's front page, for a search with no words yet. */
    val home: String
        get() {
            val uri = runCatching { URI(template.substringBefore('?')) }.getOrNull()
            return if (uri?.scheme != null && uri.host != null) "${uri.scheme}://${uri.host}" else template.substringBefore('?')
        }

    /** The host without `www.`, for matching a typed address. */
    private val host: String
        get() = runCatching { URI(template.substringBefore('?')).host }.getOrNull()
            ?.lowercase()?.removePrefix("www.").orEmpty()

    /** Whether [word] (lowercase, one word) names this site: its name, keyword or address. */
    internal fun isNamedBy(word: String): Boolean =
        name.lowercase().startsWith(word) ||
            keyword == word ||
            host == word.removePrefix("www.")

    companion object {
        val YOUTUBE = SiteSearch("YouTube", "https://www.youtube.com/results?search_query={query}", "yt")
        val GITHUB = SiteSearch("GitHub", "https://github.com/search?q={query}", "gh")
        val REDDIT = SiteSearch("Reddit", "https://www.reddit.com/search/?q={query}")
        val WIKIPEDIA = SiteSearch("Wikipedia", "https://en.wikipedia.org/w/index.php?search={query}", "wiki")
        val AMAZON = SiteSearch("Amazon", "https://www.amazon.com/s?k={query}")
        val STACK_OVERFLOW = SiteSearch("Stack Overflow", "https://stackoverflow.com/search?q={query}")

        val builtIn = listOf(YOUTUBE, GITHUB, REDDIT, WIKIPEDIA, AMAZON, STACK_OVERFLOW)

        /** Keywords stay rare, since a keyword followed by a space is no longer a search of the engine; the rest are found by name. */
        private val engineKeywords = mapOf("duckduckgo" to "ddg")

        fun of(engine: SearchEngine) =
            SiteSearch(engine.displayName, engine.template, engineKeywords[engine.id])
    }
}

/**
 * Which site the text of the address field starts a search on. Pure, so it is
 * testable without a screen.
 */
object SiteSearches {
    /** Fewest letters that offer a site by its name; a keyword needs no more than itself. */
    const val MINIMUM_LETTERS = 2

    /** The built-in sites, then the installed search engines the sites do not already name. */
    fun all(engines: List<SearchEngine>): List<SiteSearch> {
        val sites = SiteSearch.builtIn
        return sites + engines.map(SiteSearch::of).filter { engine -> sites.none { it.name.equals(engine.name, true) } }
    }

    /**
     * The site that [raw] names and Tab would search: one word, nothing else,
     * that starts the name of a site or is its keyword or address. The first
     * site in the list wins, so the order is the ranking.
     */
    fun offer(raw: String, sites: List<SiteSearch>): SiteSearch? {
        val word = raw.trim().lowercase()
        if (word.isEmpty() || word.any { it.isWhitespace() }) return null
        return sites.firstOrNull { site ->
            site.isNamedBy(word) && (word.length >= MINIMUM_LETTERS || site.keyword == word)
        }
    }

    /**
     * A keyword followed by a space starts the search without Tab: the site
     * and the text that stays in the field. A name alone does not, so
     * "github actions cache" is still a search of the engine.
     */
    fun keywordPill(raw: String, sites: List<SiteSearch>): Pair<SiteSearch, String>? {
        val first = raw.takeWhile { !it.isWhitespace() }
        if (first.isEmpty() || first.length == raw.length) return null
        val site = sites.firstOrNull { it.keyword != null && it.keyword == first.lowercase() } ?: return null
        return site to raw.drop(first.length + 1)
    }
}
