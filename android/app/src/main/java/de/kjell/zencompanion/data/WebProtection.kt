package de.kjell.zencompanion.data

import java.net.URLDecoder

/**
 * What "Web tracking protection" can do. Each has its own switch in Settings;
 * a site turned off from the browser menu (the ads and trackers switch) skips
 * all of them. Third-party cookies are the one WebKit already blocks on iOS,
 * so only Android has a switch for it.
 *
 * iOS port: `WebProtection` in `Browser/ContentBlocking/WebProtection.swift`.
 */
enum class WebProtection(internal val storageKey: String) {
    /** Tracking parameters and redirect wrappers are taken off a link before it loads. */
    LINK_TRACKING("link_tracking"),

    /** An AMP page is swapped for the page it stands for. */
    AMP("amp"),

    /** Values that tell one phone from another are held at common ones. */
    FINGERPRINTING("fingerprinting"),

    /** A cookie a page's script sets expires within a week. */
    COOKIE_EXPIRY("cookie_expiry"),

    /** Google's sign-in prompt that pops up over a page is not loaded. */
    GOOGLE_SIGN_IN_PROMPTS("google_sign_in_prompts"),

    /** Pages are told not to sell or share the visit (Global Privacy Control). */
    GLOBAL_PRIVACY_CONTROL("gpc"),

    /** A page can't ask for the whole address to be sent to other sites. */
    REFERRER("referrer"),

    /** Cookies from a site other than the page's are not kept. */
    THIRD_PARTY_COOKIES("third_party_cookies"),
    ;

    internal companion object {
        val defaults: Set<WebProtection> = entries.toSet()

        fun fromStorage(values: Set<String>?): Set<WebProtection> =
            values?.let { stored -> entries.filter { it.storageKey in stored }.toSet() } ?: defaults
    }
}

/**
 * Changes to an address before the WebView loads it: tracking parameters off,
 * redirect wrappers and AMP viewers replaced by the page they point to.
 * Returns null when the address stays as it is. Pure text, so it runs the same
 * in unit tests; the cases are `shared/contract/protection/link-protection.json`.
 *
 * iOS port: `LinkProtection` in `Browser/ContentBlocking/WebProtection.swift`.
 */
internal object LinkProtection {
    /** Parameters that only say where a click came from. Names compare in lower case. */
    private val trackingParameters = setOf(
        "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "msclkid", "twclid", "ttclid",
        "yclid", "ysclid", "li_fat_id", "igshid", "mc_eid", "mc_cid", "_hsenc", "_hsmi", "mkt_tok",
        "vero_id", "vero_conv", "oly_enc_id", "oly_anon_id", "_openstat", "wickedid",
    )
    private const val TRACKING_PREFIX = "utm_"

    /** Parameters the AMP viewers add to the page's own address. */
    private val ampParameters = setOf("amp_js_v", "amp_gsa", "usqp", "amp_lite")

    fun clean(url: String, linkTracking: Boolean, amp: Boolean): String? {
        if (!linkTracking && !amp) return null
        var current = url
        // An unwrapped address can itself be a wrapper (a redirect to an AMP viewer).
        repeat(2) {
            val next = step(current, linkTracking, amp) ?: return current.takeIf { it != url }
            current = next
        }
        return current.takeIf { it != url }
    }

    private fun step(url: String, linkTracking: Boolean, amp: Boolean): String? {
        val parts = split(url) ?: return null
        if (amp) ampTarget(parts)?.let { return strippedUrl(it, linkTracking, ampParameters) ?: it }
        if (!linkTracking) return null
        redirectTarget(parts)?.let { return strippedUrl(it, linkTracking = true) ?: it }
        return stripped(parts, linkTracking = true)
    }

    /** An address cut into the pieces the rules read; the query stays as written. */
    private class Parts(
        val scheme: String,
        val host: String,
        val path: String,
        val query: String?,
        val fragment: String?,
        /** Everything before the path: scheme, user, host and port as written. */
        val origin: String,
    )

    private fun split(url: String): Parts? {
        val schemeEnd = url.indexOf("://")
        if (schemeEnd < 0) return null
        val scheme = url.substring(0, schemeEnd).lowercase()
        if (scheme != "http" && scheme != "https") return null
        var rest = url.substring(schemeEnd + 3)
        var fragment: String? = null
        rest.indexOf('#').takeIf { it >= 0 }?.let {
            fragment = rest.substring(it + 1)
            rest = rest.substring(0, it)
        }
        var query: String? = null
        rest.indexOf('?').takeIf { it >= 0 }?.let {
            query = rest.substring(it + 1)
            rest = rest.substring(0, it)
        }
        val slash = rest.indexOf('/')
        val authority = if (slash >= 0) rest.substring(0, slash) else rest
        val path = if (slash >= 0) rest.substring(slash) else ""
        val host = authority.substringAfterLast('@').substringBefore(':').lowercase()
        if (host.isEmpty()) return null
        return Parts(scheme, host, path, query, fragment, url.substring(0, schemeEnd + 3) + authority)
    }

    private fun rebuild(parts: Parts, query: String?): String = buildString {
        append(parts.origin)
        append(parts.path)
        if (!query.isNullOrEmpty()) append('?').append(query)
        parts.fragment?.let { append('#').append(it) }
    }

    private fun isTracking(name: String): Boolean {
        val key = name.lowercase()
        return key in trackingParameters || key.startsWith(TRACKING_PREFIX)
    }

    /** [url] without its tracking parameters, or null when it had none. */
    private fun strippedUrl(url: String, linkTracking: Boolean, extra: Set<String> = emptySet()): String? =
        split(url)?.let { stripped(it, linkTracking, extra) }

    private fun stripped(parts: Parts, linkTracking: Boolean, extra: Set<String> = emptySet()): String? {
        val query = parts.query ?: return null
        val pieces = query.split('&')
        val kept = pieces.filterNot { piece ->
            val name = decode(piece.substringBefore('=')).lowercase()
            (linkTracking && isTracking(name)) || name in extra
        }
        if (kept.size == pieces.size) return null
        return rebuild(parts, kept.joinToString("&"))
    }

    /** The page behind a social or search redirect, when the address names one. */
    private fun redirectTarget(parts: Parts): String? {
        val parameter = when {
            parts.host in FACEBOOK_REDIRECT_HOSTS && parts.path == "/l.php" -> "u"
            parts.host == "l.instagram.com" && parts.path == "/" -> "u"
            isGoogleHost(parts.host) && parts.path == "/url" -> return queryValue(parts, "url") ?: queryValue(parts, "q")
            else -> return null
        }
        return queryValue(parts, parameter)
    }

    private val FACEBOOK_REDIRECT_HOSTS = setOf(
        "l.facebook.com", "lm.facebook.com", "l.messenger.com", "www.facebook.com", "facebook.com",
    )

    /** `google.com`, a country domain (`google.de`) or a second-level one (`google.com.au`, `google.co.uk`). */
    private fun isGoogleHost(host: String): Boolean =
        GOOGLE_HOST.matches(host.removePrefix("www."))

    private val GOOGLE_HOST = Regex("google\\.(?:[a-z]{2,3}|com?\\.[a-z]{2})")

    /** The decoded value of one parameter when it is an http(s) address with a host. */
    private fun queryValue(parts: Parts, name: String): String? {
        val piece = parts.query?.split('&')?.firstOrNull { it.substringBefore('=') == name } ?: return null
        val value = decode(piece.substringAfter('=', ""))
        return value.takeIf { split(it) != null }
    }

    private fun decode(text: String): String =
        runCatching { URLDecoder.decode(text.replace("+", "%2B"), "UTF-8") }.getOrDefault(text)

    /** The address an AMP viewer or cache wraps, as an https address. */
    private fun ampTarget(parts: Parts): String? {
        val inner = when {
            (parts.host == "www.google.com" || parts.host == "google.com") && parts.path.startsWith("/amp/s/") ->
                parts.path.removePrefix("/amp/s/")
            (parts.host == "cdn.ampproject.org" || parts.host.endsWith(".cdn.ampproject.org")) &&
                Regex("^/[cvi]/s/").containsMatchIn(parts.path) ->
                parts.path.substring(5)
            else -> return null
        }
        // The first piece must look like a host: "localhost-only" is not one.
        val host = inner.substringBefore('/')
        if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
        return "https://" + inner + (parts.query?.let { "?$it" } ?: "")
    }
}

/**
 * The paths a request filter can't express. Google's sign-in prompt is a
 * frame from `accounts.google.com/gsi/iframe/select`; the "Sign in with
 * Google" button is another path, so a page that offers the button works.
 *
 * iOS port: `ProtectionRules` in `Browser/ContentBlocking/WebProtection.swift`.
 */
internal object ProtectionRules {
    /** True for the frame that shows Google's sign-in prompt over a page. */
    fun isGoogleSignInPrompt(host: String?, path: String?): Boolean =
        host.equals("accounts.google.com", ignoreCase = true) &&
            path != null && path.startsWith("/gsi/iframe/select")
}

/**
 * The page script behind the protections that run in the page: Global Privacy
 * Control, fingerprint values, cookie lifetime, referrer policy, `ping`
 * links and AMP pages. One script for every site; the sites turned off are
 * checked at its top, the same way the cookie banner script does it.
 *
 * iOS port: `ProtectionScript` in `Browser/ContentBlocking/WebProtection.swift`
 * holds the same script.
 */
internal object ProtectionScript {
    /** The script for [settings], or null when none of its protections runs in the page. */
    fun source(settings: ContentBlockingSettings, skip: Set<String>): String? {
        fun on(protection: WebProtection) = settings.protects(protection)
        val any = on(WebProtection.GLOBAL_PRIVACY_CONTROL) || on(WebProtection.FINGERPRINTING) ||
            on(WebProtection.COOKIE_EXPIRY) || on(WebProtection.REFERRER) ||
            on(WebProtection.LINK_TRACKING) || on(WebProtection.AMP)
        if (!any) return null
        val sites = skip.sorted().joinToString(",") { "\"" + it.replace("\\", "").replace("\"", "") + "\"" }
        val flags = """{"skip":[$sites],"gpc":${on(WebProtection.GLOBAL_PRIVACY_CONTROL)},""" +
            """"fingerprint":${on(WebProtection.FINGERPRINTING)},"cookies":${on(WebProtection.COOKIE_EXPIRY)},""" +
            """"referrer":${on(WebProtection.REFERRER)},"link":${on(WebProtection.LINK_TRACKING)},""" +
            """"amp":${on(WebProtection.AMP)}}"""
        return "$BODY($flags);"
    }

    private const val BODY = """(function (flags) {
  if (window.__zsyncProtection) return;
  try { Object.defineProperty(window, '__zsyncProtection', { value: true }); } catch (e) { return; }
  // The top page's host: a frame reads it from `ancestorOrigins`.
  var host = location.hostname;
  try {
    var a = location.ancestorOrigins;
    if (a && a.length) host = new URL(a[a.length - 1]).hostname;
  } catch (e) {}
  host = host.toLowerCase().replace(/^www[.]/, '');
  if (flags.skip.indexOf(host) !== -1) return;
  function define(target, name, getter) {
    try { Object.defineProperty(target, name, { get: getter, configurable: true }); } catch (e) {}
  }
  var isTop = false;
  try { isTop = window.self === window.top; } catch (e) {}

  // Global Privacy Control: the page's own way to read the request not to sell or share.
  if (flags.gpc) define(Navigator.prototype, 'globalPrivacyControl', function () { return true; });

  if (flags.fingerprint) {
    try {
      // The values that tell one phone from another, held at what many have.
      if (navigator.hardwareConcurrency > 4) define(Navigator.prototype, 'hardwareConcurrency', function () { return 4; });
      if (navigator.deviceMemory > 8) define(Navigator.prototype, 'deviceMemory', function () { return 8; });
      define(Screen.prototype, 'colorDepth', function () { return 24; });
      define(Screen.prototype, 'pixelDepth', function () { return 24; });
      if (navigator.getBattery) Object.defineProperty(Navigator.prototype, 'getBattery', { value: undefined, configurable: true });
    } catch (e) {}
    try {
      // A canvas read back by a page is changed in a few pixels, the same way
      // for the whole visit. Only small canvases: the ones fingerprints draw.
      var seed = Math.floor(Math.random() * 1000) + 1;
      var readPixels = CanvasRenderingContext2D.prototype.getImageData;
      var noisy = function (canvas) {
        try {
          var w = canvas.width, h = canvas.height;
          if (!w || !h || w * h > 65536) return null;
          var copy = document.createElement('canvas');
          copy.width = w;
          copy.height = h;
          var context = copy.getContext('2d');
          context.drawImage(canvas, 0, 0);
          var data = readPixels.call(context, 0, 0, w, h);
          var px = data.data;
          var step = (61 + (seed % 7)) * 4;
          for (var i = (seed % 13) * 4; i < px.length; i += step) {
            if (px[i + 3] !== 0) px[i + (seed % 3)] ^= 1;
          }
          context.putImageData(data, 0, 0);
          return copy;
        } catch (e) { return null; }
      };
      var toDataURL = HTMLCanvasElement.prototype.toDataURL;
      HTMLCanvasElement.prototype.toDataURL = function () {
        var copy = noisy(this);
        return toDataURL.apply(copy || this, arguments);
      };
      var toBlob = HTMLCanvasElement.prototype.toBlob;
      HTMLCanvasElement.prototype.toBlob = function () {
        var copy = noisy(this);
        return toBlob.apply(copy || this, arguments);
      };
      CanvasRenderingContext2D.prototype.getImageData = function () {
        // A colour picker reads a pixel or two; only a read of a whole drawing is a fingerprint.
        if (arguments[2] * arguments[3] < 64) return readPixels.apply(this, arguments);
        var copy = noisy(this.canvas);
        return copy ? readPixels.apply(copy.getContext('2d'), arguments) : readPixels.apply(this, arguments);
      };
    } catch (e) {}
  }

  // A cookie a script sets lives a week at most, as Safari's own limit does.
  if (flags.cookies) {
    try {
      var cookie = Object.getOwnPropertyDescriptor(Document.prototype, 'cookie');
      if (cookie && cookie.get && cookie.set) {
        var limit = 7 * 24 * 60 * 60;
        Object.defineProperty(Document.prototype, 'cookie', {
          configurable: true,
          enumerable: cookie.enumerable,
          get: function () { return cookie.get.call(this); },
          set: function (value) {
            var text = String(value);
            var age = /;[ ]*max-age[ ]*=[ ]*(-?[0-9]+)/i.exec(text);
            if (age && parseInt(age[1], 10) > limit) text = text.replace(age[0], '; max-age=' + limit);
            var date = /;[ ]*expires[ ]*=[ ]*([^;]*)/i.exec(text);
            if (date) {
              var at = Date.parse(date[1]);
              if (!isNaN(at) && at - Date.now() > limit * 1000) {
                text = text.replace(date[0], '; expires=' + new Date(Date.now() + limit * 1000).toUTCString());
              }
            }
            cookie.set.call(this, text);
          }
        });
      }
    } catch (e) {}
  }

  // A page may not send the whole address to every site it links to.
  if (flags.referrer) {
    var fixReferrer = function () {
      var tags = document.querySelectorAll('meta[name="referrer" i]');
      for (var i = 0; i < tags.length; i++) {
        if (/^(unsafe-url|no-referrer-when-downgrade)/i.test(tags[i].getAttribute('content') || '')) {
          tags[i].setAttribute('content', 'strict-origin-when-cross-origin');
        }
      }
    };
    try {
      new MutationObserver(fixReferrer).observe(document, {
        childList: true, subtree: true, attributes: true, attributeFilter: ['content', 'name']
      });
    } catch (e) {}
  }

  // A link's `ping` tells another site about the click.
  if (flags.link) {
    document.addEventListener('click', function (event) {
      var node = event.target;
      var link = node && node.closest ? node.closest('a[ping],area[ping]') : null;
      if (link) link.removeAttribute('ping');
    }, true);
  }

  // An AMP page names the real one; go there once.
  if (flags.amp && isTop) {
    document.addEventListener('DOMContentLoaded', function () {
      try {
        var root = document.documentElement;
        if (!root.hasAttribute('amp') && !root.hasAttribute(String.fromCharCode(9889))) return;
        var tag = document.querySelector('link[rel~="canonical"]');
        var target = tag && tag.href;
        if (!target || (target.indexOf('https://') !== 0 && target.indexOf('http://') !== 0)) return;
        if (target.split('#')[0] === location.href.split('#')[0]) return;
        var mark = 'zsync-amp:' + target;
        if (sessionStorage.getItem(mark)) return;
        sessionStorage.setItem(mark, '1');
        location.replace(target);
      } catch (e) {}
    });
  }
})"""
}
