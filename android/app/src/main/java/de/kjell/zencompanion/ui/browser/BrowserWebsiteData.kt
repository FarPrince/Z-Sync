package de.kjell.zencompanion.ui.browser

import android.content.Context
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.webkit.CookieManagerCompat
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import de.kjell.zencompanion.data.BrowserHistory
import de.kjell.zencompanion.sync.HistorySyncService
import de.kjell.zencompanion.data.ClosedPages
import de.kjell.zencompanion.data.SitePermissions
import de.kjell.zencompanion.data.WebsiteDataExceptions

/**
 * The WebView's default profile, whose stores every normal page shares, or
 * null where the WebView has a single profile only. Private pages have
 * profiles of their own and are not touched here.
 */
private fun defaultProfile(): Profile? {
    if (!PrivateBrowsing.isSupported) return null
    return runCatching {
        val store = ProfileStore.getInstance()
        store.getProfile(Profile.DEFAULT_PROFILE_NAME) ?: store.getOrCreateProfile(Profile.DEFAULT_PROFILE_NAME)
    }.getOrNull()
}

private fun cookieJar(): CookieManager = defaultProfile()?.cookieManager ?: CookieManager.getInstance()

private fun webStorage(): WebStorage = defaultProfile()?.webStorage ?: WebStorage.getInstance()

/**
 * The cookies of the sites on the exceptions list, in the form `setCookie`
 * takes back: with their attributes where the WebView tells them, and as plain
 * name and value where it does not.
 */
private fun exceptionCookies(context: Context): List<Pair<String, String>> {
    val jar = cookieJar()
    val canInspect = WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO)
    return WebsiteDataExceptions.all(context).flatMap { host ->
        listOf("https", "http").flatMap { scheme ->
            val url = "$scheme://$host"
            val cookies = if (canInspect) {
                CookieManagerCompat.getCookieInfo(jar, url)
            } else {
                jar.getCookie(url).orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }
            }
            cookies.map { url to it }
        }
    }
}

private fun restoreCookies(jar: CookieManager, cookies: List<Pair<String, String>>) {
    cookies.forEach { (url, cookie) -> jar.setCookie(url, cookie) }
    jar.flush()
}

/**
 * Everything websites left behind, except the cookies of the sites on the
 * exceptions list. Open pages and history are the reader's own and stay. Your
 * Zen sign-in does not live in these stores.
 */
fun clearBrowserWebsiteData(context: Context) {
    val jar = cookieJar()
    val kept = exceptionCookies(context)
    // Removal finishes later, so what stays is put back, and the jar written,
    // once it has.
    jar.removeAllCookies { restoreCookies(jar, kept) }
    webStorage().deleteAllData()
    (defaultProfile()?.geolocationPermissions ?: GeolocationPermissions.getInstance()).clearAll()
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
 * site opened in that time, whatever else it stored before, unless the site is
 * on the exceptions list. Site permissions, open pages and your Zen data stay.
 */
fun clearRecentBrowserData(context: Context, minutes: Int) {
    val since = System.currentTimeMillis() - minutes * 60_000L
    ClosedPages.removeSince(since)
    val cleared = BrowserHistory.clearSince(since)
    // Their Zen records go too, or the next sync would bring the pages back.
    cleared.forEach { HistorySyncService.forget(context, it.guid) }
    val exceptions = WebsiteDataExceptions.all(context)
    val hosts = cleared.map { it.host }
        .filter { it.isNotEmpty() && !WebsiteDataExceptions.covers(exceptions, it) }
        .toSet()
    if (hosts.isEmpty()) return
    val cookies = cookieJar()
    val storage = webStorage()
    // A cleared site's cookies for a shared parent domain may be a kept site's
    // too: those are put back once the rest is gone.
    val kept = exceptionCookies(context)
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
    restoreCookies(cookies, kept)
}
