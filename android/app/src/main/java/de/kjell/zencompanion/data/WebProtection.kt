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
 * Control, fingerprint values, cookie lifetime and referrer policy. One
 * script for every site; the sites turned off are checked at its top, the same way the cookie banner script does it.
 *
 * iOS port: `ProtectionScript` in `Browser/ContentBlocking/WebProtection.swift`
 * holds the same script.
 */
internal object ProtectionScript {
    /** The script for [settings], or null when none of its protections runs in the page. */
    fun source(settings: ContentBlockingSettings, skip: Set<String>): String? {
        fun on(protection: WebProtection) = settings.protects(protection)
        val any = on(WebProtection.GLOBAL_PRIVACY_CONTROL) || on(WebProtection.FINGERPRINTING) ||
            on(WebProtection.COOKIE_EXPIRY) || on(WebProtection.REFERRER)
        if (!any) return null
        val sites = skip.sorted().joinToString(",") { "\"" + it.replace("\\", "").replace("\"", "") + "\"" }
        val flags = """{"skip":[$sites],"gpc":${on(WebProtection.GLOBAL_PRIVACY_CONTROL)},""" +
            """"fingerprint":${on(WebProtection.FINGERPRINTING)},"cookies":${on(WebProtection.COOKIE_EXPIRY)},""" +
            """"referrer":${on(WebProtection.REFERRER)}}"""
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
})"""
}
