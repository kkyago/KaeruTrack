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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** Cantos arredondados do menu e da opção selecionada, usados em todo o componente. */
private val MenuContainerShape = RoundedCornerShape(24.dp)
private val MenuItemShape = RoundedCornerShape(16.dp)

/**
 * Equivalente ao ExpressiveSelectionMenu do Metrolist: popup com cantos arredondados
 * e o grupo desenhando os cantos do Material 3 Expressive. O anchorOffset é a posição
 * do toque, então o menu nasce no mesmo ponto do dedo.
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
    optionIcon: (@Composable (T) -> Unit)? = null,
) {
    // Mesmo tom do container padrão dos itens (StandardMenuTokens.ContainerColor):
    // assim os itens não selecionados ficam chapados no menu e só a opção
    // selecionada ganha o pill arredondado.
    val containerColor = MaterialTheme.colorScheme.surfaceContainerLow

    Box(
        Modifier.matchParentSize().layout { measurable, constraints ->
            val placeable = measurable.measure(Constraints())
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(anchorOffset.x, anchorOffset.y)
            }
        },
    ) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            shape = MenuContainerShape,
            containerColor = containerColor,
        ) {
            val scrollState = rememberScrollState()
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShapes(
                    shape = MenuContainerShape,
                    inactiveShape = MenuContainerShape,
                ),
                containerColor = containerColor,
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(scrollState),
            ) {
                options.forEach { option ->
                    val onClick = {
                        onOptionSelected(option)
                        onDismissRequest()
                    }
                    val leadingIcon: (@Composable () -> Unit)? = optionIcon?.let { { it(option) } }
                    if (selectedOption == null) {
                        DropdownMenuItem(
                            onClick = onClick,
                            text = { Text(optionLabel(option)) },
                            shape = MenuItemShape,
                            leadingIcon = leadingIcon,
                        )
                    } else {
                        SelectableDropdownMenuItem(
                            selected = option == selectedOption,
                            onClick = onClick,
                            text = { Text(optionLabel(option)) },
                            shapes = MenuDefaults.itemShapes(
                                shape = MenuItemShape,
                                selectedShape = MenuContainerShape,
                            ),
                            leadingIcon = leadingIcon,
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
