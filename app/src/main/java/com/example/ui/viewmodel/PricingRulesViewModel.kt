package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.InventoryRepository
import com.example.core.data.PricingRuleInput
import com.example.core.data.PricingRulesRepository
import com.example.core.data.toProxy
import com.example.core.database.EmployeeEntity
import com.example.core.database.PricingRuleEntity
import com.example.core.database.PricingRuleUsageSummary
import com.example.core.database.ProductEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PricingRulesViewModel(
    private val rulesRepo: PricingRulesRepository,
    invRepo: InventoryRepository,
    private val orgId: String
) : ViewModel() {

    val rules: StateFlow<List<PricingRuleEntity>> = rulesRepo.observeAll(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val usageByRuleId: StateFlow<Map<String, PricingRuleUsageSummary>> = rulesRepo.observeUsageSummaries(orgId)
        .map { list -> list.associateBy { it.ruleId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val products: StateFlow<List<ProductEntity>> = invRepo.observeProducts(orgId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> = products
        .map { list -> list.map { it.categoryName }.filter { it.isNotBlank() }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val brands: StateFlow<List<String>> = products
        .map { list -> list.map { it.brandName }.filter { it.isNotBlank() }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<String>> = products
        .map { list -> com.example.core.domain.ProductTagHelper.collectAllUnique(list.map { it.tags }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun consumeMessage() {
        _message.value = null
    }

    fun saveRule(
        branchId: String,
        actor: EmployeeEntity,
        input: PricingRuleInput,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            rulesRepo.saveRule(orgId, branchId, actor.toProxy(), input)
                .onSuccess {
                    _message.value = if (input.existingId.isNullOrBlank()) {
                        "Created rule '${it.title}'"
                    } else {
                        "Updated rule '${it.title}'"
                    }
                    onSaved()
                }
                .onFailure {
                    _message.value = it.message ?: "Could not save pricing rule."
                }
        }
    }

    fun toggleActive(branchId: String, actor: EmployeeEntity, rule: PricingRuleEntity) {
        viewModelScope.launch {
            val next = !rule.active
            rulesRepo.toggleActive(orgId, branchId, actor.toProxy(), rule.id, next)
                .onSuccess {
                    _message.value = if (next) "Activated '${rule.title}'" else "Paused '${rule.title}'"
                }
                .onFailure {
                    _message.value = it.message ?: "Could not update rule status."
                }
        }
    }

    fun deleteRule(branchId: String, actor: EmployeeEntity, rule: PricingRuleEntity) {
        viewModelScope.launch {
            rulesRepo.deleteRule(orgId, branchId, actor.toProxy(), rule.id)
                .onSuccess { _message.value = "Deleted '${rule.title}'" }
                .onFailure { _message.value = it.message ?: "Could not delete rule." }
        }
    }
}
