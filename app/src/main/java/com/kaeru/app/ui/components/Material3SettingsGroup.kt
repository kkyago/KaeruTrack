package com.kaeru.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KaeruLoading() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .padding(top = 0.dp)
                .size(50.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            LoadingIndicator(
                modifier = Modifier.width(50.dp),
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
fun Material3SettingsGroup(
    title: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    highlightItemId: String? = null,
    items: List<Material3SettingsItem>
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp, top = 8.dp, start = 16.dp)
            )
        }
        var menuOffset by remember { mutableStateOf(IntOffset.Zero) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEachIndexed { index, item ->
                val shape = when {
                    items.size == 1 -> RoundedCornerShape(24.dp)
                    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    index == items.size - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                    else -> RoundedCornerShape(6.dp)
                }

                val highlighted = item.id != null && item.id == highlightItemId
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(),
                    shape = shape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (highlighted) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            settingsRowContainerColor(pressed = pressed, container = containerColor)
                        },
                        contentColor = if (highlighted) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .trackPressPosition { position -> menuOffset = position.round() }
                    ) {
                        Material3SettingsItemRow(
                            item = item,
                            highlighted = highlighted,
                            interactionSource = interactionSource
                        )
                        item.menu?.invoke(this, menuOffset)
                    }
                }
            }
        }
    }
}

/**
 * Container color for a settings row, mirroring Metrolist: opaque surfaceContainerHigh, switching
 * to surfaceContainerHighest while pressed. Pure black collapses the container tokens, so tonal
 * elevation is used to keep the row distinguishable from the background.
 */
@Composable
private fun settingsRowContainerColor(pressed: Boolean, container: Color): Color {
    val scheme = MaterialTheme.colorScheme
    if (container == scheme.background) {
        return scheme.surfaceColorAtElevation(if (pressed) 12.dp else 6.dp)
    }
    return if (pressed) {
        if (container == scheme.surfaceContainer) {
            scheme.surfaceContainerHigh
        } else {
            scheme.surfaceContainerHighest
        }
    } else {
        container
    }
}

@Composable
private fun Material3SettingsItemRow(
    item: Material3SettingsItem,
    highlighted: Boolean,
    interactionSource: MutableInteractionSource
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            delay(50)
            bringIntoViewRequester.bringIntoView()
        }
    }
    val titleColor = when {
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        !item.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val descriptionColor = when {
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        !item.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val valueColor = when {
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        !item.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        modifier = Modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = item.enabled && item.onClick != null,
                onClick = { item.onClick?.invoke() }
            )
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item.icon?.let { icon ->
            val iconContent: @Composable () -> Unit = {
                if (item.showBadge) {
                    BadgedBox(
                        badge = {
                            Badge(containerColor = MaterialTheme.colorScheme.error)
                        }
                    ) {
                        IconContent(icon, highlighted, item.enabled, item.iconTint)
                    }
                } else {
                    IconContent(icon, highlighted, item.enabled, item.iconTint)
                }
            }
            if (item.iconContainer) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                highlighted -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                                !item.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    iconContent()
                }
                Spacer(modifier = Modifier.width(16.dp))
            } else {
                // Metrolist renders the icon straight on the row, with no tinted container.
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    iconContent()
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
        }
        Column(
            modifier = Modifier.weight(1f)
        ) {
            ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(color = titleColor)) {
                item.title()
            }
            item.description?.let { desc ->
                Spacer(modifier = Modifier.height(2.dp))
                ProvideTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        color = descriptionColor
                    )
                ) {
                    desc()
                }
            }
        }
        item.valueLabel?.let { value ->
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = valueColor,
                textAlign = TextAlign.End,
                maxLines = 2,
                modifier = Modifier.widthIn(max = 104.dp)
            )
        }
        if (item.menu != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (item.menuExpanded) {
                    Icons.Outlined.KeyboardArrowUp
                } else {
                    Icons.Outlined.KeyboardArrowDown
                },
                contentDescription = null,
                tint = descriptionColor,
            )
        }
        item.trailingContent?.let { trailing ->
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun IconContent(
    icon: Painter,
    isHighlighted: Boolean,
    enabled: Boolean = true,
    iconTint: Color? = null
) {
    Icon(
        painter = icon,
        contentDescription = null,
        tint = when {
            isHighlighted -> MaterialTheme.colorScheme.onPrimaryContainer
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            iconTint != null -> iconTint
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
        },
        modifier = Modifier.size(24.dp)
    )
}

data class Material3SettingsItem(
    val id: String? = null,
    val icon: Painter? = null,
    val title: @Composable () -> Unit,
    val description: (@Composable () -> Unit)? = null,
    val valueLabel: String? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val menu: (@Composable BoxScope.(IntOffset) -> Unit)? = null,
    val menuExpanded: Boolean = false,
    val showBadge: Boolean = false,
    val isHighlighted: Boolean = false,
    val enabled: Boolean = true,
    val iconTint: Color? = null,
    val iconContainer: Boolean = true,
    val onClick: (() -> Unit)? = null
)
@Composable
fun IconSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Default.Check else Icons.Default.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize - 4.dp)
            )
        }
    )
}