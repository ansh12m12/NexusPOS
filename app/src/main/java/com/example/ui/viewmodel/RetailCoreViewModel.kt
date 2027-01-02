package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.AutomationSettings
import com.example.core.config.BusinessPreset
import com.example.core.config.FeatureFlags
import com.example.core.data.BusinessSetupInput
import com.example.core.data.ConnectivityMonitor
import com.example.core.data.RetailCoreRepository
import com.example.core.data.isLocalOnlyOwner
import com.example.core.database.AuditLogEntity
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.ThemePalette
import com.example.core.datastore.UserPrefs
import com.example.core.security.EmployeeRole
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SessionEvent {
    data class Message(val text: String, val isError: Boolean = false) : SessionEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class RetailCoreViewModel(
    private val repository: RetailCoreRepository,
    private val preferences: AppPreferences,
    connectivityMonitor: ConnectivityMonitor,
    val ownerUid: String
) : ViewModel() {

    val isLocalOnly: Boolean get() = isLocalOnlyOwner(ownerUid)

    val cloudProviderName: String get() = if (isLocalOnly) "Local Storage Only" else repository.cloudProviderName

    val userPrefs: StateFlow<UserPrefs> = preferences.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UserPrefs()
    )

    val isOnline: StateFlow<Boolean> = connectivityMonitor.isOnline.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = false
    )

    val organisations: StateFlow<List<OrganisationEntity>> = repository.observeOrganisations(ownerUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val preferredOrgId: StateFlow<String> = repository.observeActiveOrgId(ownerUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ""
        )

    val organisation: StateFlow<OrganisationEntity?> = combine(organisations, preferredOrgId) { list, activeId ->
        list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null
    )

    private val _orgLoaded = MutableStateFlow(false)
    val orgLoaded: StateFlow<Boolean> = _orgLoaded.asStateFlow()

    private val _settingsLoadedOrgId = MutableStateFlow<String?>(null)
    val settingsLoaded: StateFlow<Boolean> = combine(organisation, _settingsLoadedOrgId) { org, loadedId ->
        if (!_orgLoaded.value) false
        else if (org == null) true
        else loadedId == org.id
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _employeesLoadedOrgId = MutableStateFlow<String?>(null)
    val employeesLoaded: StateFlow<Boolean> = combine(organisation, _employeesLoadedOrgId) { org, loadedId ->
        if (!_orgLoaded.value) false
        else if (org == null) true
        else loadedId == org.id
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            repository.observeOrganisations(ownerUid).collect { list ->
                _orgLoaded.value = true
                if (list.isEmpty()) {
                    _settingsLoadedOrgId.value = null
                    _employeesLoadedOrgId.value = null
                }
            }
        }
        viewModelScope.launch {
            organisation
                .flatMapLatest { org ->
                    if (org == null) flowOf(null) else repository.observeSettings(org.id).map { org.id }
                }
                .collect { loadedId ->
                    if (loadedId != null) {
                        _settingsLoadedOrgId.value = loadedId
                    }
                }
        }
        viewModelScope.launch {
            organisation
                .flatMapLatest { org ->
                    if (org == null) flowOf(null) else repository.observeEmployees(org.id).map { org.id }
                }
                .collect { loadedId ->
                    if (loadedId != null) {
                        _employeesLoadedOrgId.value = loadedId
                    }
                }
        }
    }

    val branches: StateFlow<List<BranchEntity>> = organisation
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList()) else repository.observeBranches(org.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val employees: StateFlow<List<EmployeeEntity>> = organisation
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList()) else repository.observeEmployees(org.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = organisation
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList()) else repository.observeAuditLogs(org.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncCount: StateFlow<Int> = organisation
        .flatMapLatest { org ->
            if (org == null) flowOf(0) else repository.observePendingSyncCount(org.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val featureFlags: StateFlow<FeatureFlags> = organisation
        .flatMapLatest { org ->
            if (org == null) {
                flowOf(FeatureFlags())
            } else {
                combine(repository.observeSettings(org.id), flowOf(org.pharmacyMode)) { settings, pharm ->
                    FeatureFlags.fromSettings(settings, fallbackPharmacy = pharm)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FeatureFlags())

    val automationSettings: StateFlow<AutomationSettings> = organisation
        .flatMapLatest { org ->
            if (org == null) {
                flowOf(AutomationSettings())
            } else {
                repository.observeSettings(org.id).map { settings ->
                    AutomationSettings.fromSettings(settings)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AutomationSettings())

    private val _activeEmployee = MutableStateFlow<EmployeeEntity?>(null)
    val activeEmployee: StateFlow<EmployeeEntity?> = _activeEmployee.asStateFlow()

    init {
        viewModelScope.launch {
            combine(settingsLoaded, employeesLoaded, featureFlags, employees, _activeEmployee) { sLoaded, eLoaded, flags, staffList, active ->
                if (sLoaded && eLoaded && !flags.pinLockEnabled && active == null && staffList.isNotEmpty()) {
                    staffList.firstOrNull { it.active && EmployeeRole.fromRaw(it.role) == EmployeeRole.OWNER }
                        ?: staffList.firstOrNull { it.active }
                } else {
                    null
                }
            }.collect { autoStaff ->
                if (autoStaff != null && _activeEmployee.value == null) {
                    _activeEmployee.value = autoStaff
                }
            }
        }
    }

    val activeBranch: StateFlow<BranchEntity?> = combine(branches, userPrefs) { list, prefs ->
        list.firstOrNull { it.id == prefs.activeBranchId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _feedback = MutableStateFlow<SessionEvent.Message?>(null)
    val feedback: StateFlow<SessionEvent.Message?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearPinError() {
        _pinError.value = null
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferences.setOnboardingCompleted(true) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setThemePalette(palette: ThemePalette) {
        viewModelScope.launch { preferences.setThemePalette(palette) }
    }

    fun setUiStylePreset(style: com.example.core.datastore.UiStylePreset) {
        viewModelScope.launch { preferences.setUiStylePreset(style) }
    }

    fun setOledTrueBlack(enabled: Boolean) {
        viewModelScope.launch { preferences.setOledTrueBlack(enabled) }
    }

    fun setScanBeepEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setScanBeepEnabled(enabled) }
    }

    fun setThermalPaperWidthChars(widthChars: Int) {
        viewModelScope.launch { preferences.setThermalPaperWidthChars(widthChars) }
    }

    fun setDockItems(items: List<String>) {
        viewModelScope.launch { preferences.setDockItems(items) }
    }

    fun resetDockItems() {
        viewModelScope.launch { preferences.resetDockItems() }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setLanguage(language) }
    }

    fun toggleDashboardWidget(key: String, visible: Boolean) {
        viewModelScope.launch { preferences.toggleDashboardWidget(key, visible) }
    }

    fun dismissHint(hintKey: String) {
        viewModelScope.launch { preferences.dismissHint(hintKey) }
    }

    fun saveFeatureFlags(flags: FeatureFlags) {
        val org = organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: return
        viewModelScope.launch {
            val res = repository.saveFeatureFlags(org, branchId, actor, flags)
            res.onSuccess {
                _feedback.value = SessionEvent.Message("Modules updated.")
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Unable to update modules", isError = true)
            }
        }
    }

    fun applyBusinessPreset(preset: BusinessPreset) {
        val currentPinLock = featureFlags.value.pinLockEnabled
        saveFeatureFlags(FeatureFlags.forPreset(preset).copy(pinLockEnabled = currentPinLock))
    }

    fun setPinLockEnabled(enabled: Boolean) {
        val org = organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: return
        if (enabled && actor.pinHash.isBlank()) {
            _feedback.value = SessionEvent.Message("Create a 4–6 digit PIN first to enable app lock.", isError = true)
            return
        }
        val updated = featureFlags.value.copy(pinLockEnabled = enabled)
        viewModelScope.launch {
            val res = repository.saveFeatureFlags(org, branchId, actor, updated)
            res.onSuccess {
                _feedback.value = SessionEvent.Message(
                    if (enabled) "App lock turned on."
                    else "App lock turned off. App will open directly without asking for a PIN."
                )
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Unable to update app lock setting", isError = true)
            }
        }
    }

    fun updateOwnerPin(newPin: String, enableLockAfterSave: Boolean = false, onSaved: () -> Unit = {}) {
        val org = organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: return
        viewModelScope.launch {
            val res = repository.updateEmployeePin(org, branchId, actor, actor, newPin)
            res.onSuccess { updatedEmp ->
                _activeEmployee.value = updatedEmp
                if (enableLockAfterSave) {
                    val flagRes = repository.saveFeatureFlags(
                        org,
                        branchId,
                        updatedEmp,
                        featureFlags.value.copy(pinLockEnabled = true)
                    )
                    flagRes.onSuccess {
                        _feedback.value = SessionEvent.Message("App lock PIN saved and enabled.")
                        onSaved()
                    }.onFailure { err ->
                        _feedback.value = SessionEvent.Message(err.message ?: "PIN saved, but could not enable lock.", isError = true)
                    }
                } else {
                    _feedback.value = SessionEvent.Message("App lock PIN updated.")
                    onSaved()
                }
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Unable to update PIN", isError = true)
            }
        }
    }

    fun saveAutomationSettings(settings: AutomationSettings, onSaved: () -> Unit = {}) {
        val org = organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: return
        viewModelScope.launch {
            val res = repository.saveAutomationSettings(org, branchId, actor, settings)
            res.onSuccess {
                _feedback.value = SessionEvent.Message("Payment & automation settings saved.")
                onSaved()
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Unable to save automation settings", isError = true)
            }
        }
    }

    fun completeBusinessSetup(
        businessName: String,
        businessType: String,
        branchName: String,
        branchCode: String,
        currencyCode: String,
        taxScheme: String,
        gstin: String,
        phone: String,
        address: String,
        ownerName: String,
        ownerPin: String,
        enablePinLock: Boolean = false,
        onCreated: () -> Unit = {}
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = repository.completeBusinessSetup(
                BusinessSetupInput(
                    ownerUid = ownerUid,
                    businessName = businessName,
                    businessType = businessType,
                    branchName = branchName,
                    branchCode = branchCode,
                    currencyCode = currencyCode,
                    taxScheme = taxScheme,
                    gstin = gstin,
                    phone = phone,
                    address = address,
                    ownerName = ownerName,
                    ownerPin = ownerPin,
                    defaultLanguage = userPrefs.value.language.code,
                    enablePinLock = enablePinLock
                )
            )
            _busy.value = false
            result.onSuccess { setup ->
                _activeEmployee.value = setup.ownerEmployee
                val syncNote = when {
                    isLocalOnly -> "Store saved locally on this device."
                    setup.cloudSynced -> "Store saved locally and synced to cloud."
                    else -> "Store saved offline. Will sync when online."
                }
                _feedback.value = SessionEvent.Message(syncNote)
                onCreated()
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Setup failed", isError = true)
            }
        }
    }

    fun unlockWithPin(employee: EmployeeEntity, pin: String) {
        viewModelScope.launch {
            val ok = repository.verifyEmployeePin(employee, pin)
            if (ok) {
                _pinError.value = null
                _activeEmployee.value = employee
                val orgId = organisation.value?.id
                val branchId = activeBranch.value?.id
                if (!orgId.isNullOrBlank() && !branchId.isNullOrBlank()) {
                    repository.logAuditEvent(
                        orgId = orgId,
                        branchId = branchId,
                        actor = employee,
                        action = "STAFF_LOGIN",
                        entityType = "EMPLOYEE",
                        entityId = employee.id,
                        details = "${employee.displayName} (${EmployeeRole.fromRaw(employee.role).label}) unlocked counter"
                    )
                }
            } else {
                _pinError.value = "Incorrect PIN. Please try again."
            }
        }
    }

    fun lockCounter() {
        if (!featureFlags.value.pinLockEnabled) {
            _feedback.value = SessionEvent.Message("PIN lock is turned off. Enable it in Settings to lock the counter.")
            return
        }
        val emp = _activeEmployee.value
        val orgId = organisation.value?.id
        val branchId = activeBranch.value?.id
        _activeEmployee.value = null
        if (emp != null && !orgId.isNullOrBlank() && !branchId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.logAuditEvent(
                    orgId = orgId,
                    branchId = branchId,
                    actor = emp,
                    action = "STAFF_LOCK",
                    entityType = "EMPLOYEE",
                    entityId = emp.id,
                    details = "${emp.displayName} locked counter session"
                )
            }
        }
    }

    fun switchBusiness(orgId: String, onSwitched: () -> Unit = {}) {
        if (orgId.isBlank() || orgId == organisation.value?.id) return
        viewModelScope.launch {
            _activeEmployee.value = null
            repository.switchActiveBusiness(ownerUid, orgId)
            val targetName = organisations.value.firstOrNull { it.id == orgId }?.businessName ?: "business"
            _feedback.value = SessionEvent.Message("Switched to $targetName")
            onSwitched()
        }
    }

    fun deleteBusiness(
        targetOrg: OrganisationEntity,
        onComplete: (nextOrgId: String) -> Unit = {}
    ) {
        val actor = _activeEmployee.value ?: return
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.deleteBusiness(targetOrg, actor)
            _busy.value = false
            res.onSuccess { nextOrgId ->
                if (targetOrg.id == organisation.value?.id || nextOrgId.isEmpty()) {
                    _activeEmployee.value = null
                }
                val msg = if (nextOrgId.isNotEmpty()) {
                    "Deleted '${targetOrg.businessName}'. Switched to your next business."
                } else {
                    "Deleted '${targetOrg.businessName}'. Create a new business anytime."
                }
                _feedback.value = SessionEvent.Message(msg)
                onComplete(nextOrgId)
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(
                    err.message ?: "Unable to delete business",
                    isError = true
                )
            }
        }
    }

    fun saveBusinessSettings(
        businessName: String,
        gstin: String,
        phone: String,
        address: String,
        taxScheme: String,
        currencyCode: String,
        pharmacyMode: Boolean,
        language: AppLanguage,
        businessType: String = organisation.value?.businessType ?: "GENERAL",
        targetOrg: OrganisationEntity? = null
    ) {
        val org = targetOrg ?: organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: org.id
        viewModelScope.launch {
            _busy.value = true
            if (targetOrg == null || targetOrg.id == organisation.value?.id) {
                preferences.setLanguage(language)
            }
            val result = repository.updateBusinessSettings(
                org = org,
                actor = actor,
                branchId = branchId,
                businessName = businessName,
                gstin = gstin,
                phone = phone,
                address = address,
                taxScheme = taxScheme,
                currencyCode = currencyCode,
                pharmacyMode = pharmacyMode,
                languageCode = language.code,
                businessType = businessType
            )
            _busy.value = false
            result.onSuccess {
                _feedback.value = SessionEvent.Message("Business updated and saved")
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Unable to save settings", isError = true)
            }
        }
    }

    fun addEmployee(name: String, role: EmployeeRole, phone: String, pin: String) {
        val org = organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.addEmployee(org.id, branchId, actor, name, role, phone, pin)
            _busy.value = false
            res.onSuccess {
                _feedback.value = SessionEvent.Message("Added ${it.displayName} (${role.label})")
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Failed to add employee", isError = true)
            }
        }
    }

    fun toggleEmployeeActive(target: EmployeeEntity, active: Boolean) {
        val org = organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: return
        viewModelScope.launch {
            val res = repository.toggleEmployeeActive(org.id, branchId, actor, target, active)
            res.onFailure { err ->
                _feedback.value = SessionEvent.Message(err.message ?: "Action denied", isError = true)
            }
        }
    }

    fun triggerManualSync() {
        if (isLocalOnly) {
            _feedback.value = SessionEvent.Message("Local-only mode active. Sign in with Google to enable cloud sync.")
            return
        }
        val org = organisation.value ?: return
        val actor = _activeEmployee.value ?: return
        val branchId = activeBranch.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.retryPendingSync(org.id, actor, branchId)
            _busy.value = false
            res.onSuccess { count ->
                val msg = if (count > 0) "Synced $count record(s) to cloud." else "No pending changes or offline."
                _feedback.value = SessionEvent.Message(msg)
            }.onFailure { err ->
                _feedback.value = SessionEvent.Message("Sync deferred: ${err.message ?: "offline"}", isError = true)
            }
        }
    }
}
