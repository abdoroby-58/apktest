package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.service.AssistantRunStatus
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.MindTapAmbientBackground
import com.example.ui.components.openSafeExternalUrl
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LocalAdminScreen
import com.example.ui.screens.LocalNoticesScreen
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.LocalMainViewModel

enum class MindTapDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    Home(
        "home", R.string.nav_home, Icons.Rounded.TouchApp, Icons.Outlined.TouchApp, "nav_home"
    ),
    History(
        "history", R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"
    ),
    Notices(
        "notices", R.string.nav_notices, Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_notices"
    ),
    Account(
        "account", R.string.nav_account, Icons.Rounded.Person, Icons.Outlined.Person, "nav_account"
    )
}

private const val ROUTE_LOCAL_ADMIN = "local_admin"

@Composable
fun MindTapApp(
    viewModel: LocalMainViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: MindTapDestination.Home.route

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accessibilityEnabled by viewModel.accessibilityEnabled.collectAsStateWithLifecycle()
    val sessions by viewModel.recentSessions.collectAsStateWithLifecycle()
    val todayTaps by viewModel.todayTaps.collectAsStateWithLifecycle()
    val totalTaps by viewModel.totalTapsAllTime.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val walletLedger by viewModel.walletLedger.collectAsStateWithLifecycle()
    val subscriptionRequests by viewModel.subscriptionRequests.collectAsStateWithLifecycle()
    val notices by viewModel.notices.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNoticesCount.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val showDisclosure by viewModel.showDisclosureDialog.collectAsStateWithLifecycle()
    val isAdminPinConfigured by viewModel.isAdminPinConfigured.collectAsStateWithLifecycle()
    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
    val adminFeedback by viewModel.adminFeedback.collectAsStateWithLifecycle()

    LaunchedEffect(banner.pendingWhatsappUrl) {
        val waUrl = banner.pendingWhatsappUrl ?: return@LaunchedEffect
        openSafeExternalUrl(context, waUrl)
        viewModel.consumePendingWhatsappUrl()
    }

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotificationPermission = granted }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAccessibilityStatus()
                hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showDisclosure) {
        AccessibilityDisclosureDialog(
            onAccept = viewModel::acceptDisclosure,
            onDismiss = viewModel::dismissDisclosure
        )
    }

    val isRunning = liveState.status == AssistantRunStatus.RUNNING
    val onNavigate: (MindTapDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(MindTapDestination.Home.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    MindTapAmbientBackground(isRunning = isRunning) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            val navHostContent: @Composable (Modifier) -> Unit = { navModifier ->
                NavHost(
                    navController = navController,
                    startDestination = MindTapDestination.Home.route,
                    enterTransition = { fadeIn() },
                    exitTransition = { fadeOut() },
                    modifier = navModifier
                ) {
                    composable(MindTapDestination.Home.route) {
                        HomeScreen(
                            liveState = liveState,
                            settings = settings,
                            accessibilityEnabled = accessibilityEnabled,
                            todayTaps = todayTaps,
                            userProfile = userProfile,
                            banner = banner,
                            onManualTap = viewModel::performManualTap,
                            onNavigateToAccount = { onNavigate(MindTapDestination.Account) },
                            onSelectPreset = viewModel::selectPreset,
                            onCustomIntervalChange = viewModel::updateCustomInterval,
                            onToggleOverlay = viewModel::toggleFloatingOverlay,
                            onStartOrPause = viewModel::startOrPauseTapping,
                            onEmergencyStop = viewModel::emergencyStop,
                            onResetCounter = viewModel::resetCounter,
                            onOpenDisclosure = viewModel::requestOpenDisclosure
                        )
                    }
                    composable(MindTapDestination.History.route) {
                        HistoryScreen(
                            sessions = sessions,
                            todayTaps = todayTaps,
                            totalTapsAllTime = totalTaps,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                    composable(MindTapDestination.Notices.route) {
                        LocalNoticesScreen(
                            notices = notices,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onMarkRead = viewModel::markNoticeRead
                        )
                    }
                    composable(MindTapDestination.Account.route) {
                        AccountScreen(
                            currentInstallId = viewModel.currentInstallId,
                            userProfile = userProfile,
                            appConfig = appConfig,
                            walletLedger = walletLedger,
                            subscriptionRequests = subscriptionRequests,
                            banner = banner,
                            onUpdateProfile = viewModel::updateLocalProfile,
                            onSubmitSubscriptionRequest = viewModel::submitSubscriptionRequest,
                            onOpenLocalAdmin = { navController.navigate(ROUTE_LOCAL_ADMIN) },
                            onOpenDisclosure = viewModel::requestOpenDisclosure,
                            onDismissMessages = viewModel::clearBannerMessages
                        )
                    }
                    composable(ROUTE_LOCAL_ADMIN) {
                        LocalAdminScreen(
                            isPinConfigured = isAdminPinConfigured,
                            isUnlocked = isAdminUnlocked,
                            userProfile = userProfile,
                            appConfig = appConfig,
                            subscriptionRequests = subscriptionRequests,
                            notices = notices,
                            auditLogs = auditLogs,
                            feedback = adminFeedback,
                            onSetupPin = viewModel::setupAdminPin,
                            onUnlock = viewModel::unlockAdmin,
                            onLock = viewModel::lockAdmin,
                            onBack = { navController.popBackStack() },
                            onAdjustBalance = viewModel::adminAdjustBalance,
                            onReviewRequest = viewModel::adminReviewRequest,
                            onManageSubscription = viewModel::adminManageSubscription,
                            onSaveConfig = viewModel::adminSaveConfig,
                            onCreateNotice = viewModel::adminCreateNotice,
                            onDeleteNotice = viewModel::adminDeleteNotice,
                            onClearFeedback = viewModel::clearAdminFeedback
                        )
                    }
                }
            }

            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    if (currentRoute != ROUTE_LOCAL_ADMIN) {
                        NavigationRail(
                            containerColor = ObsidianSurface.copy(alpha = 0.9f),
                            contentColor = TextPrimary
                        ) {
                            MindTapDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { onNavigate(dest) },
                                    icon = {
                                        NavItemIcon(
                                            dest = dest,
                                            selected = selected,
                                            unreadCount = if (dest == MindTapDestination.Notices) unreadCount else 0
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CrimsonBright,
                                        selectedTextColor = CrimsonBright,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                        indicatorColor = CrimsonGlow
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                    navHostContent(Modifier.weight(1f))
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (currentRoute != ROUTE_LOCAL_ADMIN) {
                            NavigationBar(
                                containerColor = ObsidianSurface.copy(alpha = 0.94f),
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 0.dp
                            ) {
                                MindTapDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { onNavigate(dest) },
                                        icon = {
                                            NavItemIcon(
                                                dest = dest,
                                                selected = selected,
                                                unreadCount = if (dest == MindTapDestination.Notices) unreadCount else 0
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = CrimsonBright,
                                            selectedTextColor = CrimsonBright,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary,
                                            indicatorColor = CrimsonGlow
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    navHostContent(Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
private fun NavItemIcon(dest: MindTapDestination, selected: Boolean, unreadCount: Int) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = CrimsonBright, contentColor = TextPrimary) {
                    Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
    }
}
