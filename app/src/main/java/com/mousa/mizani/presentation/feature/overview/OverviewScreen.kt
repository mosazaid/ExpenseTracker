package com.mousa.mizani.presentation.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.mousa.mizani.R
import com.mousa.mizani.domain.features.HomeCard
import com.mousa.mizani.presentation.feature.recurring.due.DueRecurringBanner
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.presentation.common.AccountBalanceCards
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.feature.overview.components.FinancialInsightsCard
import com.mousa.mizani.presentation.navigation.AddTransaction
import com.mousa.mizani.presentation.navigation.EditTransfer
import com.mousa.mizani.presentation.navigation.EditWallet
import com.mousa.mizani.presentation.navigation.History
import com.mousa.mizani.presentation.navigation.Loans
import com.mousa.mizani.presentation.navigation.Transfer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mousa.mizani.presentation.navigation.Wallet
import com.mousa.mizani.presentation.theme.*
import com.mousa.mizani.presentation.feature.loans.LoansViewModel
import com.mousa.mizani.presentation.feature.overview.OverviewViewModel
import com.mousa.mizani.presentation.navigation.Budgets
import com.mousa.mizani.presentation.navigation.SalaryPlan
import com.mousa.mizani.presentation.feature.salaryplan.SalaryPlanCardViewModel
import com.mousa.mizani.presentation.feature.overview.components.FinancialHealthScoreCard
import com.mousa.mizani.presentation.feature.overview.components.PlanAndBudgetsCard
import com.mousa.mizani.presentation.common.TransactionDetailBottomSheet
import com.mousa.mizani.presentation.feature.budget.BudgetViewModel
import kotlinx.coroutines.launch
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    navController: NavController,
    viewModel: OverviewViewModel = hiltViewModel(),
    loansViewModel: LoansViewModel = hiltViewModel(),
    budgetViewModel: BudgetViewModel = hiltViewModel(),
    planViewModel: SalaryPlanCardViewModel = hiltViewModel(),
    gameViewModel: com.mousa.mizani.presentation.feature.gamification.GamificationViewModel = hiltViewModel(),
    choicesViewModel: com.mousa.mizani.presentation.feature.features.FeatureChoicesViewModel = hiltViewModel()
) {
    val monthMode by viewModel.monthMode.collectAsState()
    val calcPrefs by viewModel.calculationPreferences.collectAsState()
    val allTransactions by viewModel.allTransactions.collectAsState(initial = emptyList())
    val allCategories by viewModel.allCategories.collectAsState(initial = emptyList())
    val categoryMap = remember(allCategories) { allCategories.associateBy { it.id } }
    val budgetProgressMap by budgetViewModel.budgetProgressMap.collectAsState()
    val salaryPlan by planViewModel.plan.collectAsState()

    val preservedAmount by loansViewModel.preservedAmount.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var detailTarget by remember { mutableStateOf<Transaction?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
                loansViewModel.loadMonthlyData()
                budgetViewModel.loadBudgetProgress()
                planViewModel.refresh()
                gameViewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // monthSummary is a StateFlow computed in the ViewModel background scope.
    val monthSummary by viewModel.monthSummary.collectAsState()

    val game by gameViewModel.state.collectAsState()
    val choices by choicesViewModel.choices.collectAsState()
    val challenge by gameViewModel.challenge.collectAsState()
    val categoryNames = categoryMap.mapValues { (_, category) -> com.mousa.mizani.presentation.common.localizedCategoryName(category.name) }
    val gameUi = rememberOverviewGameUi()
    val dueAttentionCount by viewModel.dueAttentionCount.collectAsState()
    val listState = rememberLazyListState()
    var previousDueCount by remember { mutableIntStateOf(dueAttentionCount) }
    // The banner is inserted above the first card; bring it into view unless the user scrolled away.
    LaunchedEffect(dueAttentionCount) {
        val shouldScroll = DueBannerReveal.shouldScrollToBanner(
            previousCount = previousDueCount,
            newCount = dueAttentionCount,
            firstVisibleIndex = listState.firstVisibleItemIndex
        )
        previousDueCount = dueAttentionCount
        if (shouldScroll) listState.scrollToItem(0)
    }
    var summaryExpanded by remember { mutableStateOf(true) }

    val cashBal = monthSummary.currentBalances.cash
    val bankBal = monthSummary.currentBalances.bank
    // Total available balance in header strictly excludes wallet (Cash + Bank only; funds moved to wallet are deducted)
    val totalAvailable = (cashBal + bankBal)
    val recentTransactions = remember(allTransactions) { allTransactions.take(4) }
    val pendingSmsList by viewModel.pendingSmsList.collectAsState()

    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val locationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            val locHelper = com.mousa.mizani.core.location.LocationHelper(context)
            val loc = locHelper.detectLocationInfo()
            coroutineScope.launch {
                if (loc != null) {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.overview_location_synced, loc.cityName ?: context.getString(R.string.overview_gps_active), loc.countryCode ?: ""),
                        duration = SnackbarDuration.Short
                    )
                } else {
                    snackbarHostState.showSnackbar(context.getString(R.string.overview_location_detected))
                }
            }
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.overview_location_permission))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(
                title = stringResource(R.string.app_short_name),
                navController = navController,
                actions = {
                    IconButton(
                        onClick = {
                            if (com.mousa.mizani.core.permission.PermissionHelper.hasLocationPermission(context)) {
                                val locHelper = com.mousa.mizani.core.location.LocationHelper(context)
                                val loc = locHelper.detectLocationInfo()
                                coroutineScope.launch {
                                    if (loc != null) {
                                        snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.overview_location_synced, loc.cityName ?: context.getString(R.string.overview_gps_active), loc.countryCode ?: ""),
                                            duration = SnackbarDuration.Short
                                        )
                                    } else {
                                        snackbarHostState.showSnackbar(context.getString(R.string.overview_gps_acquired))
                                    }
                                }
                            } else {
                                locationPermissionLauncher.launch(com.mousa.mizani.core.permission.PermissionHelper.LOCATION_PERMISSIONS)
                            }
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GpsFixed,
                            contentDescription = stringResource(R.string.overview_sync_gps),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 88.dp)
        ) {
            // 1. Due recurring items that need the user
            if (dueAttentionCount > 0) {
                item(key = "due-recurring-banner") {
                    DueRecurringBanner(
                        count = dueAttentionCount,
                        onReview = viewModel::reopenRecurring
                    )
                }
            }

            // 2. Hero Total Available Balance & Asset Distribution
            item(key = "hero-balance-card") {
                HeroBalanceCard(
                    totalBalance = totalAvailable,
                    cashBalance = cashBal,
                    bankBalance = bankBal,
                    walletBalance = monthSummary.cumulativeWalletBalance
                )
            }

            // 3. Quick Action Pills
            item(key = "quick-actions-row") {
                QuickActionsRow(
                    isSalaryMode = monthMode == MonthMode.SALARY,
                    onTransfer = { navController.navigate(Transfer) },
                    onAddTransaction = { navController.navigate(AddTransaction()) },
                    onWallet = { navController.navigate(Wallet) }
                )
            }

            gamificationItems(game, challenge, gameUi, gameViewModel) { id -> categoryNames[id].orEmpty() }

            // 4. Detailed Account Balance Cards (Cash / Bank)
            item(key = "account-balances") {
                AccountBalanceCards(
                    cashBalance = monthSummary.currentBalances.cash,
                    bankBalance = monthSummary.currentBalances.bank
                )
            }

            // 5. Preserved for Loans Banner (if active)
            if (choices.shows(HomeCard.LOAN_BANNERS) && preservedAmount > 0) {
                val spendable = (totalAvailable - preservedAmount).coerceAtLeast(0.0)
                item(key = "preserved-loan-banner") {
                    PreservedLoanCard(
                        preservedAmount = preservedAmount,
                        spendableAmount = spendable,
                        onNavigateLoans = { navController.navigate(Loans) }
                    )
                }
            }

            // 5b. Paid Loans Banner (if loans paid this month)
            if (choices.shows(HomeCard.LOAN_BANNERS) && monthSummary.totalPaidLoans > 0) {
                item(key = "paid-loans-banner") {
                    PaidLoanCard(
                        paidAmount = monthSummary.totalPaidLoans,
                        paidLoans = monthSummary.paidLoans,
                        onNavigateLoans = { navController.navigate(Loans) }
                    )
                }
            }

            // 6. Monthly Financial Overview (Spending progress, metrics & breakdown)
            if (choices.shows(HomeCard.MONTH_SUMMARY)) {
                item(key = "month-summary-card") {
                    MonthlyFinancialSummaryCard(
                        monthSummary = monthSummary,
                        isExpanded = summaryExpanded,
                        onToggleExpand = { summaryExpanded = !summaryExpanded }
                    )
                }
            }

            // 7. Gamified Financial Health Score Card
            if (choices.shows(HomeCard.HEALTH_SCORE)) {
                item(key = "financial-health-score-card") {
                    FinancialHealthScoreCard(
                        totalIncome = monthSummary.monthIncome,
                        totalExpense = monthSummary.monthExpense,
                        budgetAdherenceRatio = if (budgetProgressMap.isNotEmpty()) {
                            val normalCount = budgetProgressMap.values.count { !it.isOverBudget }
                            (normalCount.toFloat() / budgetProgressMap.size.toFloat()).coerceIn(0f, 1f)
                        } else 0.85f,
                        activeLoansUnpaidCount = monthSummary.dueReminders.size,
                        previousScore = game.previousHealthScore.takeIf { com.mousa.mizani.data.preferences.GameFeature.HEALTH_TREND in game.features },
                        onScore = gameViewModel::saveHealthScore
                    )
                }
            }

            // 7b. Salary plan and the budget closest to its limit
            if (choices.shows(HomeCard.PLAN_BUDGETS)) {
                item(key = "plan-and-budgets-card") {
                    PlanAndBudgetsCard(
                        plan = salaryPlan,
                        budgets = budgetProgressMap.values,
                        categoryMap = categoryMap,
                        onOpenPlan = { navController.navigate(SalaryPlan) },
                        onOpenBudgets = { navController.navigate(Budgets) }
                    )
                }
            }

            // 8. Smart Financial Insights Card
            if (choices.shows(HomeCard.INSIGHTS)) {
                item(key = "financial-insights-card") {
                    FinancialInsightsCard(
                        totalIncome = monthSummary.monthIncome,
                        totalExpense = monthSummary.monthExpense,
                        recurringExpense = monthSummary.monthRecurringExpense,
                        totalWallet = monthSummary.walletBalance,
                        carriedForwardBalance = monthSummary.broughtForward,
                        currentAvailableBalance = totalAvailable,
                        periodStartDate = monthSummary.monthBounds?.start,
                        periodEndDate = monthSummary.monthBounds?.end,
                        cycleLabel = monthSummary.monthBounds?.label,
                        calcPrefs = calcPrefs
                    )
                }
            }

            // 8b. Pending Bank SMS Review Inbox
            if (choices.shows(HomeCard.SMS_INBOX) && pendingSmsList.isNotEmpty()) {
                item(key = "pending-sms-review-inbox") {
                    PendingSmsReviewSection(
                        items = pendingSmsList,
                        onConfirm = { viewModel.confirmAndSavePendingSms(it) },
                        onDismiss = { viewModel.dismissPendingSms(it) }
                    )
                }
            }

            // 9. Recent Activity Preview
            if (choices.shows(HomeCard.RECENT_ACTIVITY)) {
                item(key = "recent-activity-preview") {
                    RecentActivityCard(
                        recentTransactions = recentTransactions,
                        categoryMap = categoryMap,
                        onViewAll = {
                            navController.navigate(History) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onTransactionClick = { txn ->
                            detailTarget = txn
                        }
                    )
                }
            }

        }

        var splitsForDetail by remember {
            mutableStateOf<List<com.mousa.mizani.data.database.entities.TransactionSplit>>(emptyList())
        }
        LaunchedEffect(detailTarget) {
            splitsForDetail = detailTarget?.let { viewModel.getSplitsForTransaction(it.id) } ?: emptyList()
        }

        // Transaction Detail Bottom Sheet on click
        detailTarget?.let { txn ->
            TransactionDetailBottomSheet(
                transaction = txn,
                category = categoryMap[txn.categoryId],
                splits = splitsForDetail,
                onReadPrices = { targetTxn ->
                    detailTarget = null
                    navController.navigate(com.mousa.mizani.presentation.navigation.ReceiptPrices(targetTxn.id))
                },
                onDismissRequest = { detailTarget = null },
                onEdit = { targetTxn ->
                    detailTarget = null
                    when (targetTxn.type) {
                        TransactionType.TRANSFER -> navController.navigate(EditTransfer(targetTxn.id))
                        TransactionType.WALLET_MOVE -> navController.navigate(EditWallet(targetTxn.id))
                        else -> navController.navigate(AddTransaction(transactionId = targetTxn.id))
                    }
                },
                onDelete = { targetTxn ->
                    detailTarget = null
                    viewModel.deleteTransaction(targetTxn)
                }
            )
        }
    }
    OverviewGamificationLayer(game, gameUi, gameViewModel, navController, categoryMap)
}

// ==========================================
// Sub-Components
// ==========================================
