package com.kaeru.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.kaeru.app.data.utils.GithubRelease
import com.kaeru.app.data.utils.UpdateManager
import com.kaeru.app.tracking.TrackingRepository
import com.kaeru.app.tracking.TrackingViewModel
import com.kaeru.app.tracking.NotificationIntent
import com.kaeru.app.tracking.database.AppDatabase
import com.kaeru.app.ui.screens.*
import com.kaeru.app.ui.screens.settings.*
import com.kaeru.app.ui.theme.KaeruTrackTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import coil.compose.AsyncImage
import com.kaeru.app.ui.components.BatteryOptimizationDialog
import com.kaeru.app.ui.components.FloatingTopBar
import com.kaeru.app.ui.components.FloatingTopBarAction

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val userPrefs = com.kaeru.app.data.UserPreferences(newBase)
        val savedLang = userPrefs.getLanguage()

        if (savedLang != "system") {
            val locale = java.util.Locale.forLanguageTag(savedLang)
            java.util.Locale.setDefault(locale)

            val config = android.content.res.Configuration(newBase.resources.configuration)
            config.setLocale(locale)

            val context = newBase.createConfigurationContext(config)
            super.attachBaseContext(context)
        } else {
            super.attachBaseContext(newBase)
        }
    }

    private var navIntentVersion by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        navIntentVersion++
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _: Boolean -> }

    private fun hasNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        installSplashScreen()

        val db = AppDatabase.getDatabase(applicationContext)
        val dao = db.trackingDao()
        val repository = TrackingRepository(applicationContext)
        val backupLogDao = db.backupLogDao()
        val viewModelFactory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(TrackingViewModel::class.java)) {
                    @Suppress("UNCHECKED_CAST")
                    return TrackingViewModel(
                        application = application,
                        repository = repository,
                        dao = dao,
                        backupLogDao = backupLogDao
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class")
            }
        }
        val trackingViewModel = ViewModelProvider(this, viewModelFactory)[TrackingViewModel::class.java]

        setContent {
            val themeMode by trackingViewModel.themeMode.collectAsState()
            val isAmoled by trackingViewModel.isAmoled.collectAsState()
            val themeColorInt by trackingViewModel.currentThemeColor.collectAsState()
            val paletteStyle by trackingViewModel.paletteStyle.collectAsState()
            val useDarkTheme = when (themeMode) {
                KaeruThemeMode.LIGHT -> false
                KaeruThemeMode.DARK -> true
                KaeruThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val updateRelease by trackingViewModel.updateRelease.collectAsState()
            val updateManager = remember { UpdateManager() }
            val checkUpdatesEnabled by trackingViewModel.checkUpdatesOnStart.collectAsState()
            val context = LocalContext.current
            val sharedPreferences = remember { context.getSharedPreferences("kaeru_prefs", Context.MODE_PRIVATE) }
            var showChangelog by rememberSaveable { mutableStateOf(false) }
            var showBatteryDialog by rememberSaveable { mutableStateOf(false) }
            var showNotificationPermissionDialog by rememberSaveable { mutableStateOf(false) }
            val historyList by trackingViewModel.historyList.collectAsState()
            LaunchedEffect(historyList.isNotEmpty()) {
                if (historyList.isNotEmpty() &&
                    !hasNotificationPermission() &&
                    !sharedPreferences.getBoolean("notification_permission_prompted", false)
                ) {
                    sharedPreferences.edit().putBoolean("notification_permission_prompted", true).apply()
                    showNotificationPermissionDialog = true
                }
            }

            // Re-runs when the preference changes, so turning automatic checks back on
            // refreshes the badge and release card without an app restart.
            LaunchedEffect(checkUpdatesEnabled) {
                if (checkUpdatesEnabled) {
                    TrackingViewModel.scheduleUpdateWorker(context)
                    updateManager.checkForUpdateResult()
                        .onSuccess { trackingViewModel.setUpdateRelease(it) }
                }
            }

            LaunchedEffect(Unit) {
                val lastSeenVersion = sharedPreferences.getString("last_seen_version", "") ?: ""
                val currentVersion = BuildConfig.VERSION_NAME
                if (lastSeenVersion != currentVersion) {
                    showChangelog = true
                }
                val hideBatteryDialog = sharedPreferences.getBoolean("hide_battery_dialog", false)
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                val isIgnoringOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName)
                if (!hideBatteryDialog && !isIgnoringOptimizations) {
                    showBatteryDialog = true
                }
                sharedPreferences.edit().putString("last_seen_version", currentVersion).apply()
            } // checagem de att/otimização de bateria ao abrir (essencial pra badge, changelogs e notificações)

            KaeruTrackTheme(
                darkTheme = useDarkTheme,
                pureBlack = isAmoled,
                seedColor = Color(themeColorInt),
                paletteStyle = paletteStyle
            ) {
                var showSplash by remember { mutableStateOf(true) }
                if (showSplash) {
                    SplashScreen(
                        onSplashFinished = {
                            showSplash = false
                        }
                    )
                } else {
                    if (showBatteryDialog) {
                        BatteryOptimizationDialog(
                            onDismiss = { showBatteryDialog = false },
                            onNeverShowAgain = {
                                sharedPreferences.edit().putBoolean("hide_battery_dialog", true).apply()
                                showBatteryDialog = false
                            }
                        )
                    }
                    if (showNotificationPermissionDialog) {
                        AlertDialog(
                            onDismissRequest = { showNotificationPermissionDialog = false },
                            title = { Text(stringResource(R.string.notification_permission_title)) },
                            text = { Text(stringResource(R.string.notification_permission_message)) },
                            confirmButton = {
                                TextButton(onClick = {
                                    showNotificationPermissionDialog = false
                                    askNotificationPermission()
                                }) {
                                    Text(stringResource(R.string.notification_permission_enable))
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showNotificationPermissionDialog = false }) {
                                    Text(stringResource(R.string.notification_permission_not_now))
                                }
                            }
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        KaeruNavGraph(
                            viewModel = trackingViewModel,
                            updateRelease = updateRelease,
                            intentVersion = navIntentVersion
                        )
                        if (showChangelog) {
                            ChangelogSheet(onDismiss = { showChangelog = false })
                        }
                    }
                }
            }
        }
    }
}

// rotas
object Routes {
    const val HOME = "home_screen"
    const val RESULT = "result_screen/{code}?carrier={carrier}&allowSavedCpf={allowSavedCpf}"
    const val SETTINGS = "settings_screen"
    const val APPEARANCE = "appearance_screen"
    const val THEME = "theme_screen"
    const val BACKUP = "backup_screen"
    const val NOTIFICATIONS = "notifications_screen"
    const val UPDATE = "update_screen"
    const val UPDATE_DETAILS = "update_details_screen"
    const val ABOUT = "about_screen"
}

@Composable
fun KaeruNavGraph(
    viewModel: TrackingViewModel,
    updateRelease: GithubRelease?,
    intentVersion: Int = 0
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    var settingsHighlightId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(intentVersion) {
        activity?.intent?.let { intent ->
            val trackingCode = intent.getStringExtra(NotificationIntent.EXTRA_TRACKING_CODE)
            if (!trackingCode.isNullOrBlank()) {
                // Only a notification created by this app may reuse the CPF saved for a package.
                val allowSavedCpf = NotificationIntent.isTrusted(context, intent)
                // Intents can come from any app: never reuse a CPF typed for another lookup.
                viewModel.clearSessionCpf()
                navController.navigate(
                    "result_screen/$trackingCode?carrier=Auto&allowSavedCpf=$allowSavedCpf"
                )
                intent.removeExtra(NotificationIntent.EXTRA_TRACKING_CODE)
                intent.removeExtra(NotificationIntent.EXTRA_TOKEN)
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = {
            slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(500))
        },
        exitTransition = {
            slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = tween(500))
        },
        popEnterTransition = {
            slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(500))
        },
        popExitTransition = {
            slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(500))
        }
    ) {
        composable(route = Routes.HOME) {
            KaeruTabsScreen(
                viewModel = viewModel,
                updateRelease = updateRelease,
                onNavigateToResult = { code, carrier ->
                    navController.navigate("result_screen/$code?carrier=$carrier")
                },
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(route = Routes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                updateRelease = updateRelease,
                onBack = { navController.popBackStack() },
                onAppearanceClick = {
                    settingsHighlightId = null
                    navController.navigate(Routes.APPEARANCE)
                },
                onBackupClick = {
                    settingsHighlightId = null
                    navController.navigate(Routes.BACKUP)
                },
                onUpdaterClick = {
                    settingsHighlightId = null
                    navController.navigate(Routes.UPDATE)
                },
                onNotificationsClick = {
                    settingsHighlightId = null
                    navController.navigate(Routes.NOTIFICATIONS)
                },
                onAboutClick = {
                    settingsHighlightId = null
                    navController.navigate(Routes.ABOUT)
                },
                onSearchResultSelected = { page, itemId ->
                    settingsHighlightId = itemId
                    val route = when (page) {
                        SettingsPage.APPEARANCE -> Routes.APPEARANCE
                        SettingsPage.BACKUP -> Routes.BACKUP
                        SettingsPage.UPDATE -> Routes.UPDATE
                        SettingsPage.ABOUT -> Routes.ABOUT
                        SettingsPage.HOME -> Routes.SETTINGS
                    }
                    navController.navigate(route)
                }
            )
        }

        composable(route = Routes.NOTIFICATIONS) {
            NotificationsScreen(
                onBack = {
                    settingsHighlightId = null
                    navController.popBackStack()
                }
            )
        }

        composable(route = Routes.APPEARANCE) {
            AppearanceScreen(
                viewModel = viewModel,
                onBack = {
                    settingsHighlightId = null
                    navController.popBackStack()
                },
                onEditColorsClick = {
                    settingsHighlightId = null
                    navController.navigate(Routes.THEME)
                },
                highlightItemId = settingsHighlightId
            )
        }

        composable(route = Routes.THEME) {
            ThemeScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.RESULT,
            arguments = listOf(navArgument("code") { type = NavType.StringType },
                navArgument("carrier") {
                    type = NavType.StringType
                    defaultValue = "Auto"
                },
                navArgument("allowSavedCpf") {
                    type = NavType.BoolType
                    defaultValue = true
                })
        ) { backStackEntry ->
            val code = backStackEntry.arguments?.getString("code") ?: ""
            val carrier = backStackEntry.arguments?.getString("carrier") ?: "Auto"
            val allowSavedCpf = backStackEntry.arguments?.getBoolean("allowSavedCpf") ?: true

            ResultScreen(
                trackingCode = code,
                carrier = carrier,
                allowSavedCpf = allowSavedCpf,
                viewModel = viewModel,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = Routes.BACKUP) {
            BackupAndRestore(
                viewModel = viewModel,
                onBack = {
                    settingsHighlightId = null
                    navController.popBackStack()
                },
                highlightItemId = settingsHighlightId
            )
        }

        composable(route = Routes.UPDATE) {
            UpdaterScreen(
                viewModel = viewModel,
                updateRelease = updateRelease,
                onOpenDetails = {
                    settingsHighlightId = null
                    navController.navigate(Routes.UPDATE_DETAILS)
                },
                onBack = {
                    settingsHighlightId = null
                    navController.popBackStack()
                },
                highlightItemId = settingsHighlightId
            )
        }

        composable(route = Routes.UPDATE_DETAILS) {
            UpdateDetailsScreen(
                viewModel = viewModel,
                onBack = {
                    settingsHighlightId = null
                    navController.popBackStack()
                }
            )
        }

        composable(route = Routes.ABOUT) {
            AboutScreen(
                onBack = {
                    settingsHighlightId = null
                    navController.popBackStack()
                },
                highlightItemId = settingsHighlightId
            )
        }
    }
}

enum class AppDestinations(
    val label: Int,
    val icon: Any,
) {
    HISTORY(R.string.home_history, Icons.Filled.Bookmark),
    CHARTS(R.string.home_stats, R.drawable.ic_charts),
    SETTINGS(R.string.settings, Icons.Filled.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBar(
    currentTab: AppDestinations,
    userAvatar: String?,
    viewModel: TrackingViewModel,
    visiblePackageCodes: List<String>,
    onAvatarClick: () -> Unit,
    floating: Boolean = false,
    modifier: Modifier = Modifier
) {
    val selectedPackages by viewModel.selectedPackages.collectAsState()
    val isSelectionMode = selectedPackages.isNotEmpty()

    Crossfade(
        targetState = isSelectionMode,
        modifier = modifier,
        animationSpec = tween(durationMillis = 300),
        label = "topBarFade"
    ) { selectionModeAtivo ->

        if (selectionModeAtivo) {
            var showOverflowMenu by remember { mutableStateOf(false) }
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.is_selected, selectedPackages.size),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.clearSelection() }) {
                        Icon(Icons.Default.Close, contentDescription = null)
                    }
                },
                actions = {
                    Checkbox(
                        checked = selectedPackages.size == visiblePackageCodes.size && visiblePackageCodes.isNotEmpty(),
                        onCheckedChange = { viewModel.selectAllPackages(visiblePackageCodes) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                            uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )

                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null)
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.update_packages)) },
                            leadingIcon = {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                            },
                            onClick = {
                                viewModel.refreshSelectedPackages()
                                showOverflowMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_packages)) },
                            leadingIcon = {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                viewModel.deleteSelectedPackages()
                                showOverflowMenu = false
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        } else {

            val title = when (currentTab) {
                AppDestinations.HISTORY -> stringResource(R.string.packages)
                AppDestinations.CHARTS -> stringResource(R.string.home_stats)
                AppDestinations.SETTINGS -> stringResource(R.string.settings)
            }

            if (floating) {
                FloatingTopBar(
                    title = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Normal
                        )
                    },
                    actions = {
                        FloatingTopBarAction(onClick = onAvatarClick) {
                            TopBarProfileAction(
                                userAvatar = userAvatar,
                                avatarSize = 32.dp
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Normal
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    actions = {
                        IconButton(onClick = onAvatarClick) {
                            TopBarProfileAction(
                                userAvatar = userAvatar,
                                avatarSize = 26.dp
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TopBarProfileAction(
    userAvatar: String?,
    avatarSize: androidx.compose.ui.unit.Dp
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(avatarSize)
    ) {
        if (!userAvatar.isNullOrEmpty()) {
            AsyncImage(
                model = userAvatar,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(if (avatarSize > 26.dp) 7.dp else 6.dp)
            )
        }
    }
}
