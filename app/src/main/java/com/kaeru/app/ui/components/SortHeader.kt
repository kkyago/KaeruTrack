package com.kaeru.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Controle de ordenação equivalente ao PlaylistOrderControls do Metrolist:
 * SplitButton tonal (critério + direção) do Material 3 e menu agrupado
 * com os shapes de item do próprio Material 3.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
inline fun <reified T : Enum<T>> SortHeader(
    sortType: T,
    sortDescending: Boolean,
    crossinline onSortTypeChange: (T) -> Unit,
    crossinline onSortDescendingChange: (Boolean) -> Unit,
    crossinline sortTypeText: (T) -> Int,
    modifier: Modifier = Modifier,
    showDescending: Boolean? = true,
) {
    val options = enumValues<T>()
    var menuExpanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(IntOffset.Zero) }

    Box(modifier = modifier.trackPressPosition { menuOffset = it.round() }) {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.TonalLeadingButton(
                    onClick = { menuExpanded = true },
                ) {
                    Text(
                        text = stringResource(sortTypeText(sortType)),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            trailingButton = {
                if (showDescending != false) {
                    SplitButtonDefaults.TrailingButton(
                        onClick = { onSortDescendingChange(!sortDescending) },
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        elevation = ButtonDefaults.filledTonalButtonElevation(),
                        shapes = SplitButtonDefaults.trailingButtonShapesFor(
                            SplitButtonDefaults.MediumContainerHeight
                        ),
                        modifier = Modifier.clip(
                            RoundedCornerShape(
                                topStart = 4.dp,
                                bottomStart = 4.dp,
                                topEnd = 24.dp,
                                bottomEnd = 24.dp,
                            )
                        ),
                    ) {
                        val rotation by animateFloatAsState(
                            targetValue = if (sortDescending) 180f else 0f,
                            label = "SortDirectionRotation",
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier
                                .size(SplitButtonDefaults.TrailingIconSize)
                                .graphicsLayer { rotationZ = rotation },
                        )
                    }
                }
            },
        )

        ExpressiveSelectionMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            anchorOffset = menuOffset,
            options = options.toList(),
            selectedOption = sortType,
            onOptionSelected = { onSortTypeChange(it) },
            optionLabel = { stringResource(sortTypeText(it)) },
        )
    }
}

/**
 * Linha de controles (ordenação + busca), como o InlineSearchRow do Metrolist:
 * o controle de ordenação ocupa o espaço restante e a lupa fica à direita.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SortControlsRow(
    modifier: Modifier = Modifier,
    onSearchClick: () -> Unit,
    sortControls: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SplitButtonDefaults.MediumContainerHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f)) {
            sortControls()
        }
        FilledTonalIconButton(
            onClick = onSearchClick,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
            )
        }
    }
}
