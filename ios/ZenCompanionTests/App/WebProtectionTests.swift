import XCTest

@testable import ZenCompanion

final class WebProtectionTests: XCTestCase {
    /// The cases both apps share: `shared/contract/protection/link-protection.json`.
    func testLinkProtectionFollowsTheSharedCases() throws {
        let cases = try XCTUnwrap(ContractFixtures.json("link-protection")["cases"] as? [[String: Any]])
        XCTAssertFalse(cases.isEmpty)
        for entry in cases {
            let name = entry["name"] as? String ?? "?"
            let expected = entry["expect"] as? String
            let actual = LinkProtection.clean(
                try XCTUnwrap(entry["url"] as? String),
                linkTracking: entry["linkTracking"] as? Bool ?? true,
                amp: entry["amp"] as? Bool ?? true
            )
            XCTAssertEqual(actual, expected, name)
        }
    }

    func testEveryProtectionStartsOn() {
        let settings = ContentBlockingSettings()
        for protection in WebProtection.allCases {
            XCTAssertTrue(settings.protects(protection, host: "news.example"))
        }
    }

    func testTheSitesAdsAndTrackersSwitchIsItsProtectionSwitch() {
        let settings = ContentBlockingSettings().withSite(.trackers, host: "www.News.example", on: false)
        XCTAssertFalse(settings.protects(.linkTracking, host: "news.example"))
        XCTAssertTrue(settings.protects(.linkTracking, host: "other.example"))
        // A page with no host (an empty tab) keeps the protections.
        XCTAssertTrue(settings.protects(.linkTracking, host: nil))
    }

    func testASwitchInSettingsTurnsOneProtectionOff() {
        let settings = ContentBlockingSettings().withProtection(.amp, on: false)
        XCTAssertFalse(settings.protects(.amp, host: "news.example"))
        XCTAssertTrue(settings.protects(.linkTracking, host: "news.example"))
        XCTAssertTrue(settings.withProtection(.amp, on: true).protects(.amp))
    }

    func testStoredProtectionsComeBackAndNoStoredValueMeansAllOn() {
        XCTAssertEqual(WebProtection.stored(nil), WebProtection.defaults)
        XCTAssertEqual(WebProtection.stored(["amp", "referrer", "gone"]), [.amp, .referrer])
        XCTAssertEqual(WebProtection.stored([]), [])
        XCTAssertEqual(Set(WebProtection.allCases.map(\.rawValue)).count, WebProtection.allCases.count)
    }

    func testGoogleSignInPromptIsOnePathOfTheHost() {
        XCTAssertTrue(ProtectionRules.isGoogleSignInPrompt(host: "accounts.google.com", path: "/gsi/iframe/select"))
        XCTAssertTrue(ProtectionRules.isGoogleSignInPrompt(host: "Accounts.Google.com", path: "/gsi/iframe/select?client_id=1"))
        // The button, its script and the sign-in itself keep working.
        XCTAssertFalse(ProtectionRules.isGoogleSignInPrompt(host: "accounts.google.com", path: "/gsi/button"))
        XCTAssertFalse(ProtectionRules.isGoogleSignInPrompt(host: "accounts.google.com", path: "/o/oauth2/v2/auth"))
        XCTAssertFalse(ProtectionRules.isGoogleSignInPrompt(host: "example.com", path: "/gsi/iframe/select"))
        XCTAssertFalse(ProtectionRules.isGoogleSignInPrompt(host: nil, path: nil))
    }

    /// The rule WebKit compiles is valid JSON that names the prompt's path.
    func testTheSignInRuleIsValidJSON() throws {
        let data = Data(ProtectionRules.contentRuleListJSON.utf8)
        let rules = try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [[String: Any]])
        XCTAssertEqual(rules.count, 1)
        let trigger = try XCTUnwrap(rules[0]["trigger"] as? [String: Any])
        let filter = try XCTUnwrap(trigger["url-filter"] as? String)
        XCTAssertNotNil(filter.range(of: "accounts\\.google\\.com/gsi/iframe/select"))
    }

    func testTheScriptCarriesOnlyWhatIsOn() throws {
        let all = try XCTUnwrap(ProtectionScript.source(settings: ContentBlockingSettings(), host: "news.example"))
        XCTAssertTrue(all.contains("\"gpc\":true"))
        XCTAssertTrue(all.contains("\"fingerprint\":true"))
        var onlyGPC = ContentBlockingSettings()
        onlyGPC.protections = [.globalPrivacyControl]
        let script = try XCTUnwrap(ProtectionScript.source(settings: onlyGPC, host: "news.example"))
        XCTAssertTrue(script.contains("\"gpc\":true"))
        XCTAssertTrue(script.contains("\"fingerprint\":false"))
        XCTAssertTrue(script.contains("\"amp\":false"))
    }

    func testNoScriptWhenNothingRunsInThePageOrTheSiteIsOff() {
        var outside = ContentBlockingSettings()
        outside.protections = [.googleSignInPrompts]
        XCTAssertNil(ProtectionScript.source(settings: outside, host: "news.example"))
        let off = ContentBlockingSettings().withSite(.trackers, host: "news.example", on: false)
        XCTAssertNil(ProtectionScript.source(settings: off, host: "news.example"))
        XCTAssertNotNil(ProtectionScript.source(settings: off, host: "other.example"))
    }
}
