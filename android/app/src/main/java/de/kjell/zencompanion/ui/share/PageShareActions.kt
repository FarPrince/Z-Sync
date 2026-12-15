package de.kjell.zencompanion.ui.share

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.chooser.ChooserAction
import androidx.annotation.RequiresApi
import de.kjell.zencompanion.R

/**
 * What the page's share sheet offers beside the apps, as Chrome's does: print
 * the page, show its QR code, take it as one long image, and send it to
 * another device.
 */
enum class PageShareAction(val iconRes: Int, val labelRes: Int) {
    PRINT(R.drawable.ic_share_print, R.string.share_action_print),
    QR_CODE(R.drawable.ic_share_qr_code, R.string.share_action_qr_code),
    LONG_SCREENSHOT(R.drawable.ic_share_screenshot, R.string.share_action_long_screenshot),
    SEND_TO_DEVICE(R.drawable.ic_share_devices, R.string.send_tab_title),
}

/**
 * The browser screen that opened the share sheet and what it does with a tap
 * on one of the sheet's extra actions. A tap arrives as a broadcast, after
 * the sheet has closed, and is handed to the screen that asked.
 */
object PageShareActions {
    /** Chooser actions exist from Android 14; older sheets offer only the apps. */
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    internal const val ACTION = "de.kjell.zencompanion.PAGE_SHARE_ACTION"
    internal const val EXTRA_NAME = "action"

    private var handler: ((PageShareAction) -> Unit)? = null

    internal fun deliver(action: PageShareAction) {
        handler?.invoke(action)
    }

    internal fun listen(onAction: (PageShareAction) -> Unit) {
        handler = onAction
    }

    /** The sheet's extra actions, each one a broadcast back into the app. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun chooserActions(context: Context, actions: List<PageShareAction>): Array<ChooserAction> =
        actions.map { action ->
            // Named by class: the receiver is not exported and has no filter,
            // so only an explicit intent reaches it.
            val intent = Intent(context, PageShareReceiver::class.java)
                .setAction(ACTION)
                .putExtra(EXTRA_NAME, action.name)
            val pending = PendingIntent.getBroadcast(
                context,
                action.ordinal,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            ChooserAction.Builder(
                Icon.createWithResource(context, action.iconRes),
                context.getString(action.labelRes),
                pending,
            ).build()
        }.toTypedArray()
}

/** Receives the tap on one of the share sheet's extra actions. */
class PageShareReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = runCatching {
            PageShareAction.valueOf(intent.getStringExtra(PageShareActions.EXTRA_NAME).orEmpty())
        }.getOrNull() ?: return
        PageShareActions.deliver(action)
    }
}
