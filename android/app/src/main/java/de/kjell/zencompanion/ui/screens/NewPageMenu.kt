package de.kjell.zencompanion.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import de.kjell.zencompanion.R
import de.kjell.zencompanion.ui.browser.BrowserPages
import de.kjell.zencompanion.ui.browser.PageSession
import de.kjell.zencompanion.ui.browser.PrivateBrowsing

/** What kind of blank page the new page button opens. */
internal enum class NewPageKind { NORMAL, PRIVATE, LITTLE_TARA }

/**
 * Opens a blank page of [kind]. A private page needs a WebView with profiles:
 * without one the page opens as a normal one.
 */
internal fun BrowserPages.openBlank(kind: NewPageKind): PageSession =
    open(
        null,
        profile = if (kind == NewPageKind.PRIVATE && PrivateBrowsing.isSupported) PrivateBrowsing.newProfile() else null,
        littleTara = kind == NewPageKind.LITTLE_TARA,
    )

/**
 * What a long press on the new page button offers besides the plain page: a
 * private page (no history, website data of its own) and a Little Tara page
 * (browses as usual, but stays out of the spaces' synced tabs).
 */
@Composable
internal fun NewPageMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onNewPrivatePage: () -> Unit,
    onNewLittleTaraPage: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.new_private_page)) },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_incognito), contentDescription = null)
            },
            onClick = {
                onDismiss()
                onNewPrivatePage()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.new_little_tara_page)) },
            leadingIcon = { Icon(Icons.Outlined.Cloud, contentDescription = null) },
            onClick = {
                onDismiss()
                onNewLittleTaraPage()
            },
        )
    }
}
