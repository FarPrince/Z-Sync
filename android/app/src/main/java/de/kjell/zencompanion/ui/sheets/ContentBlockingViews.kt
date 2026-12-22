package de.kjell.zencompanion.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.kjell.zencompanion.R
import de.kjell.zencompanion.data.BlockCategory
import de.kjell.zencompanion.data.ContentBlocking
import de.kjell.zencompanion.data.CookieBannerMode
import de.kjell.zencompanion.data.WebProtection
import de.kjell.zencompanion.data.FilterList
import de.kjell.zencompanion.ui.theme.ZenListGroup
import de.kjell.zencompanion.ui.theme.ZenListItem
import de.kjell.zencompanion.ui.theme.ZenListSectionLabel
import de.kjell.zencompanion.ui.theme.ZenSwitchListItem
import de.kjell.zencompanion.ui.theme.ZenType

internal val BlockCategory.icon: ImageVector
    get() = when (this) {
        BlockCategory.ADS -> Icons.Outlined.PanTool
        BlockCategory.TRACKERS -> Icons.Outlined.VisibilityOff
        BlockCategory.COOKIE_BANNERS -> Icons.Outlined.Cookie
    }

internal val CookieBannerMode.title: Int
    get() = when (this) {
        CookieBannerMode.DECLINE -> R.string.browser_cookie_mode_decline
        CookieBannerMode.ACCEPT -> R.string.browser_cookie_mode_accept
        CookieBannerMode.OFF -> R.string.browser_cookie_mode_off
    }

private val CookieBannerMode.detail: Int
    get() = when (this) {
        CookieBannerMode.DECLINE -> R.string.blocking_cookie_mode_decline_detail
        CookieBannerMode.ACCEPT -> R.string.blocking_cookie_mode_accept_detail
        CookieBannerMode.OFF -> R.string.blocking_cookie_mode_off_detail
    }

internal val BlockCategory.title: Int
    get() = when (this) {
        BlockCategory.ADS -> R.string.blocking_ads
        BlockCategory.TRACKERS -> R.string.blocking_trackers
        BlockCategory.COOKIE_BANNERS -> R.string.blocking_cookie_banners
    }

private val WebProtection.icon: ImageVector
    get() = when (this) {
        WebProtection.FINGERPRINTING -> Icons.Outlined.Fingerprint
        WebProtection.COOKIE_EXPIRY -> Icons.Outlined.Schedule
        WebProtection.GOOGLE_SIGN_IN_PROMPTS -> Icons.Outlined.AccountCircle
        WebProtection.GLOBAL_PRIVACY_CONTROL -> Icons.Outlined.Shield
        WebProtection.REFERRER -> Icons.Outlined.Public
        WebProtection.THIRD_PARTY_COOKIES -> Icons.Outlined.Cookie
    }

private val WebProtection.title: Int
    get() = when (this) {
        WebProtection.FINGERPRINTING -> R.string.protection_fingerprinting
        WebProtection.COOKIE_EXPIRY -> R.string.protection_cookie_expiry
        WebProtection.GOOGLE_SIGN_IN_PROMPTS -> R.string.protection_google_sign_in
        WebProtection.GLOBAL_PRIVACY_CONTROL -> R.string.protection_gpc
        WebProtection.REFERRER -> R.string.protection_referrer
        WebProtection.THIRD_PARTY_COOKIES -> R.string.protection_third_party_cookies
    }

private val WebProtection.detail: Int
    get() = when (this) {
        WebProtection.FINGERPRINTING -> R.string.protection_fingerprinting_detail
        WebProtection.COOKIE_EXPIRY -> R.string.protection_cookie_expiry_detail
        WebProtection.GOOGLE_SIGN_IN_PROMPTS -> R.string.protection_google_sign_in_detail
        WebProtection.GLOBAL_PRIVACY_CONTROL -> R.string.protection_gpc_detail
        WebProtection.REFERRER -> R.string.protection_referrer_detail
        WebProtection.THIRD_PARTY_COOKIES -> R.string.protection_third_party_cookies_detail
    }

/** The banner choice: the row names it and says what it does, a menu changes it. */
@Composable
private fun CookieModeRow(mode: CookieBannerMode, onChange: (CookieBannerMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        ZenListItem(
            headline = stringResource(R.string.blocking_cookie_banners),
            supportingText = stringResource(mode.detail),
            onClick = { expanded = true },
            leadingContent = { Icon(BlockCategory.COOKIE_BANNERS.icon, contentDescription = null) },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(mode.title))
                    Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CookieBannerMode.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.title)) },
                    onClick = {
                        expanded = false
                        onChange(option)
                    },
                    trailingIcon = if (option == mode) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** "Content blocking" in Settings: the switches for every site. */
@Composable
internal fun SettingsContentBlockingBody(onOpenRegionalFilters: () -> Unit) {
    val settings by ContentBlocking.settings.collectAsState()
    ZenListGroup {
        for (category in listOf(BlockCategory.ADS, BlockCategory.TRACKERS)) {
            ZenSwitchListItem(
                headline = stringResource(category.title),
                icon = category.icon,
                checked = settings.isOn(category),
                onCheckedChange = { ContentBlocking.update(settings.with(category, it)) },
            )
        }
        CookieModeRow(settings.cookieBannerMode) { ContentBlocking.update(settings.copy(cookieBannerMode = it)) }
        ZenSwitchListItem(
            headline = stringResource(R.string.blocking_cosmetic),
            supportingText = stringResource(
                if (settings.ads) R.string.blocking_cosmetic_detail else R.string.blocking_off_in_settings,
            ),
            icon = Icons.Outlined.HideImage,
            checked = settings.cosmetic,
            onCheckedChange = { ContentBlocking.update(settings.copy(cosmetic = it)) },
            enabled = settings.ads,
        )
        // Only a chevron on the right: what is on shows on the page itself.
        ZenListItem(
            headline = stringResource(R.string.blocking_regional),
            supportingText = if (settings.ads) null else stringResource(R.string.blocking_off_in_settings),
            onClick = onOpenRegionalFilters,
            enabled = settings.ads,
            leadingContent = { Icon(Icons.Outlined.Language, contentDescription = null) },
            trailingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
        )
    }
}

/** The "Regional filters" page: one switch per language, off while ad blocking is off. */
@Composable
internal fun SettingsRegionalFiltersBody() {
    val settings by ContentBlocking.settings.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ZenListGroup {
            for (list in FilterList.regional) {
                ZenSwitchListItem(
                    headline = list.title ?: list.id,
                    icon = Icons.Outlined.Language,
                    checked = list.id in settings.enabledRegionalLists,
                    onCheckedChange = { ContentBlocking.update(settings.withRegionalList(list.id, it)) },
                    enabled = settings.ads,
                )
            }
        }
        Text(
            text = stringResource(R.string.blocking_regional_footer),
            style = ZenType.rounded(12, FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
    ZenListSectionLabel(stringResource(R.string.protection_section), spaced = true)
    ZenListGroup {
        for (protection in WebProtection.entries) {
            ZenSwitchListItem(
                headline = stringResource(protection.title),
                supportingText = stringResource(protection.detail),
                icon = protection.icon,
                checked = settings.protects(protection),
                onCheckedChange = { ContentBlocking.update(settings.withProtection(protection, it)) },
            )
        }
    }
}
