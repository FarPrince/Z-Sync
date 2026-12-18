package de.kjell.zencompanion.ui.share

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** A QR code as a square grid of modules, true where a module is dark. */
class QrCode(val size: Int, private val dark: BooleanArray) {
    operator fun get(x: Int, y: Int): Boolean = dark[y * size + x]

    companion object {
        /** The code for [text], or null when it is empty or too long for a code. */
        fun encode(text: String): QrCode? {
            if (text.isEmpty()) return null
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 0,
            )
            val matrix = runCatching {
                QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
            }.getOrNull() ?: return null
            val size = matrix.width
            return QrCode(size, BooleanArray(size * size) { matrix[it % size, it / size] })
        }
    }
}
