package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.config.DockFunctionId
import com.example.core.config.SavedFilterPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "retailcore_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class ThemePalette(val label: String, val tagline: String) {
    WARM_CERAMIC("Ceramic", "Warm stone & paper"),
    INDIGO_SLATE("Indigo", "Crisp modern retail"),
    EMERALD_COMMERCE("Emerald", "Classic ledger green"),
    OCEAN_COBALT("Cobalt", "Cool pharmacy & tech"),
    SUNSET_TERRACOTTA("Terracotta", "Warm cafe & dining"),
    MIDNIGHT_GOLD("Gilded", "Luxury salon & jewelry"),
    SAKURA_ROSE("Rose", "Beauty, florist & gifts"),
    MATCHA_SAGE("Matcha", "Organic tea & wellness"),
    CYBER_PLUM("Plum", "Boutique, studio & bar");

    companion object {
        fun fromRaw(raw: String?): ThemePalette =
            entries.firstOrNull { it.name == raw } ?: WARM_CERAMIC
    }
}

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी"),
    GUJARATI("gu", "ગુજરાતી");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class UserPrefs(
    val onboardingCompleted: Boolean = false,
    val localOnlyMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.WARM_CERAMIC,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val hiddenDashboardWidgets: Set<String> = emptySet(),
    val activeOrgId: String = "",
    val activeBranchId: String = "",
    val lastSyncedAtMs: Long = 0L,
    val dismissedHints: Set<String> = emptySet(),
    val oledTrueBlack: Boolean = false,
    val scanBeepEnabled: Boolean = true,
    val dockItems: List<String> = DockFunctionId.DEFAULT_ORDER
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LOCAL_ONLY_MODE = booleanPreferencesKey("local_only_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val LANGUAGE = stringPreferencesKey("language_code")
        val HIDDEN_WIDGETS = stringSetPreferencesKey("hidden_dashboard_widgets")
        val ACTIVE_ORG_ID = stringPreferencesKey("active_org_id")
        val ACTIVE_BRANCH_ID = stringPreferencesKey("active_branch_id")
        val LAST_SYNCED_MS = stringPreferencesKey("last_synced_ms")
        val DISMISSED_HINTS = stringSetPreferencesKey("dismissed_hints")
        val OLED_TRUE_BLACK = booleanPreferencesKey("oled_true_black")
        val SCAN_BEEP_ENABLED = booleanPreferencesKey("scan_beep_enabled")
        val DOCK_ITEMS = stringPreferencesKey("dock_items")

        fun productDraft(orgId: String) = stringPreferencesKey("product_draft_$orgId")
        fun customerDraft(orgId: String) = stringPreferencesKey("customer_draft_$orgId")
        fun activeOrgForOwner(ownerUid: String) = stringPreferencesKey("active_org_owner_$ownerUid")
        fun filterPresets(orgId: String) = stringPreferencesKey("saved_filter_presets_$orgId")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            localOnlyMode = p[Keys.LOCAL_ONLY_MODE] ?: false,
            themeMode = ThemeMode.fromRaw(p[Keys.THEME_MODE]),
            themePalette = ThemePalette.fromRaw(p[Keys.THEME_PALETTE]),
            language = AppLanguage.fromCode(p[Keys.LANGUAGE]),
            hiddenDashboardWidgets = p[Keys.HIDDEN_WIDGETS] ?: emptySet(),
            activeOrgId = p[Keys.ACTIVE_ORG_ID] ?: "",
            activeBranchId = p[Keys.ACTIVE_BRANCH_ID] ?: "",
            lastSyncedAtMs = p[Keys.LAST_SYNCED_MS]?.toLongOrNull() ?: 0L,
            dismissedHints = p[Keys.DISMISSED_HINTS] ?: emptySet(),
            oledTrueBlack = p[Keys.OLED_TRUE_BLACK] ?: false,
            scanBeepEnabled = p[Keys.SCAN_BEEP_ENABLED] ?: true,
            dockItems = DockFunctionId.decode(p[Keys.DOCK_ITEMS])
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setLocalOnlyMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCAL_ONLY_MODE] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemePalette(palette: ThemePalette) {
        context.dataStore.edit { it[Keys.THEME_PALETTE] = palette.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setOledTrueBlack(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OLED_TRUE_BLACK] = enabled }
    }

    suspend fun setScanBeepEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCAN_BEEP_ENABLED] = enabled }
    }

    suspend fun setDockItems(items: List<String>) {
        context.dataStore.edit { it[Keys.DOCK_ITEMS] = DockFunctionId.encode(items) }
    }

    suspend fun resetDockItems() {
        context.dataStore.edit { it.remove(Keys.DOCK_ITEMS) }
    }

    suspend fun toggleDashboardWidget(widgetKey: String, visible: Boolean) {
        context.dataStore.edit { p ->
            val current = p[Keys.HIDDEN_WIDGETS]?.toMutableSet() ?: mutableSetOf()
            if (visible) current.remove(widgetKey) else current.add(widgetKey)
            p[Keys.HIDDEN_WIDGETS] = current
        }
    }

    suspend fun dismissHint(hintKey: String) {
        context.dataStore.edit { p ->
            val current = p[Keys.DISMISSED_HINTS]?.toMutableSet() ?: mutableSetOf()
            current.add(hintKey)
            p[Keys.DISMISSED_HINTS] = current
        }
    }

    suspend fun setActiveOrgAndBranch(orgId: String, branchId: String) {
        context.dataStore.edit { p ->
            p[Keys.ACTIVE_ORG_ID] = orgId
            p[Keys.ACTIVE_BRANCH_ID] = branchId
        }
    }

    fun observeActiveOrgForOwner(ownerUid: String): Flow<String> =
        context.dataStore.data.map { p -> p[Keys.activeOrgForOwner(ownerUid)] ?: "" }

    suspend fun setActiveOrgForOwner(ownerUid: String, orgId: String) {
        if (ownerUid.isBlank()) return
        context.dataStore.edit { p ->
            if (orgId.isBlank()) {
                p.remove(Keys.activeOrgForOwner(ownerUid))
            } else {
                p[Keys.activeOrgForOwner(ownerUid)] = orgId
            }
            p[Keys.ACTIVE_ORG_ID] = orgId
        }
    }

    suspend fun setLastSyncedAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNCED_MS] = timestampMs.toString() }
    }

    suspend fun saveProductDraft(orgId: String, draft: ProductFormDraft) {
        if (orgId.isBlank()) return
        context.dataStore.edit { p ->
            if (draft.hasContent()) {
                p[Keys.productDraft(orgId)] = draft.copy(updatedAtMs = System.currentTimeMillis()).toJson()
            } else {
                p.remove(Keys.productDraft(orgId))
            }
        }
    }

    suspend fun loadProductDraft(orgId: String): ProductFormDraft? {
        if (orgId.isBlank()) return null
        val raw = context.dataStore.data.firstOrNull()?.get(Keys.productDraft(orgId))
        return ProductFormDraft.fromJson(raw)
    }

    suspend fun clearProductDraft(orgId: String) {
        if (orgId.isBlank()) return
        context.dataStore.edit { it.remove(Keys.productDraft(orgId)) }
    }

    suspend fun saveCustomerDraft(orgId: String, draft: CustomerFormDraft) {
        if (orgId.isBlank()) return
        context.dataStore.edit { p ->
            if (draft.hasContent()) {
                p[Keys.customerDraft(orgId)] = draft.copy(updatedAtMs = System.currentTimeMillis()).toJson()
            } else {
                p.remove(Keys.customerDraft(orgId))
            }
        }
    }

    suspend fun loadCustomerDraft(orgId: String): CustomerFormDraft? {
        if (orgId.isBlank()) return null
        val raw = context.dataStore.data.firstOrNull()?.get(Keys.customerDraft(orgId))
        return CustomerFormDraft.fromJson(raw)
    }

    suspend fun clearCustomerDraft(orgId: String) {
        if (orgId.isBlank()) return
        context.dataStore.edit { it.remove(Keys.customerDraft(orgId)) }
    }

    fun observeFilterPresets(orgId: String, scope: String): Flow<List<SavedFilterPreset>> =
        context.dataStore.data.map { prefs ->
            if (orgId.isBlank()) emptyList()
            else SavedFilterPreset.decodeList(prefs[Keys.filterPresets(orgId)])
                .filter { it.scope.equals(scope, ignoreCase = true) }
        }

    suspend fun saveFilterPreset(orgId: String, preset: SavedFilterPreset) {
        if (orgId.isBlank() || preset.name.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = SavedFilterPreset.decodeList(prefs[Keys.filterPresets(orgId)]).toMutableList()
            val idx = current.indexOfFirst {
                it.id == preset.id || (it.scope.equals(preset.scope, true) && it.name.equals(preset.name.trim(), true))
            }
            val cleaned = preset.copy(name = preset.name.trim().take(24))
            if (idx >= 0) current[idx] = cleaned else current.add(cleaned)
            prefs[Keys.filterPresets(orgId)] = SavedFilterPreset.encodeList(current)
        }
    }

    suspend fun deleteFilterPreset(orgId: String, presetId: String) {
        if (orgId.isBlank() || presetId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = SavedFilterPreset.decodeList(prefs[Keys.filterPresets(orgId)])
                .filterNot { it.id == presetId }
            prefs[Keys.filterPresets(orgId)] = SavedFilterPreset.encodeList(current)
        }
    }
}
