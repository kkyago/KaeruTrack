@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kaeru.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kaeru.app.AppDestinations

private val FloatingBarHeight = 64.dp
private val FloatingItemHeight = 48.dp
private val FloatingElementSize = 48.dp

/** Altura ocupada pela barra superior flutuante, usada como padding do conteúdo. */
val FloatingTopBarInset = 64.dp

/** Altura ocupada pela barra de navegação flutuante, usada como padding do conteúdo. */
val FloatingBottomBarInset = 80.dp

/** Padding superior a ser aplicado dentro de listas quando a barra superior é flutuante. */
val LocalFloatingTopBarInset = compositionLocalOf { 0.dp }

/** Padding inferior a ser aplicado dentro de listas quando a navegação é flutuante. */
val LocalFloatingBottomBarInset = compositionLocalOf { 0.dp }

/**
 * Floating navigation bar, adapted from Metrolist: a rounded pill with the main tabs
 * plus a separate circular action, floating above the system navigation area.
 */
@Composable
fun FloatingNavigationBar(
    currentTab: AppDestinations,
    onSelect: (AppDestinations) -> Unit,
    modifier: Modifier = Modifier,
    showSettingsBadge: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.height(FloatingBarHeight),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppDestinations.entries
                        .filter { it != AppDestinations.SETTINGS }
                        .forEach { item ->
                            FloatingNavigationItem(
                                item = item,
                                selected = item == currentTab,
                                onClick = { onSelect(item) }
                            )
                        }
                }
            }
            FloatingNavigationSeparateItem(
                item = AppDestinations.SETTINGS,
                showBadge = showSettingsBadge,
                onClick = { onSelect(AppDestinations.SETTINGS) }
            )
        }
    }
}

/**
 * Circular action that sits beside the navigation pill, like Metrolist's separate
 * navigation item. Used for Settings so the update badge rests on its icon.
 */
@Composable
private fun FloatingNavigationSeparateItem(
    item: AppDestinations,
    showBadge: Boolean,
    onClick: () -> Unit
) {
    val contentColor = MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        modifier = Modifier.size(FloatingBarHeight),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = contentColor,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val iconContent: @Composable () -> Unit = {
                DestinationIcon(
                    item = item,
                    tint = contentColor,
                    contentDescription = stringResource(item.label)
                )
            }
            if (showBadge) {
                BadgedBox(
                    badge = {
                        Badge(containerColor = MaterialTheme.colorScheme.error)
                    }
                ) {
                    iconContent()
                }
            } else {
                iconContent()
            }
        }
    }
}

@Composable
private fun FloatingNavigationItem(
    item: AppDestinations,
    selected: Boolean,
    onClick: () -> Unit
) {
    val indicator by animateColorAsState(
        if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0f)
        },
        label = "floatingItemIndicator"
    )
    val contentColor by animateColorAsState(
        if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "floatingItemContent"
    )
    Row(
        modifier = Modifier
            .height(FloatingItemHeight)
            .clip(CircleShape)
            .background(indicator)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple()
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn() + expandHorizontally(spring(dampingRatio = 0.9f, stiffness = 700f)),
            exit = fadeOut() + shrinkHorizontally(spring(dampingRatio = 0.9f, stiffness = 700f))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DestinationIcon(item = item, tint = contentColor)
                Spacer(Modifier.width(8.dp))
            }
        }
        Text(
            text = stringResource(item.label),
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DestinationIcon(
    item: AppDestinations,
    tint: Color,
    contentDescription: String? = null
) {
    when (val icon = item.icon) {
        is ImageVector -> Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint
        )

        is Int -> Icon(
            painter = painterResource(id = icon),
            contentDescription = contentDescription,
            tint = tint
        )
    }
}

/**
 * Container color for the floating top bar. In the pure black theme the surface
 * container tokens collapse to black, so the bar matches the background instead
 * of staying grey; otherwise it keeps the elevated container tone.
 */
@Composable
private fun floatingBarContainerColor(): Color =
    if (MaterialTheme.colorScheme.surfaceContainer == Color.Black) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

/**
 * Floating top bar, adapted from Metrolist: a rounded title pill followed by separate
 * circular actions, floating above the content.
 */
@Composable
fun FloatingTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(FloatingElementSize),
            shape = CircleShape,
            color = floatingBarContainerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                title()
            }
        }
        actions()
    }
}

/** Circular action for the floating top bar, matching Metrolist's floating bar elements. */
@Composable
fun FloatingTopBarAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier
            .size(FloatingElementSize),
        shape = CircleShape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = floatingBarContainerColor(),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        content = content
    )
}
