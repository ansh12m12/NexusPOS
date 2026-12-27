package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.CustomerRepository
import com.example.core.data.LoyaltyRepository
import com.example.core.data.QrVerificationResult
import com.example.core.data.toProxy
import com.example.core.database.CustomerEntity
import com.example.core.database.CustomerPointsSummary
import com.example.core.database.EmployeeEntity
import com.example.core.database.LoyaltyCardEntity
import com.example.core.database.LoyaltyConfigEntity
import com.example.core.database.LoyaltyLedgerEntity
import com.example.core.database.LoyaltyRewardEntity
import com.example.core.database.LoyaltyTodaySummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LoyaltyViewModel(
    private val loyaltyRepo: LoyaltyRepository,
    private val custRepo: CustomerRepository,
    private val orgId: String
) : ViewModel() {

    val config: StateFlow<LoyaltyConfigEntity?> = loyaltyRepo.observeConfig(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val customers: StateFlow<List<CustomerEntity>> = custRepo.observeCustomers(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cards: StateFlow<List<LoyaltyCardEntity>> = loyaltyRepo.observeCards(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLedger: StateFlow<List<LoyaltyLedgerEntity>> = loyaltyRepo.observeRecentLedger(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customerSummaries: StateFlow<Map<String, CustomerPointsSummary>> = loyaltyRepo.observeCustomerSummaries(orgId)
        .map { list -> list.associateBy { it.customerId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val todaySummary: StateFlow<LoyaltyTodaySummary> = loyaltyRepo.observeTodaySummary(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoyaltyTodaySummary())

    val rewards: StateFlow<List<LoyaltyRewardEntity>> = loyaltyRepo.observeRewards(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            loyaltyRepo.ensureConfig(orgId)
        }
    }

    fun issueOrReissueCard(
        branchId: String,
        actor: EmployeeEntity,
        customer: CustomerEntity,
        reason: String,
        onResult: (Result<LoyaltyCardEntity>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(loyaltyRepo.issueOrReissueCard(orgId, branchId, actor.toProxy(), customer, reason))
        }
    }

    fun revokeCard(
        branchId: String,
        actor: EmployeeEntity,
        cardId: String,
        reason: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(loyaltyRepo.revokeCard(orgId, branchId, actor.toProxy(), cardId, reason))
        }
    }

    fun verifyScannedQr(payload: String, onResult: (QrVerificationResult) -> Unit) {
        viewModelScope.launch {
            onResult(loyaltyRepo.verifyQrOffline(orgId, payload))
        }
    }

    fun adjustPoints(
        branchId: String,
        actor: EmployeeEntity,
        customer: CustomerEntity,
        delta: Int,
        reason: String,
        onResult: (Result<Int>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(loyaltyRepo.adjustPoints(orgId, branchId, actor.toProxy(), customer, delta, reason))
        }
    }

    fun saveConfig(
        branchId: String,
        actor: EmployeeEntity,
        updated: LoyaltyConfigEntity,
        onResult: (Result<LoyaltyConfigEntity>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(loyaltyRepo.saveConfig(orgId, branchId, actor.toProxy(), updated))
        }
    }

    fun saveReward(
        branchId: String,
        actor: EmployeeEntity,
        title: String,
        description: String,
        pointsCost: Int,
        rewardType: String,
        rewardValue: Double,
        onResult: (Result<LoyaltyRewardEntity>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(loyaltyRepo.saveReward(orgId, branchId, actor.toProxy(), null, title, description, pointsCost, rewardType, rewardValue))
        }
    }

    fun toggleReward(id: String, active: Boolean) {
        viewModelScope.launch { loyaltyRepo.toggleReward(id, active) }
    }
}
