import Foundation

/// What "Web tracking protection" can do. Each has its own switch in Settings;
/// a site turned off from the browser menu (the ads and trackers switch) skips
/// all of them. Android also has a switch for third-party cookies, which
/// WebKit already blocks here.
///
/// Mirrored on Android in `WebProtection.kt`.
enum WebProtection: String, CaseIterable, Identifiable, Sendable {
    /// Tracking parameters and redirect wrappers are taken off a link before it loads.
    case linkTracking = "link_tracking"
    /// An AMP page is swapped for the page it stands for.
    case amp
    /// Values that tell one phone from another are held at common ones.
    case fingerprinting
    /// A cookie a page's script sets expires within a week.
    case cookieExpiry = "cookie_expiry"
    /// Google's sign-in prompt that pops up over a page is not loaded.
    case googleSignInPrompts = "google_sign_in_prompts"
    /// Pages are told not to sell or share the visit (Global Privacy Control).
    case globalPrivacyControl = "gpc"
    /// A page can't ask for the whole address to be sent to other sites.
    case referrer

    var id: String { rawValue }

    static let defaults = Set(allCases)

    /// The stored choice; nothing stored means every protection is on.
    static func stored(_ values: [String]?) -> Set<WebProtection> {
        guard let values else { return defaults }
        return Set(values.compactMap(WebProtection.init(rawValue:)))
    }
}

/// Changes to an address before the web view loads it: tracking parameters
/// off, redirect wrappers and AMP viewers replaced by the page they point to.
/// Returns nil when the address stays as it is. Pure text, so it runs the same
/// in unit tests; the cases are `shared/contract/protection/link-protection.json`.
///
/// Mirrored on Android in `WebProtection.kt`.
enum LinkProtection {
    /// Parameters that only say where a click came from. Names compare in lower case.
    private static let trackingParameters: Set<String> = [
        "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "msclkid", "twclid", "ttclid",
        "yclid", "ysclid", "li_fat_id", "igshid", "mc_eid", "mc_cid", "_hsenc", "_hsmi", "mkt_tok",
        "vero_id", "vero_conv", "oly_enc_id", "oly_anon_id", "_openstat", "wickedid",
    ]
    private static let trackingPrefix = "utm_"

    /// Parameters the AMP viewers add to the page's own address.
    private static let ampParameters: Set<String> = ["amp_js_v", "amp_gsa", "usqp", "amp_lite"]

    private static let facebookRedirectHosts: Set<String> = [
        "l.facebook.com", "lm.facebook.com", "l.messenger.com", "www.facebook.com", "facebook.com",
    ]

    static func clean(_ url: String, linkTracking: Bool, amp: Bool) -> String? {
        guard linkTracking || amp else { return nil }
        var current = url
        // An unwrapped address can itself be a wrapper (a redirect to an AMP viewer).
        for _ in 0..<2 {
            guard let next = step(current, linkTracking: linkTracking, amp: amp) else { break }
            current = next
        }
        return current == url ? nil : current
    }

    private static func step(_ url: String, linkTracking: Bool, amp: Bool) -> String? {
        guard let parts = split(url) else { return nil }
        if amp, let target = ampTarget(parts) {
            return strippedURL(target, linkTracking: linkTracking, extra: ampParameters) ?? target
        }
        guard linkTracking else { return nil }
        if let target = redirectTarget(parts) {
            return strippedURL(target, linkTracking: true) ?? target
        }
        return stripped(parts, linkTracking: true)
    }

    /// An address cut into the pieces the rules read; the query stays as written.
    private struct Parts {
        let host: String
        let path: String
        let query: String?
        let fragment: String?
        /// Everything before the path: scheme, user, host and port as written.
        let origin: String
    }

    private static func split(_ url: String) -> Parts? {
        guard let schemeEnd = url.range(of: "://") else { return nil }
        let scheme = url[..<schemeEnd.lowerBound].lowercased()
        guard scheme == "http" || scheme == "https" else { return nil }
        var rest = String(url[schemeEnd.upperBound...])
        var fragment: String?
        if let hash = rest.firstIndex(of: "#") {
            fragment = String(rest[rest.index(after: hash)...])
            rest = String(rest[..<hash])
        }
        var query: String?
        if let mark = rest.firstIndex(of: "?") {
            query = String(rest[rest.index(after: mark)...])
            rest = String(rest[..<mark])
        }
        var authority = rest
        var path = ""
        if let slash = rest.firstIndex(of: "/") {
            authority = String(rest[..<slash])
            path = String(rest[slash...])
        }
        let afterUser = authority.components(separatedBy: "@").last ?? authority
        let host = (afterUser.components(separatedBy: ":").first ?? "").lowercased()
        guard !host.isEmpty else { return nil }
        return Parts(
            host: host,
            path: path,
            query: query,
            fragment: fragment,
            origin: String(url[..<schemeEnd.upperBound]) + authority
        )
    }

    private static func rebuild(_ parts: Parts, query: String?) -> String {
        var result = parts.origin + parts.path
        if let query, !query.isEmpty { result += "?" + query }
        if let fragment = parts.fragment { result += "#" + fragment }
        return result
    }

    private static func isTracking(_ name: String) -> Bool {
        let key = name.lowercased()
        return trackingParameters.contains(key) || key.hasPrefix(trackingPrefix)
    }

    /// `url` without its tracking parameters, or nil when it had none.
    private static func strippedURL(_ url: String, linkTracking: Bool, extra: Set<String> = []) -> String? {
        split(url).flatMap { stripped($0, linkTracking: linkTracking, extra: extra) }
    }

    private static func stripped(_ parts: Parts, linkTracking: Bool, extra: Set<String> = []) -> String? {
        guard let query = parts.query else { return nil }
        let pieces = query.split(separator: "&", omittingEmptySubsequences: false)
        let kept = pieces.filter { piece in
            let name = decode(String(piece.split(separator: "=", maxSplits: 1, omittingEmptySubsequences: false)[0])).lowercased()
            return !((linkTracking && isTracking(name)) || extra.contains(name))
        }
        guard kept.count < pieces.count else { return nil }
        return rebuild(parts, query: kept.joined(separator: "&"))
    }

    /// The page behind a social or search redirect, when the address names one.
    private static func redirectTarget(_ parts: Parts) -> String? {
        if facebookRedirectHosts.contains(parts.host), parts.path == "/l.php" {
            return queryValue(parts, "u")
        }
        if parts.host == "l.instagram.com", parts.path == "/" {
            return queryValue(parts, "u")
        }
        if isGoogleHost(parts.host), parts.path == "/url" {
            return queryValue(parts, "url") ?? queryValue(parts, "q")
        }
        return nil
    }

    private static func isGoogleHost(_ host: String) -> Bool {
        let name = host.hasPrefix("www.") ? String(host.dropFirst(4)) : host
        // `google.com`, a country domain (`google.de`) or a second-level one (`google.com.au`, `google.co.uk`).
        return name.range(of: #"^google\.(?:[a-z]{2,3}|com?\.[a-z]{2})$"#, options: .regularExpression) != nil
    }

    /// The decoded value of one parameter when it is an http(s) address with a host.
    private static func queryValue(_ parts: Parts, _ name: String) -> String? {
        guard let query = parts.query else { return nil }
        let piece = query.split(separator: "&", omittingEmptySubsequences: false).first {
            String($0.split(separator: "=", maxSplits: 1, omittingEmptySubsequences: false)[0]) == name
        }
        guard let piece else { return nil }
        let halves = piece.split(separator: "=", maxSplits: 1, omittingEmptySubsequences: false)
        let value = decode(halves.count > 1 ? String(halves[1]) : "")
        return split(value) != nil ? value : nil
    }

    /// Percent-decoded; a `+` stays a plus, as an address's own does.
    private static func decode(_ text: String) -> String {
        text.replacingOccurrences(of: "+", with: "%2B").removingPercentEncoding ?? text
    }

    /// The address an AMP viewer or cache wraps, as an https address.
    private static func ampTarget(_ parts: Parts) -> String? {
        let inner: String
        if (parts.host == "www.google.com" || parts.host == "google.com"), parts.path.hasPrefix("/amp/s/") {
            inner = String(parts.path.dropFirst("/amp/s/".count))
        } else if parts.host == "cdn.ampproject.org" || parts.host.hasSuffix(".cdn.ampproject.org"),
                  parts.path.range(of: "^/[cvi]/s/", options: .regularExpression) != nil {
            inner = String(parts.path.dropFirst(5))
        } else {
            return nil
        }
        // The first piece must look like a host: "localhost-only" is not one.
        let host = inner.split(separator: "/", maxSplits: 1, omittingEmptySubsequences: false).first.map(String.init) ?? ""
        guard host.contains("."), !host.hasPrefix("."), !host.hasSuffix(".") else { return nil }
        return "https://" + inner + (parts.query.map { "?" + $0 } ?? "")
    }
}

/// What a request filter can't express as a host. Google's sign-in prompt is a
/// frame from `accounts.google.com/gsi/iframe/select`; the "Sign in with
/// Google" button is another path, so a page that offers the button works.
///
/// Mirrored on Android in `WebProtection.kt`.
enum ProtectionRules {
    /// The compiled list's name; the number goes up when the rules change.
    static let identifier = "zsync-protection-1"

    /// The WebKit rule that blocks the prompt's frame.
    static let contentRuleListJSON = """
    [{"trigger":{"url-filter":"^https?://accounts\\\\.google\\\\.com/gsi/iframe/select","resource-type":["document"],"load-context":["child-frame"]},"action":{"type":"block"}}]
    """

    /// True for the frame that shows Google's sign-in prompt over a page.
    static func isGoogleSignInPrompt(host: String?, path: String?) -> Bool {
        guard let host, let path else { return false }
        return host.lowercased() == "accounts.google.com" && path.hasPrefix("/gsi/iframe/select")
    }
}

/// The page script behind the protections that run in the page: Global
/// Privacy Control, fingerprint values, cookie lifetime, referrer policy,
/// `ping` links and AMP pages. The same script runs on Android, where one
/// script serves every site and the sites turned off are checked at its top;
/// here a site turned off gets no script, so `skip` stays empty.
enum ProtectionScript {
    /// The script for `settings` on `host`, or nil when none of its protections runs in the page.
    static func source(settings: ContentBlockingSettings, host: String?) -> String? {
        func on(_ protection: WebProtection) -> Bool { settings.protects(protection, host: host) }
        guard on(.globalPrivacyControl) || on(.fingerprinting) || on(.cookieExpiry)
            || on(.referrer) || on(.linkTracking) || on(.amp) else { return nil }
        let flags = "{\"skip\":[],\"gpc\":\(on(.globalPrivacyControl)),"
            + "\"fingerprint\":\(on(.fingerprinting)),\"cookies\":\(on(.cookieExpiry)),"
            + "\"referrer\":\(on(.referrer)),\"link\":\(on(.linkTracking)),\"amp\":\(on(.amp))}"
        return body + "(" + flags + ");"
    }

    static let body = """
(function (flags) {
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
})
"""
}
