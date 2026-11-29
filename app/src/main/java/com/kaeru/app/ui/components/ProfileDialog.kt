/**
 * Adaptado do AccountMenu/AccountPopupDialog do Metrolist (GPL-3.0).
 * https://github.com/MetrolistGroup/Metrolist
 */
package com.kaeru.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kaeru.app.BuildConfig
import com.kaeru.app.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val AccountPopupMaxWidth = 480.dp

/**
 * Menu de conta no mesmo formato do AccountPopupDialog do Metrolist:
 * dialog centralizado, container de 28dp, hero com avatar em forma
 * expressiva e grupos de ações com cantos animados.
 */
@Composable
fun ProfileDialog(
    userName: String,
    userBio: String,
    userAvatar: String?,
    isUserLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onMakeBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onViewHistory: () -> Unit,
    onPhotoClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    showUpdateBadge: Boolean = false,
) {
    val dismissal = remember { AccountMenuDismissal() }
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.95f) }

    LaunchedEffect(dismissal.visible) {
        coroutineScope {
            launch { alpha.animateTo(if (dismissal.visible) 1f else 0f, effects) }
            launch { scale.animateTo(if (dismissal.visible) 1f else 0.95f, spatial) }
        }
        if (!dismissal.visible) dismissal.finish(onDismiss)
    }

    Dialog(
        onDismissRequest = { dismissal.dismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { dismissal.dismiss() } },
            contentAlignment = Alignment.Center,
        ) {
            AccountMenuContainer(
                modifier = Modifier
                    .padding(16.dp)
                    .widthIn(max = AccountPopupMaxWidth)
                    .fillMaxWidth()
                    .graphicsLayer {
                        this.alpha = alpha.value.coerceIn(0f, 1f)
                        scaleX = scale.value
                        scaleY = scale.value
                    },
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                AccountMenuContent(
                    userName = userName,
                    userBio = userBio,
                    userAvatar = userAvatar,
                    isUserLoggedIn = isUserLoggedIn,
                    onDismiss = { action -> dismissal.dismiss(action) },
                    onLoginClick = onLoginClick,
                    onLogoutClick = onLogoutClick,
                    onMakeBackup = onMakeBackup,
                    onRestoreBackup = onRestoreBackup,
                    onViewHistory = onViewHistory,
                    onPhotoClick = onPhotoClick,
                    onEditProfileClick = onEditProfileClick,
                    onSettingsClick = onSettingsClick,
                    showUpdateBadge = showUpdateBadge,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

internal class AccountMenuDismissal {
    var visible by mutableStateOf(true)
        private set
    private var action: (() -> Unit)? = null

    fun dismiss(afterDismiss: () -> Unit = {}) {
        if (visible) {
            action = afterDismiss
            visible = false
        }
    }

    fun finish(onDismiss: () -> Unit) {
        val pending = action
        action = null
        onDismiss()
        pending?.invoke()
    }
}

@Composable
private fun AccountMenuContainer(
    modifier: Modifier,
    shape: Shape,
    color: Color,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .shadow(6.dp, shape)
            .background(color, shape)
            .semantics { isTraversalGroup = true }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColorFor(color), content = content)
    }
}

@Composable
private fun AccountMenuContent(
    userName: String,
    userBio: String,
    userAvatar: String?,
    isUserLoggedIn: Boolean,
    onDismiss: (() -> Unit) -> Unit,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onMakeBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onViewHistory: () -> Unit,
    onPhotoClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    showUpdateBadge: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var showLogoutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AccountMenuGroup(Modifier.expressiveEntrance(0)) {
            AccountMenuHero(
                userName = userName,
                userBio = userBio,
                userAvatar = userAvatar,
                isUserLoggedIn = isUserLoggedIn,
                onClick = {
                    onDismiss(if (isUserLoggedIn) onEditProfileClick else onLoginClick)
                },
                onAvatarClick = { onDismiss(onPhotoClick) },
                onLogout = { showLogoutDialog = true },
            )
        }

        AccountMenuGroup(Modifier.expressiveEntrance(1)) {
            AccountMenuRow(
                title = stringResource(R.string.cloud_backup),
                icon = painterResource(R.drawable.ic_backup),
                first = true,
                last = false,
                onClick = { onDismiss(onMakeBackup) },
            )
            AccountMenuRow(
                title = stringResource(R.string.cloud_restore),
                icon = painterResource(R.drawable.ic_restore),
                first = false,
                last = false,
                onClick = { onDismiss(onRestoreBackup) },
            )
            AccountMenuRow(
                title = stringResource(R.string.backup_history),
                icon = painterResource(R.drawable.ic_charts),
                first = false,
                last = true,
                onClick = { onDismiss(onViewHistory) },
            )
        }

        AccountMenuGroup(Modifier.expressiveEntrance(2)) {
            AccountMenuRow(
                title = stringResource(R.string.settings),
                icon = rememberVectorPainter(Icons.Outlined.Settings),
                first = true,
                last = true,
                badge = showUpdateBadge,
                onClick = { onDismiss(onSettingsClick) },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .expressiveEntrance(3)
                .padding(top = 4.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "KaeruTrack ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Licenciado sob GPL-3.0",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sair") },
            text = { Text("Deseja sair da conta Google?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onDismiss(onLogoutClick)
                    },
                ) {
                    Text("Sair", color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun AccountMenuGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountMenuHero(
    userName: String,
    userBio: String,
    userAvatar: String?,
    isUserLoggedIn: Boolean,
    onClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onLogout: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val heroShape = segmentedGroupShape(isFirst = true, isLast = true, pressed = false)
    val avatarShape = MaterialShapes.Cookie9Sided.toShape()
    val reveal = remember { Animatable(0f) }
    val revealSpec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { reveal.animateTo(1f, revealSpec) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "accountHeroPress",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(colorScheme.surfaceContainer)
            .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick)
            .padding(
                start = 16.dp,
                top = 16.dp,
                bottom = 16.dp,
                end = if (isUserLoggedIn) 4.dp else 16.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(avatarShape)
                .clickable(onClick = onAvatarClick)
                .graphicsLayer {
                    val value = reveal.value
                    val animatedScale = (0.6f + 0.4f * value) * pressScale
                    scaleX = animatedScale
                    scaleY = animatedScale
                    rotationZ = (1f - value) * -45f
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().clip(avatarShape).background(colorScheme.primary))
            if (!userAvatar.isNullOrEmpty()) {
                AsyncImage(
                    model = userAvatar,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(avatarShape),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.AccountCircle,
                    contentDescription = null,
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = userName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (userBio.isNotBlank()) {
                Text(
                    text = userBio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (isUserLoggedIn) {
            IconButton(
                onClick = onLogout,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.iconButtonColors(contentColor = colorScheme.error),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = "Sair",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountMenuRow(
    title: String,
    icon: Painter,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    badge: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = segmentedGroupShape(first, last, pressed)
    val containerColor by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        label = "accountMenuRow",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(containerColor)
            .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (badge) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error),
            )
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
