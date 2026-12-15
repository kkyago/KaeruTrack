package com.kaeru.app.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kaeru.app.AppDestinations
import com.kaeru.app.R
import com.kaeru.app.tracking.TrackingViewModel
import com.kaeru.app.ui.components.ExpressiveSelectionMenu
import com.kaeru.app.ui.components.IconSwitch
import com.kaeru.app.ui.components.Material3SettingsGroup
import com.kaeru.app.ui.components.Material3SettingsItem
import com.kaeru.app.ui.screens.TrackingFilter
import com.kaeru.app.ui.theme.KaeruPaletteStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppearanceScreen(
    viewModel: TrackingViewModel,
    onBack: () -> Unit,
    onEditColorsClick: () -> Unit,
    highlightItemId: String? = null
) {
    val isSwipeEnabled by viewModel.isSwipeToDeleteEnabled.collectAsState()
    val isSlimNav by viewModel.isSlimNav.collectAsState()
    val floatingNavBar by viewModel.floatingNavBar.collectAsState()
    val floatingTopBar by viewModel.floatingTopBar.collectAsState()
    val currentTab by viewModel.defaultOpenTab.collectAsState()
    val currentFilter by viewModel.defaultHistoryFilter.collectAsState()
    val paletteStyle by viewModel.paletteStyle.collectAsState()
    var showTabMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showPaletteMenu by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.themes_and_appearance),
                        fontWeight = MaterialTheme.typography.titleLargeEmphasized.fontWeight,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Material3SettingsGroup(
                title = stringResource(R.string.theme),
                highlightItemId = highlightItemId,
                items = buildList {
                    add(
                        Material3SettingsItem(
                            id = "theme",
                            title = { Text(stringResource(R.string.theme)) },
                            description = { Text(stringResource(R.string.theme_description)) },
                            onClick = onEditColorsClick
                        )
                    )
                    add(
                        Material3SettingsItem(
                            id = "palette_style",
                            title = { Text(stringResource(R.string.theme_palette_style)) },
                            description = { Text(stringResource(R.string.theme_palette_style_summary)) },
                            valueLabel = paletteStyleLabel(paletteStyle),
                            onClick = { showPaletteMenu = true },
                            menuExpanded = showPaletteMenu,
                            menu = { anchorOffset ->
                                ExpressiveSelectionMenu(
                                    expanded = showPaletteMenu,
                                    onDismissRequest = { showPaletteMenu = false },
                                    options = KaeruPaletteStyle.entries,
                                    selectedOption = paletteStyle,
                                    onOptionSelected = { viewModel.setPaletteStyle(it) },
                                    optionLabel = { paletteStyleLabel(it) },
                                    anchorOffset = anchorOffset
                                )
                            }
                        )
                    )
                }
            )
            Spacer(modifier = Modifier.height(16.dp))
            Material3SettingsGroup(
                title = stringResource(R.string.appearance),
                highlightItemId = highlightItemId,
                items = listOf(
                    Material3SettingsItem(
                        id = "swipe_to_delete",
                        title = { Text(stringResource(R.string.swipe_to_delete)) },
                        description = { Text(stringResource(R.string.swipe_to_delete_description)) },
                        trailingContent = {
                            IconSwitch(
                                checked = isSwipeEnabled,
                                onCheckedChange = { isEnabled ->
                                    viewModel.toggleSwipeToDelete(isEnabled)
                                }
                            )
                        },
                        onClick = { viewModel.toggleSwipeToDelete(!isSwipeEnabled) }
                    ),
                    Material3SettingsItem(
                        id = "slim_nav_bar",
                        title = { Text(stringResource(R.string.slim_nav_bar)) },
                        description = { Text(stringResource(R.string.slim_nav_bar_description)) },
                        // The floating bar replaces the slim bar, as in Metrolist.
                        enabled = !floatingNavBar,
                        trailingContent = {
                            IconSwitch(
                                checked = isSlimNav,
                                onCheckedChange = { isEnabled ->
                                    viewModel.toggleSlimNav(isEnabled)
                                },
                                enabled = !floatingNavBar
                            )
                        },
                        onClick = if (floatingNavBar) {
                            null
                        } else {
                            { viewModel.toggleSlimNav(!isSlimNav) }
                        }
                    ),
                    Material3SettingsItem(
                        id = "floating_nav_bar",
                        title = { Text(stringResource(R.string.floating_nav_bar)) },
                        description = { Text(stringResource(R.string.floating_nav_bar_description)) },
                        trailingContent = {
                            IconSwitch(
                                checked = floatingNavBar,
                                onCheckedChange = { isEnabled ->
                                    viewModel.toggleFloatingNavBar(isEnabled)
                                }
                            )
                        },
                        onClick = { viewModel.toggleFloatingNavBar(!floatingNavBar) }
                    ),
                    Material3SettingsItem(
                        id = "floating_top_bar",
                        title = { Text(stringResource(R.string.floating_top_bar)) },
                        description = { Text(stringResource(R.string.floating_top_bar_description)) },
                        trailingContent = {
                            IconSwitch(
                                checked = floatingTopBar,
                                onCheckedChange = { isEnabled ->
                                    viewModel.toggleFloatingTopBar(isEnabled)
                                }
                            )
                        },
                        onClick = { viewModel.toggleFloatingTopBar(!floatingTopBar) }
                    ),
                    Material3SettingsItem(
                        id = "open_tab",
                        title = { Text(stringResource(R.string.change_default_open_tab)) },
                        description = { Text(stringResource(R.string.default_open_tab_description)) },
                        valueLabel = tabLabel(currentTab),
                        onClick = { showTabMenu = true },
                        menuExpanded = showTabMenu,
                        menu = { anchorOffset ->
                            ExpressiveSelectionMenu(
                                expanded = showTabMenu,
                                onDismissRequest = { showTabMenu = false },
                                options = AppDestinations.entries.filter { it != AppDestinations.SETTINGS },
                                selectedOption = currentTab,
                                onOptionSelected = { viewModel.setDefaultTab(it) },
                                optionLabel = { tabLabel(it) },
                                anchorOffset = anchorOffset
                            )
                        }
                    ),
                    Material3SettingsItem(
                        id = "history_filter",
                        title = { Text(stringResource(R.string.change_default_history_chip)) },
                        description = { Text(stringResource(R.string.default_history_filter_description)) },
                        valueLabel = filterLabel(currentFilter),
                        onClick = { showFilterMenu = true },
                        menuExpanded = showFilterMenu,
                        menu = { anchorOffset ->
                            ExpressiveSelectionMenu(
                                expanded = showFilterMenu,
                                onDismissRequest = { showFilterMenu = false },
                                options = TrackingFilter.entries,
                                selectedOption = currentFilter,
                                onOptionSelected = { viewModel.setDefaultHistoryFilter(it) },
                                optionLabel = { filterLabel(it) },
                                anchorOffset = anchorOffset
                            )
                        }
                    )
                )
            )
        }
    }
}

@Composable
private fun tabLabel(destination: AppDestinations): String = when (destination) {
    AppDestinations.HISTORY -> stringResource(R.string.history_tab_label)
    AppDestinations.CHARTS -> stringResource(R.string.home_stats)
    AppDestinations.SETTINGS -> stringResource(R.string.settings)
}

@Composable
private fun filterLabel(filter: TrackingFilter): String = when (filter) {
    TrackingFilter.IN_TRANSIT -> stringResource(R.string.in_transit_label)
    TrackingFilter.DELIVERED -> stringResource(R.string.delivered_label)
    TrackingFilter.ALL -> stringResource(R.string.all_label)
}

@Composable
private fun paletteStyleLabel(style: KaeruPaletteStyle): String = when (style) {
    KaeruPaletteStyle.DYNAMIC -> stringResource(R.string.theme_palette_dynamic)
    KaeruPaletteStyle.TONAL_SPOT -> stringResource(R.string.theme_palette_tonal_spot)
    KaeruPaletteStyle.VIBRANT -> stringResource(R.string.theme_palette_vibrant)
    KaeruPaletteStyle.EXPRESSIVE -> stringResource(R.string.theme_palette_expressive)
    KaeruPaletteStyle.RAINBOW -> stringResource(R.string.theme_palette_rainbow)
    KaeruPaletteStyle.FRUIT_SALAD -> stringResource(R.string.theme_palette_fruit_salad)
    KaeruPaletteStyle.MONOCHROME -> stringResource(R.string.theme_palette_monochrome)
    KaeruPaletteStyle.NEUTRAL -> stringResource(R.string.theme_palette_neutral)
    KaeruPaletteStyle.CONTENT -> stringResource(R.string.theme_palette_content)
}
