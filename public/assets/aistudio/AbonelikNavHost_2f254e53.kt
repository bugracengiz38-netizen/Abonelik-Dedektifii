package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.AddEditSubscriptionScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InvoiceScanScreen
import com.example.ui.screens.SavingsRemindersScreen
import com.example.ui.screens.SubscriptionDetailScreen
import com.example.ui.screens.SubscriptionListScreen
import com.example.ui.state.InvoiceScanViewModel
import com.example.ui.state.MainUiState
import com.example.ui.state.SubscriptionViewModel
import com.example.ui.theme.HikeCoral
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SavingsGreen
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

object Routes {
  const val DASHBOARD = "dashboard"
  const val LIST = "subscriptions"
  const val SCAN = "scan_invoice"
  const val SAVINGS = "savings"
  const val ADD_EDIT = "add_edit"
  const val DETAIL = "detail/{subscriptionId}"

  fun detail(id: Long): String = "detail/$id"
}

private data class NavTabItem(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val bottomTabs = listOf(
  NavTabItem(
    route = Routes.DASHBOARD,
    labelRes = R.string.nav_dashboard,
    selectedIcon = Icons.Rounded.Dashboard,
    unselectedIcon = Icons.Outlined.Dashboard,
    testTag = "nav_tab_dashboard",
  ),
  NavTabItem(
    route = Routes.LIST,
    labelRes = R.string.nav_subscriptions,
    selectedIcon = Icons.Rounded.FormatListBulleted,
    unselectedIcon = Icons.Outlined.FormatListBulleted,
    testTag = "nav_tab_list",
  ),
  NavTabItem(
    route = Routes.SCAN,
    labelRes = R.string.nav_scan_invoice,
    selectedIcon = Icons.Rounded.DocumentScanner,
    unselectedIcon = Icons.Outlined.DocumentScanner,
    testTag = "nav_tab_scan",
  ),
  NavTabItem(
    route = Routes.SAVINGS,
    labelRes = R.string.nav_savings,
    selectedIcon = Icons.Rounded.Savings,
    unselectedIcon = Icons.Outlined.Savings,
    testTag = "nav_tab_savings",
  ),
)

@Composable
fun AbonelikNavHost(
  viewModel: SubscriptionViewModel,
  scanViewModel: InvoiceScanViewModel,
) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val formState by viewModel.formState.collectAsStateWithLifecycle()
  val scanUiState by scanViewModel.uiState.collectAsStateWithLifecycle()
  val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
  val scanFeedbackMessage by scanViewModel.feedbackMessage.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(feedbackMessage) {
    feedbackMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearFeedback()
    }
  }

  LaunchedEffect(scanFeedbackMessage) {
    scanFeedbackMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      scanViewModel.clearFeedback()
    }
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val isTopLevelTab = currentRoute == Routes.DASHBOARD ||
    currentRoute == Routes.LIST ||
    currentRoute == Routes.SCAN ||
    currentRoute == Routes.SAVINGS

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(OledBlack),
  ) {
    val useNavRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useNavRail && isTopLevelTab) {
        NavigationRail(
          containerColor = SurfaceLevel1,
          modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
          bottomTabs.forEach { tab ->
            val selected = currentRoute == tab.route
            NavigationRailItem(
              selected = selected,
              onClick = {
                if (!selected) {
                  navController.navigate(tab.route) {
                    popUpTo(Routes.DASHBOARD) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                }
              },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = stringResource(tab.labelRes),
                )
              },
              label = { Text(stringResource(tab.labelRes)) },
              colors = NavigationRailItemDefaults.colors(
                selectedIconColor = OledBlack,
                selectedTextColor = TextPrimary,
                indicatorColor = TextPrimary,
                unselectedIconColor = TextSecondary,
                unselectedTextColor = TextSecondary,
              ),
              modifier = Modifier.testTag(tab.testTag),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f),
        containerColor = OledBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
          if (!useNavRail && isTopLevelTab) {
            NavigationBar(
              containerColor = SurfaceLevel1,
              tonalElevation = 0.dp,
              windowInsets = WindowInsets.navigationBars,
            ) {
              bottomTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = {
                    if (!selected) {
                      navController.navigate(tab.route) {
                        popUpTo(Routes.DASHBOARD) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    }
                  },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = stringResource(tab.labelRes),
                    )
                  },
                  label = { Text(stringResource(tab.labelRes)) },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = OledBlack,
                    selectedTextColor = TextPrimary,
                    indicatorColor = TextPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                  ),
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        },
        floatingActionButton = {
          if (isTopLevelTab && currentRoute != Routes.SAVINGS && currentRoute != Routes.SCAN) {
            FloatingActionButton(
              onClick = {
                viewModel.prepareNewForm()
                navController.navigate(Routes.ADD_EDIT)
              },
              containerColor = SavingsGreen,
              contentColor = OledBlack,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.testTag("fab_add_subscription"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.action_add_subscription),
              )
            }
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          when (val state = uiState) {
            is MainUiState.Loading -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SavingsGreen)
              }
            }
            is MainUiState.Error -> {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(24.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(text = state.message, color = HikeCoral)
              }
            }
            is MainUiState.Success -> {
              NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD,
                modifier = Modifier.fillMaxSize(),
              ) {
                composable(Routes.DASHBOARD) {
                  DashboardScreen(
                    state = state,
                    onSelectCurrency = viewModel::setDisplayCurrency,
                    onAddClick = { template ->
                      viewModel.prepareNewForm(template)
                      navController.navigate(Routes.ADD_EDIT)
                    },
                    onSubscriptionClick = { id ->
                      navController.navigate(Routes.detail(id))
                    },
                    onViewAllClick = {
                      navController.navigate(Routes.LIST) {
                        popUpTo(Routes.DASHBOARD) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    },
                    onOpenSavingsClick = {
                      navController.navigate(Routes.SAVINGS) {
                        popUpTo(Routes.DASHBOARD) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    },
                  )
                }

                composable(Routes.LIST) {
                  SubscriptionListScreen(
                    state = state,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onCategoryFilterChange = viewModel::setCategoryFilter,
                    onStatusFilterChange = viewModel::setStatusFilter,
                    onSubscriptionClick = { id ->
                      navController.navigate(Routes.detail(id))
                    },
                  )
                }

                composable(Routes.SCAN) {
                  InvoiceScanScreen(
                    uiState = scanUiState,
                    onScanImage = { uri, label ->
                      scanViewModel.scanImageUri(context, uri, label)
                    },
                    onScanPdf = { uri ->
                      scanViewModel.scanPdfUri(context, uri)
                    },
                    onSaveSamplePdf = { uri ->
                      scanViewModel.saveSamplePdfToDevice(context, uri)
                    },
                    onSaveSamplePng = { uri ->
                      scanViewModel.saveSamplePngToDevice(context, uri)
                    },
                    onScanRawText = scanViewModel::scanRawText,
                    onOpenManualFallback = scanViewModel::openManualFallback,
                    onResetScan = scanViewModel::resetScan,
                    onServiceNameChange = scanViewModel::onServiceNameChange,
                    onCategoryChange = scanViewModel::onCategoryChange,
                    onAmountChange = scanViewModel::onAmountChange,
                    onCurrencyChange = scanViewModel::onCurrencyChange,
                    onBillingDateChange = scanViewModel::onBillingDateChange,
                    onBillingCycleChange = scanViewModel::onBillingCycleChange,
                    onNoteChange = scanViewModel::onNoteChange,
                    onApplyActionChange = scanViewModel::onApplyActionChange,
                    onConfirmSave = {
                      scanViewModel.confirmAndSave { savedId ->
                        if (savedId != null) {
                          navController.navigate(Routes.detail(savedId))
                        }
                      }
                    },
                  )
                }

                composable(Routes.SAVINGS) {
                  SavingsRemindersScreen(
                    state = state,
                    onToggleReminders = { enabled ->
                      viewModel.setRemindersEnabled(context, enabled)
                    },
                    onSelectDaysBefore = viewModel::setReminderDaysBefore,
                    onRunCheckNow = { viewModel.triggerImmediateCheck(context) },
                    onToggleSavingsFlag = viewModel::toggleSavingsFlag,
                    onSubscriptionClick = { id ->
                      navController.navigate(Routes.detail(id))
                    },
                  )
                }

                composable(Routes.ADD_EDIT) {
                  AddEditSubscriptionScreen(
                    formState = formState,
                    onApplyTemplate = viewModel::applyTemplate,
                    onNameChange = viewModel::onFormNameChange,
                    onCategoryChange = viewModel::onFormCategoryChange,
                    onAmountChange = viewModel::onFormAmountChange,
                    onCurrencyChange = viewModel::onFormCurrencyChange,
                    onCycleChange = viewModel::onFormCycleChange,
                    onStartDateChange = viewModel::onFormStartDateChange,
                    onStatusChange = viewModel::onFormStatusChange,
                    onNoteChange = viewModel::onFormNoteChange,
                    onReminderDaysChange = viewModel::onFormReminderDaysChange,
                    onSave = {
                      viewModel.saveForm {
                        navController.popBackStack()
                      }
                    },
                    onBack = { navController.popBackStack() },
                  )
                }

                composable(
                  route = Routes.DETAIL,
                  arguments = listOf(navArgument("subscriptionId") { type = NavType.LongType }),
                ) { entry ->
                  val id = entry.arguments?.getLong("subscriptionId") ?: -1L
                  val sub = state.allSubscriptions.firstOrNull { it.id == id }
                  if (sub != null) {
                    val history = state.priceHistoryMap[sub.id].orEmpty()
                    SubscriptionDetailScreen(
                      subscription = sub,
                      priceHistory = history,
                      today = state.today,
                      onBack = { navController.popBackStack() },
                      onEdit = { editable ->
                        viewModel.prepareEditForm(editable)
                        navController.navigate(Routes.ADD_EDIT)
                      },
                      onStatusChange = { newStatus ->
                        viewModel.updateSubscriptionStatus(sub.id, newStatus)
                      },
                      onToggleSavingsFlag = { flagged ->
                        viewModel.toggleSavingsFlag(sub.id, flagged)
                      },
                      onDeleteConfirm = {
                        viewModel.deleteSubscription(sub.id) {
                          navController.popBackStack()
                        }
                      },
                    )
                  } else {
                    Box(
                      modifier = Modifier
                        .fillMaxSize()
                        .background(OledBlack),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text("Abonelik bulunamadı.", color = TextSecondary)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
