package de.kjell.zencompanion.ui.share

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.webkit.WebView
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/**
 * The whole page as one image: the page scrolls by one screen at a time, each
 * screen is copied from the window, and the pieces are laid end to end.
 */
object LongScreenshot {
    /** The tallest image taken, in pixels; a longer page is cut here. */
    const val MaxHeight = 16_000

    /** How long a scroll gets to paint before the screen is copied. */
    private const val SettleMillis = 180L

    /**
     * Where each screen is taken from: scroll positions one viewport apart,
     * the last one pulled back so it ends exactly at the bottom.
     */
    fun offsets(contentHeight: Int, viewportHeight: Int): List<Int> {
        if (contentHeight <= 0 || viewportHeight <= 0) return emptyList()
        val total = minOf(contentHeight, MaxHeight)
        if (total <= viewportHeight) return listOf(0)
        val last = total - viewportHeight
        return (0 until last step viewportHeight).toList() + last
    }

    /** Takes the page; null when the window cannot be copied. */
    suspend fun capture(activity: Activity, webView: WebView): Bitmap? {
        val width = webView.width
        val viewport = webView.height
        val content = (webView.contentHeight * webView.resources.displayMetrics.density).toInt()
        val offsets = offsets(content, viewport)
        if (width <= 0 || offsets.isEmpty()) return null
        val total = minOf(content, MaxHeight)
        val result = Bitmap.createBitmap(width, maxOf(total, minOf(viewport, content)), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val origin = webView.scrollY
        try {
            for (offset in offsets) {
                webView.scrollTo(0, offset)
                delay(SettleMillis)
                val piece = copyWindow(activity, webView) ?: return null
                // A page that cannot scroll that far stops short: place the
                // piece where the page really is.
                canvas.drawBitmap(piece, 0f, webView.scrollY.toFloat(), null)
                piece.recycle()
            }
        } finally {
            webView.scrollTo(0, origin)
        }
        return result
    }

    private suspend fun copyWindow(activity: Activity, view: WebView): Bitmap? {
        val at = IntArray(2).also { view.getLocationInWindow(it) }
        val rect = Rect(at[0], at[1], at[0] + view.width, at[1] + view.height)
        val piece = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val ok = suspendCancellableCoroutine { done ->
            runCatching {
                PixelCopy.request(
                    activity.window, rect, piece,
                    { done.resume(it == PixelCopy.SUCCESS) },
                    Handler(Looper.getMainLooper()),
                )
            }.onFailure { done.resume(false) }
        }
        return piece.takeIf { ok }
    }

    /** Hands the image to the system share sheet as a PNG. */
    fun share(context: Context, image: Bitmap, title: String) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "page.png")
        runCatching { file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            .onFailure { return }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (title.isNotEmpty()) putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, null)) }
    }
}
