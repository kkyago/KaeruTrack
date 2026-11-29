package com.kaeru.app.ui.components

/*
 * Adaptado do ExpressiveSelectionMenu e do GroupedMenuItemShapes do Metrolist (GPL-3.0)
 * https://github.com/MetrolistGroup/Metrolist
 */

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Equivalente ao ExpressiveSelectionMenu do Metrolist: popup sem container próprio,
 * com o grupo desenhando os cantos do Material 3 Expressive e o item selecionado
 * usando o shape de seleção. O anchorOffset é a posição do toque, então o menu
 * nasce no mesmo ponto do dedo.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> BoxScope.ExpressiveSelectionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<T>,
    selectedOption: T?,
    onOptionSelected: (T) -> Unit,
    optionLabel: @Composable (T) -> String,
    anchorOffset: IntOffset = IntOffset.Zero,
) {
    Box(
        Modifier.matchParentSize().layout { measurable, constraints ->
            val placeable = measurable.measure(Constraints())
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(anchorOffset.x, anchorOffset.y)
            }
        },
    ) {
        DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismissRequest) {
            val scrollState = rememberScrollState()
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShape(0, 1),
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(scrollState),
            ) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        selected = option == selectedOption,
                        onClick = {
                            onOptionSelected(option)
                            onDismissRequest()
                        },
                        text = { Text(optionLabel(option)) },
                        shapes = groupedMenuItemShapes(index, options.size),
                        selectedLeadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * Equivalente ao groupedMenuItemShapes do Metrolist: pega o shape do item no
 * MenuDefaults e alinha os cantos externos com o shape do grupo.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun groupedMenuItemShapes(
    index: Int,
    count: Int,
    groupIndex: Int = 0,
    groupCount: Int = 1,
): MenuItemShapes {
    val shapes = MenuDefaults.itemShape(index, count)
    val group = MenuDefaults.groupShape(groupIndex, groupCount).shape
    return shapes.copy(shape = matchMenuGroupCorners(shapes.shape, group, index, count))
}

private fun matchMenuGroupCorners(
    item: Shape,
    group: Shape,
    index: Int,
    count: Int,
): Shape {
    if (item !is CornerBasedShape || group !is CornerBasedShape) return item
    return item.copy(
        topStart = if (index == 0) group.topStart else item.topStart,
        topEnd = if (index == 0) group.topEnd else item.topEnd,
        bottomStart = if (index == count - 1) group.bottomStart else item.bottomStart,
        bottomEnd = if (index == count - 1) group.bottomEnd else item.bottomEnd,
    )
}

/**
 * Guarda a posição do toque para ancorar o menu no mesmo ponto do dedo,
 * como o trackPressPosition do Metrolist.
 */
fun Modifier.trackPressPosition(onPress: (Offset) -> Unit): Modifier = composed {
    val currentOnPress by rememberUpdatedState(onPress)
    pointerInput(Unit) {
        awaitEachGesture {
            currentOnPress(awaitFirstDown(requireUnconsumed = false).position)
        }
    }
}
