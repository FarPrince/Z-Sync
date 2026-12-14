package de.kjell.zencompanion.widget

import android.content.Context
import android.content.Intent
import de.kjell.zencompanion.MainActivity

/**
 * What a home screen widget or a launcher shortcut asks the app to open. Each
 * one is the `action` of an explicit intent to [MainActivity], so the shortcuts
 * in `res/xml/shortcuts.xml` and the widget's buttons share one way in.
 *
 * Any app can send these intents; each only opens a tab or the spaces, so
 * nothing is read from the intent besides its action.
 */
enum class LauncherAction(val intentAction: String) {
    /** A new tab with the address field focused. */
    NEW_TAB("de.kjell.zencompanion.action.NEW_TAB"),

    /** A new private tab. */
    NEW_PRIVATE_TAB("de.kjell.zencompanion.action.NEW_PRIVATE_TAB"),

    /** The spaces, when signed in. */
    SPACES("de.kjell.zencompanion.action.SPACES"),
    ;

    /** The intent a widget button fires; the app opens what [intentAction] names. */
    fun intent(context: Context): Intent =
        Intent(intentAction).setClass(context, MainActivity::class.java)

    companion object {
        /** The action an intent carries, or null for any other (a web link, the launcher). */
        fun fromIntentAction(action: String?): LauncherAction? =
            entries.firstOrNull { it.intentAction == action }
    }
}
