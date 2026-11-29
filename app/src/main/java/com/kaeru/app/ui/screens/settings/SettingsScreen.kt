package com.kaeru.app.ui.screens.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kaeru.app.R
import com.kaeru.app.data.utils.GithubRelease
import com.kaeru.app.tracking.TrackingViewModel
import com.kaeru.app.ui.components.ExpressiveSelectionMenu
import com.kaeru.app.ui.components.ReleaseNotesCard
import com.kaeru.app.ui.components.segmentedGroupShape
import com.kaeru.app.ui.components.trackPressPosition

private data class SettingsEntry(
    val id: String,
    val title: String,
    val description: String? = null,
    val valueLabel: String? = null,
    val icon: Painter,
    val badge: Boolean = false,
    val menu: (@Composable BoxScope.(IntOffset) -> Unit)? = null,
    val menuExpanded: Boolean = false,
    val onClick: () -> Unit,
)

private data class SettingsSection(
    val title: String,
    val entries: List<SettingsEntry>,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    viewModel: TrackingViewModel,
    onBack: () -> Unit,
    onAppearanceClick: () -> Unit = {},
    onBackupClick: () -> Unit = {},
    onUpdaterClick: () -> Unit = {},
    onAboutClick: () -> Unit = {},
    onSearchResultSelected: (SettingsPage, String?) -> Unit = { _, _ -> },
    updateRelease: GithubRelease?
) {
    val uriHandler = LocalUriHandler.current
    val checkUpdatesEnabled by viewModel.checkUpdatesOnStart.collectAsState()
    val activity = LocalActivity.current
    var showLanguageMenu by remember { mutableStateOf(false) }
    val appLanguage by viewModel.appLanguage.collectAsState()
    var showChangelog by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val languageName = LanguageCodeToName.getOrElse(appLanguage) {
        stringResource(R.string.system_default)
    }

    val sections = buildList {
        add(
            SettingsSection(
                title = stringResource(R.string.settings_interface),
                entries = listOf(
                    SettingsEntry(
                        id = "theme",
                        title = stringResource(R.string.settings_themes),
                        description = stringResource(R.string.settings_themes_description),
                        icon = rememberVectorPainter(Icons.Outlined.Palette),
                        onClick = onAppearanceClick,
                    ),
                    SettingsEntry(
                        id = "language",
                        title = stringResource(R.string.app_language),
                        valueLabel = languageName,
                        icon = rememberVectorPainter(Icons.Outlined.Language),
                        menu = { anchorOffset ->
                            ExpressiveSelectionMenu(
                                expanded = showLanguageMenu,
                                onDismissRequest = { showLanguageMenu = false },
                                options = listOf(SYSTEM_DEFAULT) + LanguageCodeToName.keys.toList(),
                                selectedOption = appLanguage,
                                onOptionSelected = { code ->
                                    viewModel.setLanguage(code)
                                    activity?.recreate()
                                },
                                optionLabel = { code ->
                                    LanguageCodeToName.getOrElse(code) {
                                        stringResource(R.string.system_default)
                                    }
                                },
                                anchorOffset = anchorOffset,
                            )
                        },
                        onClick = { showLanguageMenu = true },
                        menuExpanded = showLanguageMenu,
                    ),
                ),
            ),
        )
        add(
            SettingsSection(
                title = stringResource(R.string.settings_storage),
                entries = listOf(
                    SettingsEntry(
                        id = "backup",
                        title = stringResource(R.string.settings_backup),
                        description = stringResource(R.string.settings_backup_description),
                        icon = painterResource(R.drawable.ic_backup),
                        onClick = onBackupClick,
                    ),
                ),
            ),
        )
        add(
            SettingsSection(
                title = stringResource(R.string.settings_system),
                entries = buildList {
                    add(
                        SettingsEntry(
                            id = "updater",
                            title = stringResource(R.string.settings_updater),
                            description = stringResource(R.string.settings_updater_description),
                            icon = painterResource(R.drawable.ic_update),
                            onClick = onUpdaterClick,
                        ),
                    )
                    add(
                        SettingsEntry(
                            id = "changelog",
                            title = stringResource(R.string.changelog_title),
                            description = stringResource(R.string.changelog_description),
                            icon = rememberVectorPainter(Icons.Outlined.Newspaper),
                            onClick = { showChangelog = true },
                        ),
                    )
                    add(
                        SettingsEntry(
                            id = "about",
                            title = stringResource(R.string.settings_about),
                            description = stringResource(R.string.settings_about_description),
                            icon = rememberVectorPainter(Icons.Outlined.Info),
                            onClick = onAboutClick,
                        ),
                    )
                    updateRelease?.let { release ->
                        if (checkUpdatesEnabled) {
                            add(
                                SettingsEntry(
                                    id = "update",
                                    title = stringResource(R.string.new_version_available),
                                    description = stringResource(R.string.new_version_available_description),
                                    valueLabel = release.tagName,
                                    icon = painterResource(R.drawable.ic_update),
                                    badge = true,
                                    onClick = { uriHandler.openUri(release.htmlUrl) },
                                ),
                            )
                        }
                    }
                },
            ),
        )
    }

    val normalizedQuery = query.trim()
    val homeEntries = sections.flatMap { it.entries }
    val searchEntries = homeEntries.map { entry ->
        SettingsSearchEntry(
            page = SettingsPage.HOME,
            itemId = entry.id,
            title = entry.title,
            description = entry.description,
            valueLabel = entry.valueLabel,
            icon = entry.icon,
        )
    } + rememberSettingsSearchEntries()
    val searchResults = rememberSettingsSearchResults(searchEntries, normalizedQuery)

    val onSearchResultClick: (SettingsPage, String?) -> Unit = { page, itemId ->
        if (page == SettingsPage.HOME) {
            homeEntries.firstOrNull { it.id == itemId }?.onClick?.invoke()
        } else {
            onSearchResultSelected(page, itemId)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings),
                        fontWeight = MaterialTheme.typography.titleLargeEmphasized.fontWeight,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = null,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item("search") {
                SettingsSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            if (normalizedQuery.isBlank()) {
                items(sections, key = { it.title }) { section ->
                    SettingsSectionView(section)
                }
            } else {
                item("results") {
                    SettingsSearchResults(
                        results = searchResults,
                        query = normalizedQuery,
                        onResultSelected = onSearchResultClick,
                    )
                }
            }

            if (updateRelease != null && checkUpdatesEnabled) {
                item("release") {
                    ReleaseNotesCard(release = updateRelease)
                }
            }
        }
    }

    if (showChangelog) {
        ChangelogSheet(onDismiss = { showChangelog = false })
    }
}

@Composable
private fun SettingsSectionView(section: SettingsSection) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = section.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 16.dp, end = 32.dp, top = 8.dp, bottom = 12.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            section.entries.forEachIndexed { index, entry ->
                SettingsNavigationRow(
                    entry = entry,
                    first = index == 0,
                    last = index == section.entries.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun SettingsNavigationRow(
    entry: SettingsEntry,
    first: Boolean,
    last: Boolean,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = segmentedGroupShape(first, last, pressed)
    val containerColor by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        label = "settingsRow",
    )
    var menuOffset by remember { mutableStateOf(IntOffset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .trackPressPosition { position -> menuOffset = position.round() },
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = entry.onClick,
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = entry.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            entry.description?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (entry.badge) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error),
            )
            Spacer(Modifier.width(8.dp))
        }
        entry.valueLabel?.let { value ->
            Spacer(Modifier.width(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                maxLines = 2,
                modifier = Modifier.widthIn(max = 104.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            imageVector = when {
                entry.menu == null -> Icons.Outlined.ChevronRight
                entry.menuExpanded -> Icons.Outlined.KeyboardArrowUp
                else -> Icons.Outlined.KeyboardArrowDown
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
        entry.menu?.invoke(this, menuOffset)
    }
}

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_search_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(36.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

val SYSTEM_DEFAULT = "system"
val LanguageCodeToName = mapOf(
    "en" to "English",
    "pt-BR" to "Português (Brasil)",
    "es" to "Spanish"
)
