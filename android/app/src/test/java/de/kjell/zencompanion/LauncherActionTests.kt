package de.kjell.zencompanion

import de.kjell.zencompanion.widget.LauncherAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The intent actions a home screen widget and the launcher shortcuts send. */
class LauncherActionTests {
    @Test
    fun everyActionReadsBackFromItsIntentAction() {
        LauncherAction.entries.forEach { action ->
            assertEquals(action, LauncherAction.fromIntentAction(action.intentAction))
        }
    }

    @Test
    fun otherActionsAreNotLauncherActions() {
        assertNull(LauncherAction.fromIntentAction(null))
        assertNull(LauncherAction.fromIntentAction("android.intent.action.VIEW"))
        assertNull(LauncherAction.fromIntentAction("android.intent.action.MAIN"))
    }

    @Test
    fun shortcutsAndTheEnumUseTheSameActions() {
        val shortcuts = java.io.File("src/main/res/xml/shortcuts.xml").readText()
        LauncherAction.entries.forEach { action ->
            assertEquals(action.name, true, shortcuts.contains("\"${action.intentAction}\""))
        }
    }
}
