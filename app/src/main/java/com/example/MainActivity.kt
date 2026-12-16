package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LeakTab
import com.example.ui.LeakViewModel
import com.example.ui.screens.AlertInboxSheet
import com.example.ui.screens.BudgetScreen
import com.example.ui.screens.CategoryDetailSheet
import com.example.ui.screens.GuidedSetupScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.QuickLogSheet
import com.example.ui.screens.SettingsAndBackupSheet
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.TransactionDrillDownSheet
import com.example.ui.theme.LeakTheme
import com.example.ui.theme.LocalLeakColors
import com.example.worker.LeakNotificationHelper

class MainActivity : ComponentActivity() {

  private var pendingNavTarget by mutableStateOf<String?>(null)

  @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    pendingNavTarget = intent?.getStringExtra(LeakNotificationHelper.EXTRA_NAV_TARGET)

    setContent {
      val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
      val vm: LeakViewModel = viewModel()
      val uiState by vm.uiState.collectAsStateWithLifecycle()
      val systemInDark = isSystemInDarkTheme()
      val isDark = uiState.settings.useDarkTheme ?: systemInDark

      LaunchedEffect(isDark) {
        enableEdgeToEdge(
          statusBarStyle =
            if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
          navigationBarStyle =
            if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
      }

      LeakTheme(darkTheme = isDark) {
        LeakAppRoot(
          isWideScreen = widthSizeClass != WindowWidthSizeClass.Compact,
          pendingNavTarget = pendingNavTarget,
          onConsumedNavTarget = { pendingNavTarget = null },
          viewModel = vm,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    pendingNavTarget = intent.getStringExtra(LeakNotificationHelper.EXTRA_NAV_TARGET)
  }
}

@Composable
fun LeakAppRoot(
  isWideScreen: Boolean,
  pendingNavTarget: String?,
  onConsumedNavTarget: () -> Unit,
  viewModel: LeakViewModel = viewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val leakColors = LocalLeakColors.current
  val snackbarHostState = remember { SnackbarHostState() }

  var currentTab by remember { mutableStateOf(LeakTab.TODAY) }
  var showQuickLog by remember { mutableStateOf(false) }
  var showInbox by remember { mutableStateOf(false) }
  var showSettings by remember { mutableStateOf(false) }

  LaunchedEffect(pendingNavTarget, state.settings.onboardingCompleted) {
    if (!state.settings.onboardingCompleted || pendingNavTarget == null) return@LaunchedEffect
    when (pendingNavTarget) {
      LeakNotificationHelper.TARGET_HABITS -> currentTab = LeakTab.HABITS
      LeakNotificationHelper.TARGET_QUICK_LOG -> showQuickLog = true
      LeakNotificationHelper.TARGET_TODAY -> currentTab = LeakTab.TODAY
    }
    onConsumedNavTarget()
  }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearStatusMessage()
  }

  if (!state.isReady) {
    Box(
      modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(24.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.sikkanam_logo),
          contentDescription = "Sikkanam Logo",
          modifier = Modifier.size(80.dp).clip(RoundedCornerShape(20.dp)),
        )
        Text(
          text = "சிக்கனம் (Sikkanam – Spend Tracker & Budget)",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "சிறு துளி பெரு வெள்ளம்",
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.SemiBold,
          color = leakColors.mint,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "Small drops make a mighty ocean",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Light,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        CircularProgressIndicator(color = leakColors.mint, modifier = Modifier.size(32.dp))
      }
    }
    return
  }

  if (!state.settings.onboardingCompleted) {
    GuidedSetupScreen(
      yearMonth = state.selectedYearMonth,
      categories = state.categories,
      bankAccounts = state.bankAccounts,
      onAddCategory = viewModel::addCategory,
      onAddBankAccount = viewModel::addBankAccount,
      onCompleteSetup = viewModel::completeGuidedSetup,
    )
    return
  }

  if (currentTab != LeakTab.TODAY) {
    BackHandler { currentTab = LeakTab.TODAY }
  }

  val navItems =
    listOf(
      Triple(LeakTab.TODAY, stringResource(R.string.tab_today), Icons.Filled.Today to Icons.Outlined.Today),
      Triple(
        LeakTab.BUDGET,
        stringResource(R.string.tab_budget),
        Icons.Filled.AccountBalanceWallet to Icons.Outlined.AccountBalanceWallet,
      ),
      Triple(
        LeakTab.INSIGHTS,
        stringResource(R.string.tab_insights),
        Icons.Filled.DonutLarge to Icons.Outlined.DonutLarge,
      ),
      Triple(
        LeakTab.HABITS,
        stringResource(R.string.tab_habits),
        Icons.Filled.Psychology to Icons.Outlined.Psychology,
      ),
    )

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showQuickLog = true },
        containerColor = leakColors.mint,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("quick_log_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.quick_log))
      }
    },
    bottomBar = {
      if (!isWideScreen) {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
          navItems.forEach { (tab, label, icons) ->
            val selected = currentTab == tab
            NavigationBarItem(
              selected = selected,
              onClick = { currentTab = tab },
              icon = {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = label,
                )
              },
              label = { Text(label) },
              colors =
                NavigationBarItemDefaults.colors(
                  selectedIconColor = leakColors.mint,
                  selectedTextColor = leakColors.mint,
                  indicatorColor = leakColors.mintContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
              modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (isWideScreen) {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
          navItems.forEach { (tab, label, icons) ->
            val selected = currentTab == tab
            NavigationRailItem(
              selected = selected,
              onClick = { currentTab = tab },
              icon = {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = label,
                )
              },
              label = { Text(label) },
              modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
            )
          }
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxSize()) {
        when (currentTab) {
          LeakTab.TODAY ->
            TodayScreen(
              state = state,
              onPreviousMonth = viewModel::previousMonth,
              onNextMonth = viewModel::nextMonth,
              onOpenQuickLog = { showQuickLog = true },
              onOpenInbox = { showInbox = true },
              onOpenSettings = { showSettings = true },
              onOpenHabits = { currentTab = LeakTab.HABITS },
              onOpenBudget = { currentTab = LeakTab.BUDGET },
              onToggleDailyBalances = viewModel::toggleShowDailyBalances,
              onAddBankAccount = viewModel::addBankAccount,
              onLogTransfer = viewModel::logTransfer,
              onDeleteTransfer = viewModel::deleteTransfer,
              onOpenDrillDown = viewModel::openDrillDown,
              onAnswerWorthIt = viewModel::answerWorthIt,
              onDeleteTransaction = viewModel::deleteTransaction,
              onUpdateTransaction = viewModel::updateTransaction,
            )

          LeakTab.BUDGET ->
            BudgetScreen(
              state = state,
              onPreviousMonth = viewModel::previousMonth,
              onNextMonth = viewModel::nextMonth,
              onSaveBudget = viewModel::saveMonthlyBudget,
              onSaveBankAccountsAndBalances = viewModel::saveBankAccountsAndBalances,
              onAddBankAccount = viewModel::addBankAccount,
              onArchiveBankAccount = viewModel::archiveBankAccount,
              onLogTransfer = viewModel::logTransfer,
              onDeleteTransfer = viewModel::deleteTransfer,
              onCopyPreviousMonth = viewModel::copyPreviousMonthPlan,
              onAddCategory = viewModel::addCategory,
              onOpenCategoryDetail = viewModel::openCategoryDetail,
              onSaveRecurringRule = viewModel::saveRecurringRule,
              onDeleteRecurringRule = viewModel::deleteRecurringRule,
            )

          LeakTab.INSIGHTS ->
            InsightsScreen(
              state = state,
              onPreviousMonth = viewModel::previousMonth,
              onNextMonth = viewModel::nextMonth,
              onOpenCategoryDetail = viewModel::openCategoryDetail,
              onOpenDrillDown = viewModel::openDrillDown,
            )

          LeakTab.HABITS ->
            HabitsScreen(
              state = state,
              onRefreshSundayReview = viewModel::refreshSundayReview,
              onApplySundayReviewAction = viewModel::applySundayReviewAction,
              onBuyWishlistItem = viewModel::buyWishlistItem,
              onSkipWishlistItem = viewModel::skipWishlistItem,
              onAnswerWorthIt = viewModel::answerWorthIt,
            )
        }
      }
    }
  }

  if (showQuickLog) {
    QuickLogSheet(
      categories = state.categories,
      bankAccounts = state.bankAccounts,
      recentMerchants = state.recentMerchants,
      incomePaise = state.currentMonthConfig?.incomePaise ?: 0L,
      workHoursPerMonth = state.currentMonthConfig?.workHoursPerMonth ?: 160,
      impulseThresholdPaise = state.settings.impulseThresholdPaise,
      defaultWaitHours = state.settings.defaultWaitHours,
      selectedYearMonth = state.selectedYearMonth,
      onDismiss = { showQuickLog = false },
      onAddCategory = viewModel::addCategory,
      onLogExpense = viewModel::logTransaction,
      onParkOnWishlist = viewModel::parkOnWishlist,
    )
  }

  if (showInbox) {
    AlertInboxSheet(
      alerts = state.pendingAlerts,
      categories = state.categories,
      bankAccounts = state.bankAccounts,
      onConfirmAlert = viewModel::confirmAlert,
      onDismissAlert = viewModel::dismissAlert,
      onOpenSettings = {
        showInbox = false
        showSettings = true
      },
      onDismiss = { showInbox = false },
    )
  }

  if (showSettings) {
    SettingsAndBackupSheet(
      settings = state.settings,
      onToggleDailyBalances = viewModel::toggleShowDailyBalances,
      onToggleDarkTheme = viewModel::setUseDarkTheme,
      onSetImpulseThreshold = viewModel::setImpulseThresholdPaise,
      onSetDefaultWaitHours = viewModel::setDefaultWaitHours,
      onSetAutoCapture = viewModel::setAutoCaptureEnabled,
      onSetSundayReminder = viewModel::setSundayReminderEnabled,
      onExportJson = viewModel::exportBackupJson,
      onImportJson = viewModel::importBackupJson,
      onExportCsv = viewModel::exportTransactionsCsv,
      onSelectAutoBackupTree = viewModel::setBackupFolderUri,
      onDismiss = { showSettings = false },
    )
  }

  val detailCat =
    state.selectedCategoryDetailId?.let { id -> state.categories.firstOrNull { it.id == id } }
  if (detailCat != null) {
    CategoryDetailSheet(
      category = detailCat,
      state = state,
      onOpenDrillDown = viewModel::openDrillDown,
      onDismiss = { viewModel.openCategoryDetail(null) },
    )
  }

  val drillFilter = state.drillDownFilter
  if (drillFilter != null) {
    TransactionDrillDownSheet(
      filter = drillFilter,
      categories = state.categories,
      bankAccounts = state.bankAccounts,
      incomePaise = state.currentMonthConfig?.incomePaise ?: 0L,
      workHoursPerMonth = state.currentMonthConfig?.workHoursPerMonth ?: 160,
      onDeleteTransaction = viewModel::deleteTransaction,
      onUpdateTransaction = viewModel::updateTransaction,
      onDismiss = viewModel::closeDrillDown,
    )
  }
}
