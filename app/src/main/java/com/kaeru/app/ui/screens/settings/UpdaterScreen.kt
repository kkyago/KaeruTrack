package com.kaeru.app.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kaeru.app.BuildConfig
import com.kaeru.app.R
import com.kaeru.app.data.utils.GithubRelease
import com.kaeru.app.data.utils.UpdateManager
import com.kaeru.app.tracking.TrackingViewModel
import com.kaeru.app.ui.components.IconSwitch
import com.kaeru.app.ui.components.Material3SettingsGroup
import com.kaeru.app.ui.components.Material3SettingsItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdaterScreen(
    viewModel: TrackingViewModel,
    updateRelease: GithubRelease?,
    onOpenDetails: () -> Unit,
    onBack: () -> Unit,
    highlightItemId: String? = null
) {
    val checkOnStartEnabled by viewModel.checkUpdatesOnStart.collectAsState()
    val notificationsEnabled by viewModel.updateNotifications.collectAsState()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val updateManager = remember { UpdateManager() }
    val shareApkTitle = stringResource(R.string.share_app_apk)
    val shareApkError = stringResource(R.string.share_apk_error)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // Keep the user's choice even if the runtime permission was refused; in that case
        // point them to the system screen where notifications can be allowed later.
        viewModel.toggleUpdateNotifications(true)
        if (!granted) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        if (!enabled) {
            viewModel.toggleUpdateNotifications(false)
            return
        }
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.toggleUpdateNotifications(true)
        }
    }

    val statusIcon = when {
        updateRelease != null -> Icons.Filled.NewReleases
        else -> Icons.Filled.Verified
    }
    val statusTint = when {
        updateRelease != null -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.updates_title),
                        fontWeight = MaterialTheme.typography.titleLargeEmphasized.fontWeight,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                scrollBehavior = scrollBehavior,
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Status row without a group title, as in Metrolist: tapping it opens the details.
            Material3SettingsGroup(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                highlightItemId = highlightItemId,
                items = listOf(
                    Material3SettingsItem(
                        id = "check_for_updates",
                        icon = rememberVectorPainter(statusIcon),
                        iconTint = statusTint,
                        iconContainer = false,
                        title = { Text(stringResource(R.string.updates_title)) },
                        description = {
                            val summary = stringResource(R.string.settings_release_overview)
                            val status = if (updateRelease != null) {
                                stringResource(R.string.update_pending)
                            } else {
                                stringResource(
                                    R.string.updates_status_current,
                                    BuildConfig.VERSION_NAME
                                )
                            }
                            val errorColor = MaterialTheme.colorScheme.error
                            val descriptionText = buildAnnotatedString {
                                append(summary)
                                append(" · ")
                                if (updateRelease != null) {
                                    withStyle(SpanStyle(color = errorColor)) { append(status) }
                                    withStyle(
                                        SpanStyle(color = errorColor, fontSize = 9.sp)
                                    ) { append("  ●") }
                                } else {
                                    append(status)
                                }
                            }
                            Text(text = descriptionText)
                        },
                        onClick = onOpenDetails
                    )
                )
            )
            Spacer(Modifier.height(16.dp))
            Material3SettingsGroup(
                title = stringResource(R.string.general),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                highlightItemId = highlightItemId,
                items = listOf(
                    Material3SettingsItem(
                        id = "auto_verify",
                        title = { Text(stringResource(R.string.auto_verify)) },
                        trailingContent = {
                            IconSwitch(
                                checked = checkOnStartEnabled,
                                onCheckedChange = { isEnabled ->
                                    viewModel.toggleCheckUpdatesOnStart(isEnabled)
                                }
                            )
                        },
                        onClick = { viewModel.toggleCheckUpdatesOnStart(!checkOnStartEnabled) }
                    ),
                    Material3SettingsItem(
                        id = "update_notifications",
                        title = { Text(stringResource(R.string.update_notifications)) },
                        description = { Text(stringResource(R.string.update_notifications_description)) },
                        // Notifications only make sense while the app is allowed to check on its own.
                        enabled = checkOnStartEnabled,
                        trailingContent = {
                            IconSwitch(
                                // Keep showing the stored preference while disabled.
                                checked = notificationsEnabled,
                                onCheckedChange = { toggleNotifications(it) },
                                enabled = checkOnStartEnabled
                            )
                        },
                        onClick = if (checkOnStartEnabled) {
                            { toggleNotifications(!notificationsEnabled) }
                        } else {
                            null
                        }
                    )
                )
            )
            Spacer(Modifier.height(16.dp))
            Material3SettingsGroup(
                title = stringResource(R.string.settings_share_app),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                highlightItemId = highlightItemId,
                items = listOf(
                    Material3SettingsItem(
                        id = "share_apk",
                        icon = rememberVectorPainter(Icons.Outlined.Share),
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconContainer = false,
                        title = { Text(stringResource(R.string.share_app_apk)) },
                        description = { Text(stringResource(R.string.share_app_apk_description)) },
                        onClick = {
                            coroutineScope.launch {
                                runCatching { updateManager.shareInstalledApk(context, shareApkTitle) }
                                    .onFailure {
                                        Toast.makeText(
                                            context,
                                            shareApkError,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            }
                        }
                    )
                )
            )
        }
    }
}
