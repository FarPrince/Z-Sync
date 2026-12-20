package de.kjell.zencompanion

import de.kjell.zencompanion.data.BlockCategory
import de.kjell.zencompanion.data.ContentBlockingSettings
import de.kjell.zencompanion.data.ProtectionRules
import de.kjell.zencompanion.data.ProtectionScript
import de.kjell.zencompanion.data.WebProtection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebProtectionTests {
    @Test
    fun everyProtectionStartsOn() {
        val settings = ContentBlockingSettings()
        WebProtection.entries.forEach { assertTrue(settings.protects(it, "news.example")) }
    }

    @Test
    fun theSitesAdsAndTrackersSwitchIsItsProtectionSwitch() {
        val settings = ContentBlockingSettings().withSite(BlockCategory.TRACKERS, "www.News.example", on = false)
        assertFalse(settings.protects(WebProtection.REFERRER, "news.example"))
        assertTrue(settings.protects(WebProtection.REFERRER, "other.example"))
        // A page with no host (an empty tab) keeps the protections.
        assertTrue(settings.protects(WebProtection.REFERRER, null))
    }

    @Test
    fun aSwitchInSettingsTurnsOneProtectionOff() {
        val settings = ContentBlockingSettings().withProtection(WebProtection.GLOBAL_PRIVACY_CONTROL, on = false)
        assertFalse(settings.protects(WebProtection.GLOBAL_PRIVACY_CONTROL, "news.example"))
        assertTrue(settings.protects(WebProtection.REFERRER, "news.example"))
        assertTrue(settings.withProtection(WebProtection.GLOBAL_PRIVACY_CONTROL, on = true).protects(WebProtection.GLOBAL_PRIVACY_CONTROL))
    }

    @Test
    fun storedProtectionsComeBackAndNoStoredValueMeansAllOn() {
        assertEquals(WebProtection.defaults, WebProtection.fromStorage(null))
        val some = setOf(WebProtection.GLOBAL_PRIVACY_CONTROL, WebProtection.REFERRER).map { it.storageKey }.toSet()
        assertEquals(setOf(WebProtection.GLOBAL_PRIVACY_CONTROL, WebProtection.REFERRER), WebProtection.fromStorage(some))
        assertEquals(emptySet<WebProtection>(), WebProtection.fromStorage(emptySet()))
        // Keys are unique, so one protection never reads another's value.
        assertEquals(WebProtection.entries.size, WebProtection.entries.map { it.storageKey }.toSet().size)
    }

    @Test
    fun googleSignInPromptIsOnePathOfTheHost() {
        assertTrue(ProtectionRules.isGoogleSignInPrompt("accounts.google.com", "/gsi/iframe/select"))
        assertTrue(ProtectionRules.isGoogleSignInPrompt("Accounts.Google.com", "/gsi/iframe/select?client_id=1"))
        // The button, its script and the sign-in itself keep working.
        assertFalse(ProtectionRules.isGoogleSignInPrompt("accounts.google.com", "/gsi/button"))
        assertFalse(ProtectionRules.isGoogleSignInPrompt("accounts.google.com", "/o/oauth2/v2/auth"))
        assertFalse(ProtectionRules.isGoogleSignInPrompt("example.com", "/gsi/iframe/select"))
        assertFalse(ProtectionRules.isGoogleSignInPrompt(null, null))
    }

    @Test
    fun theScriptCarriesOnlyWhatIsOn() {
        val all = ProtectionScript.source(ContentBlockingSettings(), skip = emptySet())
        assertNotNull(all)
        assertTrue(all!!.contains(""""gpc":true"""))
        assertTrue(all.contains(""""fingerprint":true"""))
        val onlyGpc = ContentBlockingSettings(protections = setOf(WebProtection.GLOBAL_PRIVACY_CONTROL))
        val script = ProtectionScript.source(onlyGpc, skip = emptySet())!!
        assertTrue(script.contains(""""gpc":true"""))
        assertTrue(script.contains(""""fingerprint":false"""))
        assertTrue(script.contains(""""referrer":false"""))
    }

    @Test
    fun noScriptWhenNothingRunsInThePage() {
        // The sign-in prompt and third-party cookies are decided outside the page.
        val outside = ContentBlockingSettings(
            protections = setOf(WebProtection.GOOGLE_SIGN_IN_PROMPTS, WebProtection.THIRD_PARTY_COOKIES),
        )
        assertNull(ProtectionScript.source(outside, skip = emptySet()))
        assertNull(ProtectionScript.source(ContentBlockingSettings(protections = emptySet()), skip = emptySet()))
    }

    @Test
    fun skippedSitesAreNamedSafelyInTheScript() {
        val script = ProtectionScript.source(ContentBlockingSettings(), skip = setOf("b.example", "a\".example"))!!
        assertTrue(script.contains(""""skip":["a.example","b.example"]"""))
    }
}
