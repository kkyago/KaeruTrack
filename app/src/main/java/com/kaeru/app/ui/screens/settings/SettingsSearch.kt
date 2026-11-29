package com.kaeru.app.ui.screens.settings

/*
 * Adaptado da busca de configurações do Metrolist (GPL-3.0)
 * https://github.com/MetrolistGroup/Metrolist
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kaeru.app.R

/**
 * Telas de configuração alcançáveis pela busca.
 */
enum class SettingsPage(val titleRes: Int) {
    HOME(R.string.settings),
    APPEARANCE(R.string.themes_and_appearance),
    BACKUP(R.string.settings_backup),
    UPDATE(R.string.updates),
    ABOUT(R.string.about),
}

@Composable
fun settingsPageIcon(page: SettingsPage): Painter = when (page) {
    SettingsPage.HOME -> rememberVectorPainter(Icons.Outlined.Settings)
    SettingsPage.APPEARANCE -> rememberVectorPainter(Icons.Outlined.Palette)
    SettingsPage.BACKUP -> painterResource(R.drawable.ic_backup)
    SettingsPage.UPDATE -> painterResource(R.drawable.ic_update)
    SettingsPage.ABOUT -> rememberVectorPainter(Icons.Outlined.Info)
}

/**
 * Item pesquisável. `itemId` nulo representa a própria página.
 */
data class SettingsSearchEntry(
    val page: SettingsPage,
    val itemId: String? = null,
    val title: String,
    val description: String? = null,
    val valueLabel: String? = null,
    val icon: Painter? = null,
)

data class SettingsSearchResult(
    val page: SettingsPage,
    val itemId: String?,
    val title: String,
    val supportingText: String?,
    val icon: Painter? = null,
)

/**
 * Todos os itens das subtelas, com os mesmos textos exibidos nelas.
 */
@Composable
fun rememberSettingsSearchEntries(): List<SettingsSearchEntry> {
    val entries = listOf(
        SettingsSearchEntry(
            page = SettingsPage.APPEARANCE,
            itemId = "theme",
            title = stringResource(R.string.theme),
            description = stringResource(R.string.theme_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.APPEARANCE,
            itemId = "swipe_to_delete",
            title = stringResource(R.string.swipe_to_delete),
            description = stringResource(R.string.swipe_to_delete_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.APPEARANCE,
            itemId = "slim_nav_bar",
            title = stringResource(R.string.slim_nav_bar),
            description = stringResource(R.string.slim_nav_bar_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.APPEARANCE,
            itemId = "floating_nav_bar",
            title = stringResource(R.string.floating_nav_bar),
            description = stringResource(R.string.floating_nav_bar_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.APPEARANCE,
            itemId = "floating_top_bar",
            title = stringResource(R.string.floating_top_bar),
            description = stringResource(R.string.floating_top_bar_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.APPEARANCE,
            itemId = "open_tab",
            title = stringResource(R.string.change_default_open_tab),
            description = stringResource(R.string.default_open_tab_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.APPEARANCE,
            itemId = "history_filter",
            title = stringResource(R.string.change_default_history_chip),
            description = stringResource(R.string.default_history_filter_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.BACKUP,
            itemId = "backup_action",
            title = stringResource(R.string.backup_action),
            description = stringResource(R.string.backup_action_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.BACKUP,
            itemId = "restore_action",
            title = stringResource(R.string.restore_action),
            description = stringResource(R.string.restore_action_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.UPDATE,
            itemId = "auto_verify",
            title = stringResource(R.string.auto_verify),
        ),
        SettingsSearchEntry(
            page = SettingsPage.UPDATE,
            itemId = "check_for_updates",
            title = stringResource(R.string.check_for_updates),
            description = stringResource(R.string.check_for_updates_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.UPDATE,
            itemId = "update_notifications",
            title = stringResource(R.string.update_notifications),
            description = stringResource(R.string.update_notifications_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.UPDATE,
            itemId = "share_apk",
            title = stringResource(R.string.share_app_apk),
            description = stringResource(R.string.share_app_apk_description),
        ),
        SettingsSearchEntry(
            page = SettingsPage.ABOUT,
            itemId = "source_code",
            title = stringResource(R.string.source_code),
            description = stringResource(R.string.source_code_label),
        ),
        SettingsSearchEntry(
            page = SettingsPage.ABOUT,
            itemId = "license",
            title = stringResource(R.string.license),
            description = stringResource(R.string.license_label),
        ),
    )
    return entries
}

@Composable
fun rememberSettingsSearchResults(
    entries: List<SettingsSearchEntry>,
    query: String,
): List<SettingsSearchResult> {
    val normalized = query.trim().lowercase()
    return remember(entries, normalized) {
        if (normalized.isEmpty()) {
            emptyList()
        } else {
            entries.mapNotNull { entry ->
                val titleMatches = entry.title.lowercase().contains(normalized)
                val descriptionMatches = entry.description?.lowercase()?.contains(normalized) == true
                val valueMatches = entry.valueLabel?.lowercase()?.contains(normalized) == true
                if (!titleMatches && !descriptionMatches && !valueMatches) {
                    null
                } else {
                    val context = when {
                        valueMatches -> entry.valueLabel
                        descriptionMatches -> entry.description
                        else -> null
                    }
                    SettingsSearchResult(
                        page = entry.page,
                        itemId = entry.itemId,
                        title = entry.title,
                        supportingText = context,
                        icon = entry.icon,
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsSearchResults(
    results: List<SettingsSearchResult>,
    query: String,
    onResultSelected: (SettingsPage, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (results.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_search_no_results),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_search_no_results_desc, query),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        results.forEachIndexed { index, result ->
            SearchResultRow(
                result = result,
                query = query,
                first = index == 0,
                last = index == results.lastIndex,
                onResultSelected = onResultSelected,
            )
        }
    }
}

@Composable
private fun SearchResultRow(
    result: SettingsSearchResult,
    query: String,
    first: Boolean,
    last: Boolean,
    onResultSelected: (SettingsPage, String?) -> Unit,
) {
    val pageTitle = stringResource(result.page.titleRes)
    val isHome = result.page == SettingsPage.HOME
    val supportingText = result.supportingText
        ?: if (!isHome && result.itemId != null) pageTitle else null
    Surface(
        onClick = { onResultSelected(result.page, result.itemId) },
        modifier = Modifier.fillMaxWidth(),
        shape = connectedShape(first, last, outer = 20.dp, inner = 5.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Icon(
                    painter = result.icon ?: settingsPageIcon(result.page),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = highlightSearchMatches(result.title, query),
                    style = MaterialTheme.typography.bodyLarge,
                )
                supportingText?.let {
                    Text(
                        text = highlightSearchMatches(it, query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!isHome && result.itemId != null && supportingText != pageTitle) {
                    Text(
                        text = highlightSearchMatches(pageTitle, query),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Realce idêntico ao do Metrolist: texto escuro sobre amarelo.
 */
fun highlightSearchMatches(text: String, query: String): AnnotatedString {
    val match = query.trim()
    if (match.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var currentIndex = 0
        while (currentIndex < text.length) {
            val matchIndex = text.indexOf(match, startIndex = currentIndex, ignoreCase = true)
            if (matchIndex < 0) {
                append(text.substring(currentIndex))
                break
            }
            append(text.substring(currentIndex, matchIndex))
            withStyle(
                SpanStyle(
                    color = Color(0xFF211A00),
                    background = Color(0xFFFFD54F),
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(text.substring(matchIndex, matchIndex + match.length))
            }
            currentIndex = matchIndex + match.length
        }
    }
}

fun connectedShape(first: Boolean, last: Boolean, outer: Dp, inner: Dp): Shape = RoundedCornerShape(
    topStart = if (first) outer else inner,
    topEnd = if (first) outer else inner,
    bottomStart = if (last) outer else inner,
    bottomEnd = if (last) outer else inner,
)
