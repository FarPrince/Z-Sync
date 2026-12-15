package de.kjell.zencompanion.ui.browser

import android.content.Context
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import de.kjell.zencompanion.data.BrowserHistory
import de.kjell.zencompanion.sync.HistorySyncService
import de.kjell.zencompanion.data.ClosedPages
import de.kjell.zencompanion.data.SitePermissions

/**
 * Everything websites left behind. Open pages and history are the reader's own
 * and stay. Your Zen sign-in does not live in these stores.
 */
fun clearBrowserWebsiteData(context: Context) {
    // Removal finishes later, so the jar is written once it has.
    CookieManager.getInstance().run { removeAllCookies { flush() } }
    WebStorage.getInstance().deleteAllData()
    GeolocationPermissions.getInstance().clearAll()
    WebViewDatabase.getInstance(context).apply {
        clearFormData()
        clearHttpAuthUsernamePassword()
    }
    // The cache and the accepted-certificate table are shared by every WebView,
    // so a throwaway one reaches them.
    WebView(context).apply {
        clearCache(true)
        clearSslPreferences()
        destroy()
    }
    SitePermissions.clear()
}

/** How far back "Clear Recent Data" reaches, in minutes. */
val RECENT_DATA_MINUTES = listOf(5, 15, 30, 60, 24 * 60)

/**
 * The names of the cookies [header] holds, the way `CookieManager.getCookie`
 * writes them: `name=value; name=value`.
 */
internal fun cookieNames(header: String?): List<String> =
    header.orEmpty().split(';').map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }

/**
 * The domains a cookie seen by [host] may have been set for: the host itself
 * and every parent that is still a site of its own (`a.example.com` gives
 * `a.example.com` and `example.com`). Not a bare ending such as `com`.
 */
internal fun cookieDomains(host: String): List<String> {
    val labels = host.lowercase().split('.').filter { it.isNotEmpty() }
    if (labels.size < 2) return listOf(host)
    return (0..labels.size - 2).map { labels.drop(it).joinToString(".") }
}

/**
 * Browsing history, recently closed pages and website data of the last
 * [minutes]. The web view cannot
 * tell when a site stored something, so what the sites keep goes for every
 * site opened in that time, whatever else it stored before. Site permissions,
 * open pages and your Zen data stay.
 */
fun clearRecentBrowserData(context: Context, minutes: Int) {
    val since = System.currentTimeMillis() - minutes * 60_000L
    ClosedPages.removeSince(since)
    val cleared = BrowserHistory.clearSince(since)
    // Their Zen records go too, or the next sync would bring the pages back.
    cleared.forEach { HistorySyncService.forget(context, it.guid) }
    val hosts = cleared.map { it.host }.filter { it.isNotEmpty() }.toSet()
    if (hosts.isEmpty()) return
    val cookies = CookieManager.getInstance()
    val storage = WebStorage.getInstance()
    // Hosts that share a parent expire its cookies once, not once each.
    val expiries = LinkedHashSet<Pair<String, String>>()
    hosts.forEach { host ->
        listOf("https", "http").forEach { scheme ->
            storage.deleteOrigin("$scheme://$host")
            cookieNames(cookies.getCookie("$scheme://$host")).forEach { name ->
                // A cookie is only replaced by one with the same domain and
                // path: the host's own, and one for each parent it may share.
                expiries += "$scheme://$host" to "$name=; Max-Age=0; Path=/"
                cookieDomains(host).forEach { domain ->
                    expiries += "$scheme://$host" to "$name=; Domain=$domain; Max-Age=0; Path=/"
                }
            }
        }
    }
    expiries.forEach { (url, cookie) -> cookies.setCookie(url, cookie) }
    cookies.flush()
}
