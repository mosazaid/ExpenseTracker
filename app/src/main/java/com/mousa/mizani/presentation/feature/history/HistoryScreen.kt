package com.mousa.mizani.presentation.feature.history

import com.mousa.mizani.domain.calculator.PeriodBounds
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.presentation.theme.withTabularNums
import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.presentation.common.SwipeableTransactionItem
import com.mousa.mizani.presentation.common.CategoryNames
import com.mousa.mizani.presentation.common.localizedCategoryName
import com.mousa.mizani.presentation.common.TransactionDetailBottomSheet
import com.mousa.mizani.presentation.common.TransactionFilterBottomSheet
import com.mousa.mizani.presentation.navigation.AddTransaction
import com.mousa.mizani.presentation.navigation.EditTransfer
import com.mousa.mizani.presentation.navigation.EditWallet
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.presentation.feature.history.HistoryViewModel
import kotlinx.coroutines.launch
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    navController: NavController,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedPeriod by remember { mutableStateOf(HistoryPeriod.MONTH) }
    var selectedTypeFilter by remember { mutableStateOf(TransactionTypeFilter.ALL) }
    var selectedCategoryFilter by remember { mutableStateOf<Category?>(null) }
    var selectedSubCategoryFilter by remember { mutableStateOf<String?>(null) }
    var excludedCategoryIds by remember { mutableStateOf(setOf<Long>()) }
    var excludedSubCategories by remember { mutableStateOf(setOf<String>()) }
    var selectedMonthFilter by remember { mutableStateOf<HistoryMonthOption?>(null) }
    var monthMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var subCategoryMenuExpanded by remember { mutableStateOf(false) }
    var selectedSortOrder by remember { mutableStateOf(TransactionSortOrder.DESC) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val monthMode by viewModel.monthMode.collectAsState()
    val allCategories by viewModel.allCategories.collectAsState(initial = emptyList())
    val categoryMap = remember(allCategories) { allCategories.associateBy { it.id } }
    val expenseCategories = remember(allCategories) {
        allCategories.filter { it.type == TransactionType.EXPENSE }
    }

    val currentSubCategories by remember(selectedCategoryFilter?.id) {
        val catId = selectedCategoryFilter?.id
        if (catId != null) {
            viewModel.getSubCategories(catId)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsState(initial = emptyList())

    val coroutineScope = rememberCoroutineScope()
    val now = remember { Date() }

    var periodBounds by remember { mutableStateOf<PeriodBounds?>(null) }
    var periodUiState by remember { mutableStateOf(HistoryViewModel.PeriodUiState()) }

    val allTransactions by viewModel.allTransactions.collectAsState(initial = emptyList())
    val splitsMap by viewModel.splitsMap.collectAsState()

    val availableSubCategoryNames = remember(allTransactions, splitsMap) {
        val names = mutableSetOf<String>()
        allTransactions.forEach { txn ->
            txn.subDescription?.trim()?.takeIf { it.isNotBlank() }?.let { names.add(it) }
            splitsMap[txn.id]?.forEach { split ->
                split.subCategoryName?.trim()?.takeIf { it.isNotBlank() }?.let { names.add(it) }
            }
        }
        names.toList().sorted()
    }

    LaunchedEffect(selectedPeriod, monthMode) {
        periodBounds = viewModel.getPeriodBounds(selectedPeriod, monthMode, now)
        if (selectedPeriod != HistoryPeriod.YEAR) {
            selectedMonthFilter = null
        }
    }

    val startDate = periodBounds?.start
    val endDate = periodBounds?.end

    var salaryWalletYearSummary by remember {
        mutableStateOf<List<com.mousa.mizani.domain.calculator.SalaryWalletPeriodSummary>>(emptyList())
    }

    LaunchedEffect(monthMode, allTransactions) {
        if (monthMode == MonthMode.SALARY) {
            val year = Calendar.getInstance().get(Calendar.YEAR)
            salaryWalletYearSummary = viewModel.buildSalaryWalletYearSummary(year)
        } else {
            salaryWalletYearSummary = emptyList()
        }
    }

    val monthOptions = remember(selectedPeriod, startDate, monthMode, salaryWalletYearSummary) {
        if (selectedPeriod == HistoryPeriod.YEAR && startDate != null) {
            HistoryGrouping.buildMonthOptionsForYear(startDate, monthMode, salaryWalletYearSummary)
        } else {
            emptyList()
        }
    }

    val transactions by produceState<List<Transaction>>(
        initialValue = emptyList(),
        startDate,
        endDate
    ) {
        if (startDate == null || endDate == null) {
            value = emptyList()
            return@produceState
        }
        viewModel.getTransactionsBetweenDates(startDate, endDate).collect { value = it }
    }

    val currentPeriodTransactions = remember(transactions, selectedPeriod, selectedMonthFilter) {
        if (selectedPeriod == HistoryPeriod.YEAR && selectedMonthFilter != null) {
            val s = selectedMonthFilter!!.start.time
            val e = selectedMonthFilter!!.end.time
            transactions.filter { it.date.time in s..e }
        } else {
            transactions
        }
    }

    LaunchedEffect(startDate, endDate, allCategories, selectedPeriod, selectedMonthFilter) {
        if (allCategories.isNotEmpty() && startDate != null && endDate != null) {
            val effStart = if (selectedPeriod == HistoryPeriod.YEAR && selectedMonthFilter != null) selectedMonthFilter!!.start else startDate
            val effEnd = if (selectedPeriod == HistoryPeriod.YEAR && selectedMonthFilter != null) selectedMonthFilter!!.end else endDate
            periodUiState = viewModel.buildPeriodUiState(
                categories = allCategories,
                expenseCategoryIds = expenseCategories.map { it.id },
                startDate = effStart,
                endDate = effEnd
            )
        }
    }

    val reimbursedExpenseIds = remember(currentPeriodTransactions) {
        currentPeriodTransactions.mapNotNull { it.linkedExpenseId }.toSet()
    }

    val linkedExpenseDescriptions = remember(currentPeriodTransactions) {
        val expenseById = currentPeriodTransactions.filter { it.type == TransactionType.EXPENSE }
            .associateBy { it.id }
        currentPeriodTransactions.filter { it.linkedExpenseId != null }.associate { txn ->
            txn.id to expenseById[txn.linkedExpenseId]?.description.orEmpty()
        }
    }

    val subCategorySpendMap = remember(currentPeriodTransactions, selectedCategoryFilter, splitsMap) {
        val catId = selectedCategoryFilter?.id ?: return@remember emptyMap<String, Double>()
        val catExpenses = currentPeriodTransactions.filter { it.categoryId == catId && it.type == TransactionType.EXPENSE }
        val map = mutableMapOf<String, Double>()
        var otherSum = 0.0

        for (txn in catExpenses) {
            val splits = splitsMap[txn.id].orEmpty()
            if (splits.isNotEmpty()) {
                for (split in splits) {
                    val name = split.subCategoryName?.trim()
                    if (!name.isNullOrBlank() && !name.equals(HistoryGrouping.SUBCATEGORY_OTHER, ignoreCase = true)) {
                        val key = name.lowercase()
                        map[key] = (map[key] ?: 0.0) + split.amount
                    } else {
                        otherSum += split.amount
                    }
                }
            } else {
                val subDesc = txn.subDescription?.trim()
                if (!subDesc.isNullOrBlank() && !subDesc.equals(HistoryGrouping.SUBCATEGORY_OTHER, ignoreCase = true)) {
                    val key = subDesc.lowercase()
                    map[key] = (map[key] ?: 0.0) + txn.amount
                } else {
                    otherSum += txn.amount
                }
            }
        }
        map[HistoryGrouping.SUBCATEGORY_OTHER.lowercase()] = otherSum
        map
    }

    val filteredTransactions = remember(transactions, searchQuery, categoryMap, splitsMap) {
        if (searchQuery.isBlank()) {
            transactions
        } else {
            val q = searchQuery.trim().lowercase()
            transactions.filter { txn ->
                val splits = splitsMap[txn.id].orEmpty()
                txn.description.lowercase().contains(q) ||
                CategoryNames.matches(context, txn.subDescription, q) ||
                CategoryNames.matches(context, categoryMap[txn.categoryId]?.name, q) ||
                txn.amount.toString().contains(q) ||
                splits.any {
                    CategoryNames.matches(context, it.subCategoryName, q) ||
                    it.note?.lowercase()?.contains(q) == true ||
                    it.debtPersonName?.lowercase()?.contains(q) == true
                }
            }
        }
    }

    val sections = remember(
        filteredTransactions,
        selectedPeriod,
        selectedTypeFilter,
        selectedCategoryFilter,
        selectedSubCategoryFilter,
        selectedMonthFilter,
        selectedSortOrder,
        periodBounds,
        reimbursedExpenseIds,
        monthMode,
        salaryWalletYearSummary,
        splitsMap,
        excludedCategoryIds,
        excludedSubCategories
    ) {
        HistoryGrouping.group(
            transactions = filteredTransactions,
            period = selectedPeriod,
            typeFilter = selectedTypeFilter,
            categoryIdFilter = selectedCategoryFilter?.id,
            subCategoryFilter = selectedSubCategoryFilter,
            sortOrder = selectedSortOrder,
            reimbursedExpenseIds = reimbursedExpenseIds,
            monthMode = monthMode,
            salaryPeriods = salaryWalletYearSummary,
            splitsMap = splitsMap,
            monthOptionFilter = selectedMonthFilter,
            excludedCategoryIds = excludedCategoryIds,
            excludedSubCategories = excludedSubCategories
        )
    }

    var expandedSections by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(sections) {
        expandedSections = sections.map { it.key }.toSet()
    }

    var deleteTarget by remember { mutableStateOf<Transaction?>(null) }
    var detailTarget by remember { mutableStateOf<Transaction?>(null) }
    var blockedActionMessage by remember { mutableStateOf<Int?>(null) }

    if (showFilterSheet) {
        TransactionFilterBottomSheet(
            selectedType = selectedTypeFilter,
            selectedPeriod = selectedPeriod,
            selectedSortOrder = selectedSortOrder,
            monthOptions = monthOptions,
            selectedMonth = selectedMonthFilter,
            categories = expenseCategories,
            excludedCategoryIds = excludedCategoryIds,
            availableSubCategories = availableSubCategoryNames,
            excludedSubCategories = excludedSubCategories,
            onTypeSelected = { selectedTypeFilter = it },
            onPeriodSelected = {
                selectedPeriod = it
                selectedCategoryFilter = null
                selectedSubCategoryFilter = null
                selectedMonthFilter = null
            },
            onSortOrderSelected = { selectedSortOrder = it },
            onMonthSelected = { selectedMonthFilter = it },
            onToggleExcludedCategory = { catId ->
                excludedCategoryIds = if (catId in excludedCategoryIds) {
                    excludedCategoryIds - catId
                } else {
                    excludedCategoryIds + catId
                }
            },
            onToggleExcludedSubCategory = { subName ->
                excludedSubCategories = if (subName in excludedSubCategories) {
                    excludedSubCategories - subName
                } else {
                    excludedSubCategories + subName
                }
            },
            onClearAllExclusions = {
                excludedCategoryIds = emptySet()
                excludedSubCategories = emptySet()
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    blockedActionMessage?.let { blockedMessageRes ->
        AlertDialog(
            onDismissRequest = { blockedActionMessage = null },
            title = { Text(stringResource(R.string.closed_salary_month)) },
            text = { Text(stringResource(blockedMessageRes)) },
            confirmButton = {
                TextButton(onClick = { blockedActionMessage = null }) { Text(stringResource(R.string.ok)) }
            }
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_transaction)) },
            text = { Text(stringResource(R.string.delete_transaction_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget?.let { viewModel.deleteTransaction(it) }
                    deleteTarget = null
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    var splitsForDetail by remember {
        mutableStateOf<List<com.mousa.mizani.data.database.entities.TransactionSplit>>(emptyList())
    }
    LaunchedEffect(detailTarget) {
        splitsForDetail = detailTarget?.let { viewModel.getSplitsForTransaction(it.id) } ?: emptyList()
    }

    if (detailTarget != null) {
        val target = detailTarget!!
        TransactionDetailBottomSheet(
            transaction = target,
            category = categoryMap[target.categoryId],
            splits = splitsForDetail,
            onDismissRequest = { detailTarget = null },
            onEdit = { transaction ->
                coroutineScope.launch {
                    when (transaction.type) {
                        TransactionType.TRANSFER -> {
                            navController.navigate(EditTransfer(transaction.id))
                        }
                        TransactionType.WALLET_MOVE -> {
                            if (viewModel.canModifyTransaction(transaction)) {
                                navController.navigate(EditWallet(transaction.id))
                            } else {
                                blockedActionMessage =
                                    R.string.txui_wallet_readonly
                            }
                        }
                        else -> {
                            navController.navigate(AddTransaction(transactionId = transaction.id))
                        }
                    }
                }
            },
            onDelete = { transaction ->
                coroutineScope.launch {
                    if (viewModel.canModifyTransaction(transaction)) {
                        deleteTarget = transaction
                    } else {
                        blockedActionMessage =
                            R.string.txui_wallet_no_delete
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            com.mousa.mizani.presentation.common.AppTopBar(
                title = stringResource(R.string.history_title),
                navController = navController
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp)
        ) {

        // ── 1. Period from to at the top
        item(key = "period-range") {
            if (startDate != null && endDate != null) {
                val effStart = if (selectedPeriod == HistoryPeriod.YEAR && selectedMonthFilter != null) selectedMonthFilter!!.start else startDate
                val effEnd = if (selectedPeriod == HistoryPeriod.YEAR && selectedMonthFilter != null) selectedMonthFilter!!.end else endDate
                val periodBadgeText = if (selectedPeriod == HistoryPeriod.YEAR && selectedMonthFilter != null) {
                    "${selectedPeriod.localizedLabel()} • ${selectedMonthFilter?.label.orEmpty()}"
                } else {
                    selectedPeriod.localizedLabel()
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.txui_from_to,
                                DateUtils.formatDate(effStart),
                                DateUtils.formatDate(effEnd)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = periodBadgeText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // ── Search Bar
        item(key = "search-bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        stringResource(R.string.search_transactions_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.txui_search),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.txui_clear),
                                tint = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            )
        }

        // ── Active Exclusions Banner
        if (excludedCategoryIds.isNotEmpty() || excludedSubCategories.isNotEmpty()) {
            item(key = "active-exclusions-banner") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.txui_active_exclusions,
                                        excludedCategoryIds.size + excludedSubCategories.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            TextButton(
                                onClick = {
                                    excludedCategoryIds = emptySet()
                                    excludedSubCategories = emptySet()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(stringResource(R.string.txui_clear_all), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            excludedCategoryIds.forEach { id ->
                                val cat = categoryMap[id]
                                InputChip(
                                    selected = true,
                                    onClick = { excludedCategoryIds = excludedCategoryIds - id },
                                    label = { Text("${cat?.icon ?: "🚫"} ${cat?.let { localizedCategoryName(it.name) } ?: stringResource(R.string.category)}") },
                                    trailingIcon = {
                                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.txui_remove), modifier = Modifier.size(14.dp))
                                    }
                                )
                            }
                            excludedSubCategories.forEach { sub ->
                                InputChip(
                                    selected = true,
                                    onClick = { excludedSubCategories = excludedSubCategories - sub },
                                    label = { Text("🚫 ${localizedCategoryName(sub)}") },
                                    trailingIcon = {
                                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.txui_remove), modifier = Modifier.size(14.dp))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── 2. Compact toggle for Salary/Calendar month + Filter icon button
        item(key = "month-toggle-filter") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            if (monthMode == MonthMode.SALARY) R.string.txui_salary_month else R.string.txui_calendar_month
                        ),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        stringResource(
                            if (monthMode == MonthMode.SALARY) R.string.txui_tracking_salary else R.string.txui_tracking_calendar
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Switch(
                        checked = monthMode == MonthMode.SALARY,
                        onCheckedChange = { checked ->
                            viewModel.setMonthMode(
                                if (checked) MonthMode.SALARY else MonthMode.CALENDAR
                            )
                        },
                        modifier = Modifier.scale(0.85f)
                    )
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = stringResource(R.string.txui_filters),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // ── 2.5 Month dropdown filter (Visible when Year period is selected)
        if (selectedPeriod == HistoryPeriod.YEAR && monthOptions.isNotEmpty()) {
            item(key = "year-month-filter") {
                ExposedDropdownMenuBox(
                    expanded = monthMenuExpanded,
                    onExpandedChange = { monthMenuExpanded = !monthMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedMonthFilter?.label ?: stringResource(R.string.all_months),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.filter_by_month)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selectedMonthFilter != null) {
                                    IconButton(
                                        onClick = { selectedMonthFilter = null },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.txui_clear_month_filter),
                                            tint = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthMenuExpanded)
                            }
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = monthMenuExpanded,
                        onDismissRequest = { monthMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.all_months) + (periodBounds?.label?.let { " ($it)" } ?: ""),
                                    fontWeight = if (selectedMonthFilter == null) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                selectedMonthFilter = null
                                monthMenuExpanded = false
                            }
                        )
                        monthOptions.forEach { option ->
                            val isSelected = selectedMonthFilter?.id == option.id
                            val monthSpend = transactions.filter {
                                it.type == TransactionType.EXPENSE &&
                                    it.accountType != AccountType.WALLET &&
                                    it.accountType != AccountType.DEPOSIT &&
                                    !it.excludeFromMonthExpenses &&
                                    it.date.time in option.start.time..option.end.time
                            }.sumOf { it.amount }

                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = option.label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (monthSpend > 0.0) {
                                            Text(
                                                text = CurrencyUtils.formatCurrency(monthSpend),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    selectedMonthFilter = option
                                    monthMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // ── 3. Category dropdown filter
        if (expenseCategories.isNotEmpty()) {
            item(key = "category-filter") {
                ExposedDropdownMenuBox(
                    expanded = categoryMenuExpanded,
                    onExpandedChange = { categoryMenuExpanded = !categoryMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedCategoryFilter?.let {
                            "${it.icon} ${CategoryNames.localize(context, it.name)}"
                        } ?: stringResource(R.string.all_categories),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.category)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.all_categories)) },
                            onClick = {
                                selectedCategoryFilter = null
                                selectedSubCategoryFilter = null
                                categoryMenuExpanded = false
                            }
                        )
                        expenseCategories.forEach { category ->
                            val total = periodUiState.categoryTotals[category.id] ?: 0.0
                            val progress = periodUiState.budgetProgress[category.id]
                            DropdownMenuItem(
                                text = {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            "${category.icon} ${localizedCategoryName(category.name)} — " +
                                                CurrencyUtils.formatCurrency(total)
                                        )
                                        progress?.let { p ->
                                            Spacer(modifier = Modifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = { p.percent.coerceAtMost(1f) },
                                                modifier = Modifier.fillMaxWidth(),
                                                color = when {
                                                    p.isOverBudget -> MaterialTheme.colorScheme.error
                                                    p.isNearLimit -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.primary
                                                }
                                            )
                                            Text(
                                                "${CurrencyUtils.formatCurrency(p.spent)} / " +
                                                    CurrencyUtils.formatCurrency(p.limit),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    selectedCategoryFilter = category
                                    selectedSubCategoryFilter = null
                                    categoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // ── 3.1 Subcategory dropdown filter (when selected category has subcategories)
            if (selectedCategoryFilter != null && currentSubCategories.isNotEmpty()) {
                item(key = "subcategory-filter") {
                    ExposedDropdownMenuBox(
                        expanded = subCategoryMenuExpanded,
                        onExpandedChange = { subCategoryMenuExpanded = !subCategoryMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedSubCategoryFilter?.let { localizedCategoryName(it) } ?: stringResource(R.string.history_all_subcategories),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.history_subcategory)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = subCategoryMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = subCategoryMenuExpanded,
                            onDismissRequest = { subCategoryMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.history_all_subcategories)) },
                                onClick = {
                                    selectedSubCategoryFilter = null
                                    subCategoryMenuExpanded = false
                                }
                            )
                            currentSubCategories.forEach { subCat ->
                                val subTotal = subCategorySpendMap[subCat.name.trim().lowercase()] ?: 0.0
                                DropdownMenuItem(
                                    text = {
                                        Text("${localizedCategoryName(subCat.name)} — ${CurrencyUtils.formatCurrency(subTotal)}")
                                    },
                                    onClick = {
                                        selectedSubCategoryFilter = subCat.name
                                        subCategoryMenuExpanded = false
                                    }
                                )
                            }
                            val otherTotal = subCategorySpendMap[HistoryGrouping.SUBCATEGORY_OTHER.lowercase()] ?: 0.0
                            DropdownMenuItem(
                                text = {
                                    Text("${stringResource(R.string.cat_other)} — ${CurrencyUtils.formatCurrency(otherTotal)}")
                                },
                                onClick = {
                                    selectedSubCategoryFilter = HistoryGrouping.SUBCATEGORY_OTHER
                                    subCategoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Active filters indication
        item(key = "active-filters") {
            ActiveFiltersLine(
                typeFilter = selectedTypeFilter,
                categoryFilter = selectedCategoryFilter,
                subCategoryFilter = selectedSubCategoryFilter,
                monthFilter = selectedMonthFilter?.label,
                sortOrder = selectedSortOrder
            )
        }

        // ── Transactions list
        if (sections.isEmpty()) {
            item(key = "empty-transactions") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.no_transactions),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.empty_transactions_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { navController.navigate(AddTransaction()) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.add_new_transaction),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        } else {
            sections.forEach { section ->
                val isExpanded = section.key in expandedSections
                item(key = "section-header-${section.key}") {
                    HistorySectionHeader(
                        title = section.title,
                        expenseTotal = section.expenseTotal,
                        transactionCount = section.transactions.size,
                        isExpanded = isExpanded,
                        onToggle = {
                            expandedSections = if (isExpanded) {
                                expandedSections - section.key
                            } else {
                                expandedSections + section.key
                            }
                        }
                    )
                }
                if (isExpanded) {
                    items(section.transactions, key = { it.id }) { txn ->
                        SwipeableTransactionItem(
                            transaction = txn,
                            category = categoryMap[txn.categoryId],
                            onClick = { detailTarget = it },
                            onDelete = {
                                coroutineScope.launch {
                                    if (viewModel.canModifyTransaction(it)) {
                                        deleteTarget = it
                                    } else {
                                        blockedActionMessage =
                                            R.string.txui_wallet_no_delete
                                    }
                                }
                            },
                            onEdit = { transaction ->
                                coroutineScope.launch {
                                    when (transaction.type) {
                                        TransactionType.TRANSFER -> {
                                            navController.navigate(
                                                EditTransfer(transaction.id)
                                            )
                                        }
                                        TransactionType.WALLET_MOVE -> {
                                            if (viewModel.canModifyTransaction(transaction)) {
                                                navController.navigate(
                                                    EditWallet(transaction.id)
                                                )
                                            } else {
                                                blockedActionMessage =
                                                    R.string.txui_wallet_readonly
                                            }
                                        }
                                        else -> {
                                            navController.navigate(
                                                AddTransaction(
                                                    transactionId = transaction.id
                                                )
                                            )
                                        }
                                    }
                                }
                            },
                            isReimbursed = txn.id in reimbursedExpenseIds,
                            isOwed = txn.type == TransactionType.EXPENSE &&
                                txn.awaitingReimbursement &&
                                txn.id !in reimbursedExpenseIds,
                            linkedExpenseDescription = linkedExpenseDescriptions[txn.id],
                            splits = splitsMap[txn.id].orEmpty()
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
private fun ActiveFiltersLine(
    typeFilter: TransactionTypeFilter,
    categoryFilter: Category?,
    subCategoryFilter: String? = null,
    monthFilter: String? = null,
    sortOrder: TransactionSortOrder = TransactionSortOrder.DESC
) {
    val parts = buildList {
        monthFilter?.let { add(stringResource(R.string.txui_month_filter_part, it)) }
        if (typeFilter != TransactionTypeFilter.ALL) add(stringResource(typeFilter.labelRes))
        categoryFilter?.let { add("${it.icon} ${localizedCategoryName(it.name)}") }
        subCategoryFilter?.let { add(localizedCategoryName(it)) }
        if (sortOrder == TransactionSortOrder.ASC) add(stringResource(sortOrder.labelRes))
    }
    if (parts.isEmpty()) return
    Text(
        text = stringResource(R.string.filter_active, parts.joinToString(" · ")),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline
    )
}

@Composable
private fun HistorySectionHeader(
    title: String,
    expenseTotal: Double,
    transactionCount: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(28.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "$transactionCount",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall.withTabularNums(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (expenseTotal > 0.0) {
                    Text(
                        CurrencyUtils.formatCurrency(expenseTotal),
                        style = MaterialTheme.typography.labelLarge.withTabularNums(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Icon(
                    imageVector = if (isExpanded) androidx.compose.material.icons.Icons.Default.ExpandLess
                    else androidx.compose.material.icons.Icons.Default.ExpandMore,
                    contentDescription = stringResource(if (isExpanded) R.string.txui_collapse else R.string.txui_expand),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
