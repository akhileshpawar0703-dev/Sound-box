package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SpeakerPhone
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.PayChimeApplication
import com.example.R
import com.example.security.AppLock
import com.example.security.findFragmentActivity
import com.example.service.SystemStatusHelper
import com.example.ui.components.Celebration
import com.example.ui.components.LocalHideAmounts
import com.example.ui.components.PaymentSuccessOverlay
import com.example.ui.screens.LockScreen
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CustomerLedgerScreen
import com.example.ui.screens.DetectionScreen
import com.example.ui.screens.UdharScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QrPayScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundboxHomeScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object PayChimeRoutes {
  const val SOUNDBOX = "soundbox"
  const val DASHBOARD = "dashboard"
  const val QR_PAY = "qr_pay"
  const val HISTORY = "history"
  const val SETTINGS = "settings"
  const val GUIDE = "guide"
  const val PROFILE = "profile"
  const val ABOUT = "about"
  const val DETECTION = "detection"
  const val UDHAR = "udhar"
  const val UDHAR_CUSTOMER = "udhar_customer/{customerId}"

  fun udharCustomer(id: Long) = "udhar_customer/$id"
}

/** Screens opened from elsewhere that slide in and hide the bottom bar. */
private val sideRoutes =
  setOf(
    PayChimeRoutes.GUIDE,
    PayChimeRoutes.PROFILE,
    PayChimeRoutes.ABOUT,
    PayChimeRoutes.DETECTION,
    PayChimeRoutes.UDHAR,
    PayChimeRoutes.UDHAR_CUSTOMER,
  )

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val navTabs =
  listOf(
    NavTab(
      route = PayChimeRoutes.SOUNDBOX,
      labelRes = R.string.nav_soundbox,
      selectedIcon = Icons.Rounded.SpeakerPhone,
      unselectedIcon = Icons.Outlined.SpeakerPhone,
      testTag = "nav_tab_soundbox",
    ),
    NavTab(
      route = PayChimeRoutes.DASHBOARD,
      labelRes = R.string.nav_dashboard,
      selectedIcon = Icons.Rounded.AutoGraph,
      unselectedIcon = Icons.Outlined.AutoGraph,
      testTag = "nav_tab_dashboard",
    ),
    NavTab(
      route = PayChimeRoutes.QR_PAY,
      labelRes = R.string.nav_qr_pay,
      selectedIcon = Icons.Rounded.QrCode2,
      unselectedIcon = Icons.Outlined.QrCode2,
      testTag = "nav_tab_qr_pay",
    ),
    NavTab(
      route = PayChimeRoutes.HISTORY,
      labelRes = R.string.nav_history,
      selectedIcon = Icons.Rounded.History,
      unselectedIcon = Icons.Outlined.History,
      testTag = "nav_tab_history",
    ),
    NavTab(
      route = PayChimeRoutes.SETTINGS,
      labelRes = R.string.nav_settings,
      selectedIcon = Icons.Rounded.Settings,
      unselectedIcon = Icons.Outlined.Settings,
      testTag = "nav_tab_settings",
    ),
  )

/**
 * Entry point. Shows nothing until the saved settings are read (so a locked app never flashes its
 * screens), then either the lock screen or the app itself.
 */
@Composable
fun PayChimeApp(viewModel: PayChimeViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  // "Block screenshots": Android hides the window from screenshots, screen recording and the
  // recent-apps preview while this flag is set.
  val activity = context as? Activity
  val privacyScreen = uiState.settings.privacyScreen
  DisposableEffect(activity, privacyScreen) {
    if (privacyScreen) {
      activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
      activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
  }

  when {
    !uiState.settingsLoaded ->
      Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))

    uiState.isLocked -> {
      val activity = remember(context) { context.findFragmentActivity() }
      val promptTitle = stringResource(R.string.lock_prompt_title)
      val promptSubtitle = stringResource(R.string.lock_prompt_subtitle)
      val unlock: () -> Unit = {
        if (activity != null) {
          AppLock.prompt(
            activity = activity,
            title = promptTitle,
            subtitle = promptSubtitle,
            onSuccess = viewModel::onAppUnlocked,
          )
        } else {
          viewModel.onAppUnlocked()
        }
      }
      LaunchedEffect(Unit) {
        // With no screen lock set on the phone there is nothing to ask for, so never trap the user.
        if (AppLock.isAvailable(context)) unlock() else viewModel.onAppUnlocked()
      }
      LockScreen(storeName = uiState.settings.storeName, onUnlockClick = unlock)
    }

    else ->
      CompositionLocalProvider(LocalHideAmounts provides uiState.settings.hideAmounts) {
        PayChimeMain(viewModel = viewModel, uiState = uiState)
      }
  }
}

@Composable
private fun RowScope.PayChimeNavItem(tab: NavTab, selected: Boolean, onClick: () -> Unit) {
  val label = stringResource(tab.labelRes)
  val iconScale by
    animateFloatAsState(
      targetValue = if (selected) 1.15f else 1f,
      animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
      label = "tab_icon_scale",
    )
  NavigationBarItem(
    selected = selected,
    onClick = onClick,
    icon = {
      Icon(
        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
        contentDescription = label,
        modifier = Modifier.scale(iconScale),
      )
    },
    label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    colors =
      NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onSurface,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
      ),
    modifier = Modifier.testTag(tab.testTag),
  )
}

@Composable
private fun PayChimeMain(viewModel: PayChimeViewModel, uiState: PayChimeUiState) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val udharViewModel: UdharViewModel = viewModel()
  val detections by (context.applicationContext as PayChimeApplication).detections.collectAsStateWithLifecycle()
  val udharState by udharViewModel.uiState.collectAsStateWithLifecycle()

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemStatus()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val activity = context as? Activity
  val keepAwake = uiState.settings.keepScreenAwake
  DisposableEffect(activity, keepAwake) {
    if (keepAwake) {
      activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  var celebration by remember { mutableStateOf<Celebration?>(null) }
  var celebrationVisible by remember { mutableStateOf(false) }
  LaunchedEffect(viewModel) {
    viewModel.paymentEvents.collect { payment ->
      val isBig = viewModel.uiState.value.settings.isBigPayment(payment.amount)
      celebration = Celebration(payment = payment, isBig = isBig)
      celebrationVisible = true
    }
  }
  LaunchedEffect(celebration) {
    if (celebration != null) {
      delay(3_200L)
      celebrationVisible = false
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.exportEvents.collect { file -> shareCsv(context, file, "PayChime payments", "Share payments CSV") }
  }

  LaunchedEffect(udharViewModel) {
    udharViewModel.exportEvents.collect { file -> shareCsv(context, file, "PayChime udhar", "Share udhar CSV") }
  }

  LaunchedEffect(viewModel) {
    viewModel.toastEvents.collect { message ->
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(message)
    }
  }

  LaunchedEffect(udharViewModel) {
    udharViewModel.toastEvents.collect { message ->
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(message)
    }
  }

  val navigateToTab: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  val requestedRoute by viewModel.routeRequests.collectAsStateWithLifecycle()
  LaunchedEffect(requestedRoute) {
    when (requestedRoute) {
      PayChimeRoutes.QR_PAY -> navigateToTab(PayChimeRoutes.QR_PAY)
      PayChimeRoutes.UDHAR -> navController.navigate(PayChimeRoutes.UDHAR) { launchSingleTop = true }
      else -> return@LaunchedEffect
    }
    viewModel.routeHandled()
  }

  val showMainNavBar =
    currentDestination?.route !in sideRoutes

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useNavRail && showMainNavBar) {
          Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 0.dp,
            ) {
              navTabs.forEach { tab ->
                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                PayChimeNavItem(
                  tab = tab,
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavRail && showMainNavBar) {
          NavigationRail(modifier = Modifier.fillMaxHeight()) {
            navTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              val label = stringResource(tab.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = PayChimeRoutes.SOUNDBOX,
            enterTransition = {
              if (targetState.destination.route in sideRoutes) {
                slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(260))
              } else {
                fadeIn(tween(260, delayMillis = 60)) + slideInVertically(tween(320)) { it / 30 }
              }
            },
            exitTransition = { fadeOut(tween(140)) },
            popEnterTransition = { fadeIn(tween(240)) },
            popExitTransition = {
              if (initialState.destination.route in sideRoutes) {
                slideOutHorizontally(tween(280)) { it / 3 } + fadeOut(tween(220))
              } else {
                fadeOut(tween(140))
              }
            },
          ) {
            composable(PayChimeRoutes.SOUNDBOX) {
              SoundboxHomeScreen(
                uiState = uiState,
                onToggleMute = viewModel::toggleMute,
                onUpdateStoreName = viewModel::updateStoreName,
                onCompleteSetup = viewModel::completeShopSetup,
                onReplayLast = viewModel::replayLast,
                onReplayPayment = viewModel::replayPayment,
                onDeletePayment = viewModel::deletePayment,
                onAmountChanged = viewModel::onAmountInputChanged,
                onQuickAmountClick = viewModel::setQuickAmount,
                onSelectSimApp = viewModel::selectSimApp,
                onSimulatePayment = viewModel::simulatePayment,
                onTestVoice = viewModel::testVoice,
                onToggleAutoDemo = viewModel::toggleAutoDemo,
                onToggleRushHour = viewModel::setDemoRushHour,
                onOpenDashboard = { navigateToTab(PayChimeRoutes.DASHBOARD) },
                udharSummary = udharState.summary,
                onOpenUdhar = { navController.navigate(PayChimeRoutes.UDHAR) },
                onOpenQrPay = { navigateToTab(PayChimeRoutes.QR_PAY) },
                onOpenGuide = { navController.navigate(PayChimeRoutes.GUIDE) },
                onSeeAllHistory = { navigateToTab(PayChimeRoutes.HISTORY) },
                onRefreshReadiness = viewModel::refreshSystemStatus,
                onAnnounceTotal = viewModel::announceTodayTotal,
                onOpenProfile = { navController.navigate(PayChimeRoutes.PROFILE) },
              )
            }

            composable(PayChimeRoutes.DASHBOARD) {
              DashboardScreen(
                uiState = uiState,
                onLoadSampleDay = viewModel::loadSampleShopDay,
                onRunRushBurst = viewModel::runRushHourBurst,
                onResetDemoData = viewModel::resetDemoData,
                onGoToSoundbox = { navigateToTab(PayChimeRoutes.SOUNDBOX) },
              )
            }

            composable(PayChimeRoutes.UDHAR) {
              UdharScreen(
                state = udharState,
                onQuickEntry = { existingId, name, phone, isCredit, amountText, note, dueDays, onDone ->
                  udharViewModel.quickEntry(existingId, name, phone, isCredit, amountText, note, dueDays, onDone)
                },
                onOpenCustomer = { id -> navController.navigate(PayChimeRoutes.udharCustomer(id)) },
                onNotify = udharViewModel::notify,
                onExport = udharViewModel::exportCsv,
                onBack = { navController.popBackStack() },
              )
            }

            composable(
              route = PayChimeRoutes.UDHAR_CUSTOMER,
              arguments = listOf(navArgument("customerId") { type = NavType.LongType }),
            ) { entry ->
              CustomerLedgerScreen(
                customerId = entry.arguments?.getLong("customerId") ?: 0L,
                state = udharState,
                onBack = { navController.popBackStack() },
                onAddEntry = udharViewModel::addEntry,
                onDeleteEntry = udharViewModel::deleteEntry,
                onEditCustomer = { balance, name, phone -> udharViewModel.updateCustomer(balance.customer, name, phone) },
                onDeleteCustomer = udharViewModel::deleteCustomer,
                onNotify = udharViewModel::notify,
              )
            }

            composable(PayChimeRoutes.QR_PAY) {
              QrPayScreen(
                uiState = uiState,
                onCollectAmountChanged = viewModel::onCollectAmountChanged,
                onQuickAmountClick = viewModel::setCollectQuickAmount,
                onUpdateMerchantUpiId = viewModel::updateMerchantUpiId,
                onConfirmQrReceived = { raw, appId -> viewModel.recordQrCounterPayment(raw, appId) },
                onRealUpiIntentResult = viewModel::handleRealUpiIntentResult,
                onNotifyMessage = { msg ->
                  scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(msg)
                  }
                },
              )
            }

            composable(PayChimeRoutes.HISTORY) {
              HistoryScreen(
                uiState = uiState,
                onSearchChanged = viewModel::setHistorySearch,
                onFilterChanged = viewModel::setHistoryAppFilter,
                onReplayPayment = viewModel::replayPayment,
                onDeletePayment = viewModel::deletePayment,
                onClearHistory = viewModel::clearHistory,
                onBuildShareText = viewModel::buildDailySummaryShareText,
                onExportCsv = viewModel::exportCsv,
              )
            }

            composable(PayChimeRoutes.SETTINGS) {
              SettingsScreen(
                uiState = uiState,
                onUpdateStoreName = viewModel::updateStoreName,
                onUpdateMerchantUpiId = viewModel::updateMerchantUpiId,
                onAutoListenToggle = viewModel::setAutoListenEnabled,
                onAutoBankSmsToggle = viewModel::setAutoBankSmsEnabled,
                onAutoBackgroundToggle = viewModel::setAutoBackgroundEnabled,
                onPermissionsChanged = viewModel::refreshSystemStatus,
                onLanguageSelected = viewModel::setLanguage,
                onVolumeSelected = viewModel::setVolumeLevel,
                onSpeechSpeedSelected = viewModel::setSpeechSpeed,
                onChimeToggle = viewModel::setChimeEnabled,
                onVibrateToggle = viewModel::setVibrateEnabled,
                onKeepAwakeToggle = viewModel::setKeepScreenAwake,
                onTestVoice = viewModel::testVoice,
                onOpenGuide = { navController.navigate(PayChimeRoutes.GUIDE) },
                onDailyGoalSelected = viewModel::setDailyGoal,
                onRepeatToggle = viewModel::setRepeatAnnouncement,
                onAnnounceAppToggle = viewModel::setAnnounceApp,
                onThankYouChanged = viewModel::setThankYouMessage,
                onBigPaymentSelected = viewModel::setBigPaymentThreshold,
                onOpenProfile = { navController.navigate(PayChimeRoutes.PROFILE) },
                onOpenAbout = { navController.navigate(PayChimeRoutes.ABOUT) },
                onOpenDetection = { navController.navigate(PayChimeRoutes.DETECTION) },
                onVoiceSelected = viewModel::setVoiceName,
                onPreviewVoice = viewModel::previewVoice,
                onToneSelected = viewModel::setVoiceTone,
                onAnnounceStyleSelected = viewModel::setAnnounceStyle,
                onChimeStyleSelected = viewModel::setChimeStyle,
                onPreviewChime = viewModel::previewChime,
              )
            }

            composable(PayChimeRoutes.DETECTION) {
              DetectionScreen(
                entries = detections,
                readiness = uiState.readiness,
                onBack = { navController.popBackStack() },
                onReconnect = viewModel::reconnectListener,
                onScan = { viewModel.scanForMissedPayments() },
                onOpenAccessSettings = { SystemStatusHelper.openNotificationListenerSettings(context) },
                onOpenBatterySettings = { SystemStatusHelper.openBatterySettings(context) },
                onClear = { (context.applicationContext as PayChimeApplication).clearDetections() },
              )
            }

            composable(PayChimeRoutes.ABOUT) {
              AboutScreen(
                paymentCount = uiState.allTimeCount,
                customerCount = udharState.balances.size,
                onBack = { navController.popBackStack() },
                onCopied = { viewModel.notify("App details copied.") },
              )
            }

            composable(PayChimeRoutes.PROFILE) {
              ProfileScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSaveProfile = viewModel::saveProfile,
                onSaveUpiId = viewModel::updateMerchantUpiId,
                onPhotoPicked = viewModel::setProfilePhoto,
                onRemovePhoto = viewModel::removeProfilePhoto,
                onOpenQr = { navigateToTab(PayChimeRoutes.QR_PAY) },
                onPrivacyScreenToggle = viewModel::setPrivacyScreen,
                onHideAmountsToggle = viewModel::setHideAmounts,
                onEraseAllData = viewModel::eraseAllData,
                onOpenAbout = { navController.navigate(PayChimeRoutes.ABOUT) },
                onAppLockToggle = { enable ->
                  if (!enable) {
                    viewModel.setAppLockEnabled(false)
                  } else {
                    val activity = context.findFragmentActivity()
                    if (activity == null || !AppLock.isAvailable(activity)) {
                      viewModel.notify(context.getString(R.string.settings_lock_unavailable))
                    } else {
                      AppLock.prompt(
                        activity = activity,
                        title = context.getString(R.string.lock_prompt_title),
                        subtitle = context.getString(R.string.settings_lock_confirm),
                        onSuccess = { viewModel.setAppLockEnabled(true) },
                      )
                    }
                  }
                },
              )
            }

            composable(PayChimeRoutes.GUIDE) {
              GuideScreen(
                uiState = uiState,
                onTestVoice = viewModel::testVoice,
                onBackClick = { navController.popBackStack() },
              )
            }
          }
        }
      }
    }

    PaymentSuccessOverlay(
      visible = celebrationVisible,
      celebration = celebration,
      onDismiss = { celebrationVisible = false },
    )
  }
}

/** Opens the share sheet for an exported CSV file. */
private fun shareCsv(context: android.content.Context, file: ExportedFile, label: String, chooserTitle: String) {
  val send =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/csv"
      putExtra(Intent.EXTRA_STREAM, file.uri)
      clipData = ClipData.newRawUri(label, file.uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
}
