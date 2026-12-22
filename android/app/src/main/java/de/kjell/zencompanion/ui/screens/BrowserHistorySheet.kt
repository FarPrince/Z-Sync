package de.kjell.zencompanion.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.kjell.zencompanion.R
import de.kjell.zencompanion.ui.sheets.ZenSheet
import de.kjell.zencompanion.ui.theme.LocalZenColors
import de.kjell.zencompanion.ui.theme.ZenSheetTopBar

/** The browser's history, this phone's own: the pages it opened, grouped by day. */
@Composable
internal fun BrowserHistorySheet(
    onOpenUrl: (String) -> Unit,
    onClose: () -> Unit,
) {
    val zen = LocalZenColors.current
    // The sheet's own fill is the grouped ground: its shape stays the sheet's
    // (rounded, inset like Settings), instead of a plain rectangle painted
    // inside it.
    ZenSheet(onDismiss = onClose, skipPartiallyExpanded = true, containerColor = zen.grouped) {
        Column(modifier = Modifier.fillMaxSize()) {
            ZenSheetTopBar(title = stringResource(R.string.sidebar_history), onClose = onClose)
            BrowserHistoryContent(onOpen = onOpenUrl, modifier = Modifier.weight(1f))
        }
    }
}
