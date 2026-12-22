package de.kjell.zencompanion

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import de.kjell.zencompanion.data.BrowserSettings
import de.kjell.zencompanion.ui.AndroidPreferencesRepository
import de.kjell.zencompanion.ui.PreferencesState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Sync history": off when never chosen, and turning it on shares only the
 * pages opened from then on, never the history already on the phone.
 */
class SyncHistorySettingTests {
    private val context = SyncHistoryPrefsContext()

    @Test
    fun offWhenNeverChosen() {
        assertFalse(PreferencesState().syncHistory)
        assertFalse(AndroidPreferencesRepository(context).load().syncHistory)
    }

    @Test
    fun theChoicePersists() {
        AndroidPreferencesRepository(context).setSyncHistory(true)
        assertTrue(AndroidPreferencesRepository(context).load().syncHistory)

        AndroidPreferencesRepository(context).setSyncHistory(false)
        assertFalse(AndroidPreferencesRepository(context).load().syncHistory)
    }

    @Test
    fun turningItOnStartsTheWatermarkAtNow() {
        BrowserSettings.setSyncHistory(context, true, now = 5_000L)
        assertEquals(5_000L, BrowserSettings.getHistoryUploadedThrough(context))
    }

    @Test
    fun anOptionThatIsAlreadyOnKeepsItsWatermark() {
        BrowserSettings.setSyncHistory(context, true, now = 5_000L)
        BrowserSettings.setHistoryUploadedThrough(context, 9_000L)
        BrowserSettings.setSyncHistory(context, true, now = 20_000L)
        assertEquals(9_000L, BrowserSettings.getHistoryUploadedThrough(context))
    }

    @Test
    fun turningItOffAndOnAgainSkipsWhatWasOpenedInBetween() {
        BrowserSettings.setSyncHistory(context, true, now = 5_000L)
        BrowserSettings.setSyncHistory(context, false, now = 6_000L)
        BrowserSettings.setSyncHistory(context, true, now = 20_000L)
        assertEquals(20_000L, BrowserSettings.getHistoryUploadedThrough(context))
    }
}

private class SyncHistoryPrefsContext : ContextWrapper(null) {
    private val values = mutableMapOf<String, Any>()
    private val prefs: SharedPreferences = SyncHistoryPrefs(values)

    override fun getApplicationContext(): Context = this

    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
}

private class SyncHistoryPrefs(private val values: MutableMap<String, Any>) : SharedPreferences {
    override fun getAll(): MutableMap<String, *> = values

    override fun getString(key: String?, defValue: String?): String? = values[key] as? String ?: defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues

    override fun getInt(key: String?, defValue: Int): Int = values[key] as? Int ?: defValue

    override fun getLong(key: String?, defValue: Long): Long = values[key] as? Long ?: defValue

    override fun getFloat(key: String?, defValue: Float): Float = defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = values[key] as? Boolean ?: defValue

    override fun contains(key: String?): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = SyncHistoryEditor(values)

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit
}

private class SyncHistoryEditor(private val values: MutableMap<String, Any>) : SharedPreferences.Editor {
    override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
        if (key != null && value != null) values[key] = value
    }

    override fun putStringSet(key: String?, defValues: MutableSet<String>?): SharedPreferences.Editor = this

    override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
        if (key != null) values[key] = value
    }

    override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
        if (key != null) values[key] = value
    }

    override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = this

    override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
        if (key != null) values[key] = value
    }

    override fun remove(key: String?): SharedPreferences.Editor = apply { values.remove(key) }

    override fun clear(): SharedPreferences.Editor = apply { values.clear() }

    override fun commit(): Boolean = true

    override fun apply() = Unit
}
