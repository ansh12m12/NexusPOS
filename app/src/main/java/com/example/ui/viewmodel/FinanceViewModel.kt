package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.AnalyticsSnapshot
import com.example.core.data.BusinessInsightsSnapshot
import com.example.core.data.FinanceRepository
import com.example.core.data.LiveCashSnapshot
import com.example.core.data.ReportPeriod
import com.example.core.data.toProxy
import com.example.core.database.CashDrawerSessionEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FinanceViewModel(
    private val repo: FinanceRepository,
    private val orgId: String,
    private val branchId: String,
    private val onExpenseRecorded: ((String) -> Unit)? = null,
    private val onExpenseDeleted: ((String) -> Unit)? = null
) : ViewModel() {

    val expenses: StateFlow<List<ExpenseEntity>> = repo.observeExpenses(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayExpensesTotal: StateFlow<Double> = repo.observeTodayExpensesTotal(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val drawerSessions: StateFlow<List<CashDrawerSessionEntity>> = repo.observeDrawerSessions(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val openDrawer: StateFlow<CashDrawerSessionEntity?> = repo.observeOpenDrawer(orgId, branchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _selectedPeriod = MutableStateFlow(ReportPeriod.WEEK)
    val selectedPeriod: StateFlow<ReportPeriod> = _selectedPeriod.asStateFlow()

    private val _analytics = MutableStateFlow<AnalyticsSnapshot?>(null)
    val analytics: StateFlow<AnalyticsSnapshot?> = _analytics.asStateFlow()

    private val _insights = MutableStateFlow<BusinessInsightsSnapshot?>(null)
    val insights: StateFlow<BusinessInsightsSnapshot?> = _insights.asStateFlow()

    private val _liveCash = MutableStateFlow<LiveCashSnapshot?>(null)
    val liveCash: StateFlow<LiveCashSnapshot?> = _liveCash.asStateFlow()

    private var lastBusinessName: String = "My Store"
    private var lastCurrencySymbol: String = "₹"
    private var lastIncludeProfit: Boolean = true

    init {
        refreshAnalytics()
    }

    fun selectPeriod(period: ReportPeriod) {
        _selectedPeriod.value = period
        refreshAnalytics()
        refreshInsights()
    }

    fun refreshAnalytics() {
        viewModelScope.launch {
            _analytics.value = repo.loadAnalytics(orgId, _selectedPeriod.value)
        }
    }

    fun refreshInsights(
        businessName: String = lastBusinessName,
        currencySymbol: String = lastCurrencySymbol,
        includeProfit: Boolean = lastIncludeProfit
    ) {
        lastBusinessName = businessName
        lastCurrencySymbol = currencySymbol
        lastIncludeProfit = includeProfit
        viewModelScope.launch {
            _insights.value = repo.loadInsights(
                orgId = orgId,
                businessName = businessName,
                period = _selectedPeriod.value,
                currencySymbol = currencySymbol,
                includeProfit = includeProfit
            )
        }
    }

    fun refreshLiveCash(session: CashDrawerSessionEntity?) {
        viewModelScope.launch {
            _liveCash.value = session?.let { repo.computeLiveCashSnapshot(it) }
        }
    }

    fun recordExpense(
        actor: EmployeeEntity,
        category: String,
        title: String,
        amount: Double,
        paymentMode: String,
        vendor: String,
        note: String,
        onResult: (Result<ExpenseEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.recordExpense(orgId, branchId, actor.toProxy(), category, title, amount, paymentMode, vendor, "", note)
            if (res.isSuccess) {
                res.getOrNull()?.let { onExpenseRecorded?.invoke(it.id) }
                refreshAnalytics()
                refreshInsights()
                refreshLiveCash(openDrawer.value)
            }
            onResult(res)
        }
    }

    fun deleteExpense(actor: EmployeeEntity, expenseId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = repo.deleteExpense(orgId, branchId, actor.toProxy(), expenseId)
            if (res.isSuccess) {
                onExpenseDeleted?.invoke(expenseId)
                refreshAnalytics()
                refreshInsights()
                refreshLiveCash(openDrawer.value)
            }
            onResult(res)
        }
    }

    fun openDrawer(actor: EmployeeEntity, openingFloat: Double, notes: String, onResult: (Result<CashDrawerSessionEntity>) -> Unit) {
        viewModelScope.launch {
            val res = repo.openCashDrawer(orgId, branchId, actor.toProxy(), openingFloat, notes)
            res.onSuccess { refreshLiveCash(it) }
            onResult(res)
        }
    }

    fun closeDrawer(actor: EmployeeEntity, countedCash: Double, notes: String, onResult: (Result<CashDrawerSessionEntity>) -> Unit) {
        viewModelScope.launch {
            val res = repo.closeCashDrawer(orgId, branchId, actor.toProxy(), countedCash, notes)
            res.onSuccess { _liveCash.value = null }
            onResult(res)
        }
    }

    fun exportCsv(snapshot: AnalyticsSnapshot): String = repo.exportAnalyticsCsv(snapshot)
}
