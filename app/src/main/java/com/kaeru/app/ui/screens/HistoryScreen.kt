package com.kaeru.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kaeru.app.tracking.database.TrackingEntity
import com.kaeru.app.tracking.TrackingViewModel
import java.util.concurrent.TimeUnit
import com.kaeru.app.R
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign.Companion.Center
import com.kaeru.app.tracking.utils.DateUtils
import com.kaeru.app.ui.components.AddPackageSheet
import com.kaeru.app.ui.components.LocalFloatingBottomBarInset
import com.kaeru.app.ui.components.LocalFloatingTopBarInset
import com.kaeru.app.ui.components.TransitCalendarDialog
import kotlin.math.abs
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import com.kaeru.app.ui.components.AnimatedFilterChip
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.ColorFilter
import com.kaeru.app.tracking.utils.isDeliveredStatus
import com.kaeru.app.tracking.utils.rememberBooleanPreference
import com.kaeru.app.tracking.utils.rememberEnumPreference
import com.kaeru.app.ui.components.SortHeader
import com.kaeru.app.ui.components.SortControlsRow
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.kaeru.app.ui.components.LibrarySearchHeader
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.KeyboardArrowUp

enum class OrderType { DATE_ADDED, ALPHABETIC, LAST_UPDATED }
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: TrackingViewModel,
    currentFilter: TrackingFilter,
    onFilterChange: (TrackingFilter) -> Unit,
    onNavigateToResult: (String) -> Unit,
    onTrackPackage: (String, String) -> Unit
) {
    val history by viewModel.historyList.collectAsState()
    var sortType by rememberEnumPreference("PREF_SORT_TYPE", OrderType.LAST_UPDATED)
    var sortDescending by rememberBooleanPreference("PREF_SORT_DESC", true)
    val backgroundColor = MaterialTheme.colorScheme.background
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onBackground = MaterialTheme.colorScheme.onBackground
    val filteredHistory = remember(history, currentFilter, sortType, sortDescending, searchQuery) {
        val statusFiltered = when (currentFilter) {
            TrackingFilter.IN_TRANSIT -> history.filter { !it.lastStatus.isDeliveredStatus() }
            TrackingFilter.DELIVERED -> history.filter { it.lastStatus.isDeliveredStatus() }
            TrackingFilter.ALL -> history
        }

        val searchFiltered = if (searchQuery.isNotBlank()) {
            statusFiltered.filter {
                it.description.contains(searchQuery, ignoreCase = true) ||
                        it.code.contains(searchQuery, ignoreCase = true)
            }
        } else {
            statusFiltered
        }

        when (sortType) {
            OrderType.ALPHABETIC -> {
                if (sortDescending) {
                    searchFiltered.sortedByDescending { it.description.ifBlank { it.code }.lowercase() }
                } else {
                    searchFiltered.sortedBy { it.description.ifBlank { it.code }.lowercase() }
                }
            }
            OrderType.DATE_ADDED -> {
                if (sortDescending) {
                    searchFiltered.sortedByDescending { it.savedAt }
                } else {
                    searchFiltered.sortedBy { it.savedAt }
                }
            }
            OrderType.LAST_UPDATED -> {
                if (sortDescending) {
                    searchFiltered
                } else {
                    searchFiltered.reversed()
                }
            }
        }
    }
    val inTransitCount = remember(history) { history.count { !it.lastStatus.isDeliveredStatus() } }
    val deliveredCount = remember(history) { history.count { it.lastStatus.isDeliveredStatus() } }
    val allCount = history.size
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isSwipeEnabled by viewModel.isSwipeToDeleteEnabled.collectAsState()
    val selectedPackages by viewModel.selectedPackages.collectAsState()
    val isSelectionMode = selectedPackages.isNotEmpty()

    val listState = rememberLazyListState()
    val showScrollToTopFab by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }
    var showAddSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = isSelectionMode) {
        viewModel.clearSelection()
    }

    val deletedOrder = stringResource(R.string.deleted_order)
    val undoAction = stringResource(R.string.undo_action)

    LaunchedEffect(Unit) {
        viewModel.undoDeleteEvent.collect { deletedItems ->
            if (deletedItems.isNotEmpty()) {
                val result = snackbarHostState.showSnackbar(
                    message = deletedOrder,
                    actionLabel = undoAction,
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.restorePackages(deletedItems)
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = Color.Transparent,
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = LocalFloatingBottomBarInset.current)
            ) {
                AnimatedVisibility(
                    visible = showScrollToTopFab && !isSelectionMode,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(0)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = null
                        )
                    }
                }
                ExtendedFloatingActionButton(
                    onClick = { showAddSheet = true },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null
                        )
                    },
                    text = { Text(stringResource(R.string.add_package)) },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = LocalFloatingTopBarInset.current,
                bottom = 80.dp + LocalFloatingBottomBarInset.current
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedFilterChip(
                            selected = currentFilter == TrackingFilter.IN_TRANSIT,
                            onClick = { onFilterChange(TrackingFilter.IN_TRANSIT) },
                            label = stringResource(R.string.in_transit_label),
                            icon = Icons.Outlined.LocalShipping,
                            count = inTransitCount
                        )

                        AnimatedFilterChip(
                            selected = currentFilter == TrackingFilter.DELIVERED,
                            onClick = { onFilterChange(TrackingFilter.DELIVERED) },
                            label = stringResource(R.string.delivered_label),
                            icon = Icons.Default.CheckCircle,
                            count = deliveredCount
                        )

                        AnimatedFilterChip(
                            selected = currentFilter == TrackingFilter.ALL,
                            onClick = { onFilterChange(TrackingFilter.ALL) },
                            label = stringResource(R.string.all_label),
                            icon = Icons.Default.CheckCircle,
                            count = allCount
                        )
                    }
                    LibrarySearchHeader(
                        isSearchActive = isSearchActive,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onBack = {
                            isSearchActive = false
                            searchQuery = ""
                        },
                        keyboardController = keyboardController,
                        modifier = Modifier.padding(bottom = 0.dp)
                    ) {
                        SortControlsRow(
                            modifier = Modifier.weight(1f),
                            onSearchClick = { isSearchActive = true },
                        ) {
                            SortHeader(
                                sortType = sortType,
                                sortDescending = sortDescending,
                                onSortTypeChange = { sortType = it },
                                onSortDescendingChange = { sortDescending = it },
                                sortTypeText = { type ->
                                    when (type) {
                                        OrderType.DATE_ADDED -> R.string.sort_by_date_added
                                        OrderType.ALPHABETIC -> R.string.sort_by_alphabetic
                                        OrderType.LAST_UPDATED -> R.string.sort_by_last_updated
                                    }
                                }
                            )
                        }
                    }
                }
            }
            if (filteredHistory.isEmpty()) {
                item {
                    EmptyHistoryState(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillParentMaxHeight(1f),
                        onTrackClick = if (history.isEmpty()) {
                            { showAddSheet = true }
                        } else {
                            null
                        }
                    )
                }
            } else {
                items(filteredHistory, key = { it.code }) { item ->
                    val deletedOrder = stringResource(R.string.deleted_order)
                    val undoAction = stringResource(R.string.undo_action)

                    SwipeToDeleteBox(
                        itemKey = item.code,
                        enabled = isSwipeEnabled,
                        onDismiss = {
                            viewModel.deleteTracking(item.code)

                            coroutineScope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = deletedOrder,
                                    actionLabel = undoAction,
                                    duration = SnackbarDuration.Short
                                )

                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreTracking(item)
                                }
                            }
                        },
                        modifier = Modifier.animateItem()
                    ) {
                        val isSelected = selectedPackages.contains(item.code)
                        HistoryCardNew(
                            item = item,
                            isSelected = isSelected,
                            isSelectionMode = isSelectionMode,
                            onClick = {
                                if (isSelectionMode) {
                                    viewModel.togglePackageSelection(item.code)
                                } else {
                                    onNavigateToResult(item.code)
                                }
                            },
                            onLongClick = {
                                viewModel.togglePackageSelection(item.code)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddPackageSheet(
            onDismiss = { showAddSheet = false },
            onTrack = { code, carrier ->
                showAddSheet = false
                onTrackPackage(code, carrier)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryCardNew(
    item: TrackingEntity,
    onClick: () -> Unit,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onLongClick: () -> Unit = {}
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow
    val textColor = MaterialTheme.colorScheme.onSurface
    val subTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val isDelivered = item.lastStatus.isDeliveredStatus()
    val daysCount = remember(item.savedAt) {
        val diff = System.currentTimeMillis() - item.savedAt
        TimeUnit.MILLISECONDS.toDays(diff).coerceAtLeast(0)
    }
    val calculatedDays = remember(item.code, item.lastDate, item.firstDate, item.savedAt, isDelivered) {
        DateUtils.calculateDays(item.lastDate, item.firstDate, item.savedAt, isDelivered)
    }
    val expressiveShapes = remember {
        listOf(
            MaterialShapes.Circle,
            MaterialShapes.Square,
            MaterialShapes.Slanted,
            MaterialShapes.Pill,
            MaterialShapes.Arrow,
            MaterialShapes.Pentagon,
            MaterialShapes.Gem,
            MaterialShapes.Sunny,
            MaterialShapes.Cookie4Sided,
            MaterialShapes.Cookie9Sided,
            MaterialShapes.Clover4Leaf,
            MaterialShapes.Clover8Leaf,
        )
    }
    val shapeIndex = remember(item.code) {
        abs(item.code.hashCode()) % expressiveShapes.size
    }
    val dynamicShape = expressiveShapes[shapeIndex].toShape()
    var showCalendar by remember { mutableStateOf(false) }
    val selectionProgress by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "selectionProgress"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = dynamicShape,
                    color = primaryColor.copy(alpha = 0.1f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawCircle(
                                    color = primaryColor,
                                    radius = size.width * selectionProgress,
                                    center = center
                                )
                            }
                    ) {
                        AnimatedContent(
                            targetState = isSelected,
                            transitionSpec = {
                                (scaleIn(tween(250)) + fadeIn(tween(250))) togetherWith
                                        (scaleOut(tween(250)) + fadeOut(tween(250)))
                            },
                            label = "iconTransition"
                        ) { selected ->
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_package_outlined),
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.description.ifBlank { stringResource(R.string.unnamed_package) },
                        color = textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.code,
                        color = subTextColor,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .then(if (isSelectionMode) Modifier else Modifier.clickable { showCalendar = true })
                        .padding(4.dp)
                ) {
                    Surface(
                        color = primaryColor.copy(alpha = 0.15f),
                        shape = CircleShape,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isDelivered) Icons.Default.CheckCircle else Icons.Outlined.LocalShipping,
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isDelivered) stringResource(R.string.delivered) else stringResource(R.string.in_transit),
                                color = primaryColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.days_ago, calculatedDays),
                        color = subTextColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = Center
                    )

                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = item.lastStatus,
                color = subTextColor,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (showCalendar) {
        TransitCalendarDialog(
            firstDateStr = item.firstDate,
            lastDateStr = item.lastDate,
            savedAt = item.savedAt,
            isDelivered = isDelivered,
            onDismiss = { showCalendar = false }
        )
    }
}

enum class TrackingFilter {
    IN_TRANSIT, DELIVERED, ALL
}

/** Mesmo shape dos cards da lista, para o fundo do swipe acompanhar os cantos. */
private val SwipeToDeleteItemShape = RoundedCornerShape(16.dp)

/**
 * Adaptado 1:1 do QueueTrackSwipeToDismissBox do Metrolist (GPL-3.0):
 * fundo com errorContainer animado, ícone de lixeira que cresce ao passar do
 * threshold e dismiss pela nova API com onDismiss.
 * https://github.com/MetrolistGroup/Metrolist
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SwipeToDeleteBox(
    itemKey: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    val dismissState = remember(itemKey) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            positionalThreshold = positionalThreshold,
        )
    }
    val isThresholdReached = dismissState.targetValue != SwipeToDismissBoxValue.Settled
    LaunchedEffect(isThresholdReached) {
        if (isThresholdReached) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val backgroundColor by animateColorAsState(
        targetValue = if (isThresholdReached) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "swipeBackgroundColor",
    )
    val iconColor by animateColorAsState(
        targetValue = if (isThresholdReached) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "swipeIconColor",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isThresholdReached) 1.2f else 0.9f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "swipeIconScale",
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.clip(SwipeToDeleteItemShape),
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val alignment = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                SwipeToDismissBoxValue.Settled -> Alignment.Center
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (direction == SwipeToDismissBoxValue.Settled) {
                            Color.Transparent
                        } else {
                            backgroundColor
                        }
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment,
            ) {
                if (direction != SwipeToDismissBoxValue.Settled) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    )
                }
            }
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = enabled,
        gesturesEnabled = enabled,
        onDismiss = { onDismiss() },
        content = content,
    )
}

@Composable
fun EmptyHistoryState(
    modifier: Modifier = Modifier,
    onTrackClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_empty_screen),
            contentDescription = null,
            modifier = Modifier
                .size(220.dp)
                .padding(bottom = 24.dp),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant)
        )
        Text(
            text = stringResource(R.string.empty_screen_title),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 22.sp,
            modifier = Modifier
                .padding(bottom = 15.dp),
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.empty_screen_description),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (onTrackClick != null) {
            Spacer(modifier = Modifier.height(24.dp))
            FilledTonalButton(onClick = onTrackClick) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.track_first_package))
            }
        }
    }
}