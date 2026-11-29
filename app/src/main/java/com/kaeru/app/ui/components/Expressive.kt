package com.kaeru.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val ENTRANCE_STAGGER_MS = 70L

/**
 * Cantos de grupo segmentado, iguais ao segmentedGroupShape do Metrolist:
 * primeiro/último item usam o raio externo, os do meio o raio interno,
 * e o item pressionado expande para o raio externo.
 */
@Composable
fun segmentedGroupShape(
    isFirst: Boolean,
    isLast: Boolean,
    pressed: Boolean,
    outer: Dp = 20.dp,
    inner: Dp = 5.dp,
): Shape {
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val top by animateDpAsState(if (isFirst || pressed) outer else inner, spec, label = "segmentTop")
    val bottom by animateDpAsState(if (isLast || pressed) outer else inner, spec, label = "segmentBottom")
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/**
 * Entrada escalonada usada nas seções dos menus, igual ao expressiveEntrance
 * do Metrolist: sobe 24dp e escala de 0.96 para 1.
 */
@Composable
fun Modifier.expressiveEntrance(index: Int = 0): Modifier {
    val progress = remember { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        delay(index * ENTRANCE_STAGGER_MS)
        progress.animateTo(1f, spatial)
    }
    val rise = 24.dp
    return graphicsLayer {
        val value = progress.value
        alpha = value.coerceIn(0f, 1f)
        translationY = (1f - value) * rise.toPx()
        val entranceScale = 0.96f + 0.04f * value
        scaleX = entranceScale
        scaleY = entranceScale
    }
}
