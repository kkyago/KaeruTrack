@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kaeru.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FlightLand
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.round
import com.kaeru.app.R

/**
 * Bottom sheet used to add a new package: the tracking code, the carrier and the
 * action button live in a single rounded field.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPackageSheet(
    onDismiss: () -> Unit,
    onTrack: (code: String, carrier: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var trackingCode by remember { mutableStateOf("") }
    val finalCode = trackingCode.uppercase().trim()

    val carriers = listOf(
        "Auto",
        stringResource(R.string.carrier_correios),
        stringResource(R.string.carrier_loggi),
        stringResource(R.string.carrier_shopee_xpress),
        stringResource(R.string.carrier_cainiao),
        stringResource(R.string.carrier_anjun),
        stringResource(R.string.carrier_melhor_envio),
        stringResource(R.string.carrier_total_express),
        stringResource(R.string.carrier_jt),
        stringResource(R.string.carrier_magalog)
    )
    var selectedCarrier by remember { mutableStateOf(carriers[0]) }
    val carrierIcons = mapOf(
        stringResource(R.string.carrier_correios) to R.drawable.ic_correios,
        stringResource(R.string.carrier_loggi) to R.drawable.ic_loggi,
        stringResource(R.string.carrier_shopee_xpress) to R.drawable.ic_shopee,
        stringResource(R.string.carrier_jt) to R.drawable.ic_jtex,
        stringResource(R.string.carrier_total_express) to R.drawable.ic_tex,
        stringResource(R.string.carrier_melhor_envio) to R.drawable.ic_melhor_envio,
    )
    val carrierFallbackIcons = mapOf(
        "Auto" to Icons.Outlined.AutoAwesome,
        stringResource(R.string.carrier_cainiao) to Icons.Outlined.FlightLand,
        stringResource(R.string.carrier_anjun) to Icons.Outlined.FlightTakeoff,
        stringResource(R.string.carrier_magalog) to Icons.Outlined.Inventory2,
    )
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var carrierMenuOffset by remember { mutableStateOf(IntOffset.Zero) }

    fun submit() {
        if (finalCode.isNotEmpty()) {
            onTrack(finalCode, selectedCarrier)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp)
        ) {
            Text(
                text = stringResource(R.string.add_package),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 20.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (trackingCode.isEmpty()) {
                            Text(
                                text = stringResource(R.string.code_example),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        BasicTextField(
                            value = trackingCode,
                            onValueChange = { trackingCode = it.trim() },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submit() })
                        )
                    }

                    Box(
                        modifier = Modifier.trackPressPosition { position ->
                            carrierMenuOffset = position.round()
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { isDropdownExpanded = true }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = selectedCarrier,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ExpressiveSelectionMenu(
                            expanded = isDropdownExpanded,
                            onDismissRequest = { isDropdownExpanded = false },
                            options = carriers,
                            selectedOption = selectedCarrier,
                            onOptionSelected = { selectedCarrier = it },
                            optionLabel = { it },
                            anchorOffset = carrierMenuOffset,
                            optionIcon = { carrier ->
                                val drawable = carrierIcons[carrier]
                                if (drawable != null) {
                                    Icon(
                                        painter = painterResource(drawable),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = carrierFallbackIcons[carrier]
                                            ?: Icons.Outlined.LocalShipping,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            },
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    FilledIconButton(
                        onClick = { submit() },
                        enabled = finalCode.isNotEmpty(),
                        modifier = Modifier.size(40.dp),
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.38f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.track),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
