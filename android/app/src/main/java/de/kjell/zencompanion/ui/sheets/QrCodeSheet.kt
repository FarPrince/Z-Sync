package de.kjell.zencompanion.ui.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.kjell.zencompanion.R
import de.kjell.zencompanion.ui.share.QrCode
import de.kjell.zencompanion.ui.theme.LocalZenColors
import de.kjell.zencompanion.ui.theme.ZenTheme
import de.kjell.zencompanion.util.PageTitle

/**
 * The page's address as a QR code, in the system's own bottom sheet. The code
 * is always dark on white, whatever the theme, so a camera reads it.
 */
@Composable
fun QrCodeSheet(url: String, title: String, onDismiss: () -> Unit) {
    val code = remember(url) { QrCode.encode(url) }
    ZenTheme(darkTheme = isSystemInDarkTheme(), jumps = true) {
        ZenSheet(
            onDismiss = onDismiss,
            skipPartiallyExpanded = true,
            containerColor = LocalZenColors.current.grouped,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = SheetContentBottomSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.share_qr_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = PageTitle.headline(title, url),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp, bottom = 20.dp),
                )
                if (code != null) {
                    Canvas(
                        Modifier
                            .size(240.dp)
                            .background(Color.White, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                    ) {
                        val module = size.width / code.size
                        for (y in 0 until code.size) {
                            for (x in 0 until code.size) {
                                if (code[x, y]) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(x * module, y * module),
                                        size = Size(module + 0.5f, module + 0.5f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
