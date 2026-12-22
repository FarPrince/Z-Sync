package de.kjell.zencompanion.data

import android.content.Context

/**
 * Sites whose cookies survive "Clear All" and "Clear Recent Data", so they stay
 * signed in: like the fireproofed sites of DuckDuckGo. A site covers its
 * subdomains. Browsing history is not part of it: it clears as usual.
 */
object WebsiteDataExceptions {
    private const val KEY = "website_data_exceptions"

    /**
     * The host a typed address or site stands for: no scheme, path, port or
     * `www.`, lower case. Null when nothing site-like is left.
     */
    fun normalize(input: String): String? {
        var host = input.trim().lowercase()
        host = host.substringAfter("://")
        host = host.substringBefore('/').substringBefore('?').substringBefore('#')
        host = host.substringAfterLast('@').substringBefore(':')
        host = host.removePrefix("www.").trim('.')
        if (host.isEmpty() || host.any { it.isWhitespace() }) return null
        return host
    }

    /** Whether [host] is an exception, or a subdomain of one. */
    fun covers(exceptions: Set<String>, host: String): Boolean {
        val lower = host.lowercase().removePrefix("www.")
        return exceptions.any { lower == it || lower.endsWith(".$it") }
    }

    fun all(context: Context): Set<String> =
        context.getSharedPreferences(BrowserSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet()).orEmpty().toSet()

    /** Adds a site; false when [input] is no site. */
    fun add(context: Context, input: String): Boolean {
        val host = normalize(input) ?: return false
        save(context, all(context) + host)
        return true
    }

    fun remove(context: Context, host: String) = save(context, all(context) - host)

    private fun save(context: Context, hosts: Set<String>) {
        context.getSharedPreferences(BrowserSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY, hosts)
            .apply()
    }
}
