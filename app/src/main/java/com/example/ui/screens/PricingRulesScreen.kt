package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.PricingRuleInput
import com.example.core.data.WeightUnitHelper
import com.example.core.database.BranchEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.OrganisationEntity
import com.example.core.database.PricingRuleEntity
import com.example.core.database.PricingRuleUsageSummary
import com.example.core.database.ProductEntity
import com.example.core.domain.DocumentLifecycleController
import com.example.core.domain.PricingRuleApplyOn
import com.example.core.domain.PricingRuleType
import com.example.core.security.EmployeeRole
import com.example.core.security.Permission
import com.example.core.security.RbacPolicy
import com.example.core.util.NexusFormatters
import com.example.ui.components.AccessRestrictedCard
import com.example.ui.components.CapsuleFilterChip
import com.example.ui.components.DuplicateWarningBadge
import com.example.ui.components.FormSectionCard
import com.example.ui.components.FullPageFormScaffold
import com.example.ui.components.InsetRowDivider
import com.example.ui.components.NexusPrimaryButton
import com.example.ui.components.NexusTextField
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.MonoTabularStyle
import com.example.ui.theme.NexusRadius
import com.example.ui.viewmodel.PricingRulesViewModel

@Composable
fun PricingRulesScreen(
    vm: PricingRulesViewModel,
    org: OrganisationEntity,
    branch: BranchEntity?,
    actor: EmployeeEntity,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val semantics = LocalNexusSemanticColors.current
    val rules by vm.rules.collectAsStateWithLifecycle()
    val usageByRuleId by vm.usageByRuleId.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val brands by vm.brands.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            onShowMessage(message!!)
            vm.consumeMessage()
        }
    }

    val role = remember(actor.role) { EmployeeRole.fromRaw(actor.role) }
    val canEdit = remember(role) { RbacPolicy.hasPermission(role, Permission.EDIT_CATALOG_AND_STOCK) }
    val branchId = branch?.id ?: "default_branch"
    val currencySymbol = remember(org.currencyCode) {
        when (org.currencyCode) {
            "INR" -> "₹"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            "AED" -> "AED "
            else -> "${org.currencyCode} "
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var filterScope by remember { mutableStateOf("ALL") }
    var editingRule by remember { mutableStateOf<PricingRuleEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<PricingRuleEntity?>(null) }

    val filtered = remember(rules, searchQuery, filterScope) {
        val q = searchQuery.trim().lowercase()
        rules.filter { r ->
            val matchScope = filterScope == "ALL" || r.applyOn.equals(filterScope, true)
            val matchQ = q.isEmpty() ||
                r.title.lowercase().contains(q) ||
                r.targetRefLabel.lowercase().contains(q)
            matchScope && matchQ
        }
    }

    val activeCount = remember(rules) { rules.count { it.active } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SubScreenHeader(
                    title = "Pricing Rules",
                    onBack = onBack
                )
                Text(
                    text = "$activeCount active · ${rules.size} total · Auto-applied during POS billing by priority",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!canEdit) {
                    AccessRestrictedCard(
                        description = "Creating or modifying Pricing Rules requires Manager or Owner access. Active rules still apply automatically at checkout."
                    )
                }

                if (rules.isNotEmpty()) {
                    NexusTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "Search rules, items, or categories",
                        infoTitle = "Filter Pricing Rules",
                        infoText = "Find promotions by rule title, target product, category, or brand.",
                        infoExample = "Weekend 10%",
                        inputTestTag = "pricing_rules_search_input",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("ALL" to "All (${rules.size})", "ITEM" to "Item", "CATEGORY" to "Category", "BRAND" to "Brand", "TAG" to "Tag", "TRANSACTION" to "Whole Bill")
                            .forEach { (code, label) ->
                                CapsuleFilterChip(
                                    label = label,
                                    selected = filterScope == code,
                                    onClick = { filterScope = code }
                                )
                            }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.LocalOffer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                            Text(
                                text = if (rules.isEmpty()) "No pricing rules yet" else "No matching pricing rules",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Automate bulk discounts, VIP/Wholesale pricing, happy-hour promos, or Buy-X-Get-Y free items.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canEdit && rules.isEmpty()) {
                                Button(
                                    onClick = {
                                        editingRule = null
                                        showEditor = true
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("pricing_rules_empty_create_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create First Rule")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { rule ->
                        PricingRuleCard(
                            rule = rule,
                            usage = usageByRuleId[rule.id],
                            currencySymbol = currencySymbol,
                            canEdit = canEdit,
                            onToggleActive = { vm.toggleActive(branchId, actor, rule) },
                            onEdit = {
                                editingRule = rule
                                showEditor = true
                            },
                            onDelete = { deleteTarget = rule }
                        )
                    }
                }
            }
        }

        if (canEdit) {
            FloatingActionButton(
                onClick = {
                    editingRule = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("pricing_rules_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add pricing rule")
            }
        }
    }

    if (showEditor) {
        PricingRuleEditorDialog(
            existing = editingRule,
            products = products,
            categories = categories,
            brands = brands,
            tags = tags,
            currencySymbol = currencySymbol,
            onSave = { input ->
                vm.saveRule(branchId, actor, input) {
                    showEditor = false
                    editingRule = null
                }
            },
            onDismiss = {
                showEditor = false
                editingRule = null
            }
        )
    }

    deleteTarget?.let { rule ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete '${rule.title}'?") },
            text = { Text("Past invoices keep their recorded discounts, but this rule will stop applying to new bills.") },
            confirmButton = {
                Button(
                    onClick = {
                        val t = rule
                        deleteTarget = null
                        vm.deleteRule(branchId, actor, t)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PricingRuleCard(
    rule: PricingRuleEntity,
    usage: PricingRuleUsageSummary?,
    currencySymbol: String,
    canEdit: Boolean,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantics = LocalNexusSemanticColors.current
    val nowMs = System.currentTimeMillis()
    val statusLabel = when {
        !rule.active -> "Paused"
        rule.validFromMs > 0L && nowMs < rule.validFromMs -> "Scheduled"
        rule.validToMs > 0L && nowMs > rule.validToMs -> "Expired"
        else -> "Active"
    }
    val (statusBg, statusFg, accentColor) = when (statusLabel) {
        "Active" -> Triple(semantics.incomeContainer, semantics.income, semantics.income)
        "Scheduled" -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, MaterialTheme.colorScheme.primary)
        "Expired" -> Triple(semantics.expenseContainer, semantics.expense, semantics.expense)
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outlineVariant)
    }

    val effectLabel = when (PricingRuleType.fromRaw(rule.ruleType)) {
        PricingRuleType.PERCENT_OFF -> "${WeightUnitHelper.formatQty(rule.discountValue)}% OFF"
        PricingRuleType.FLAT_OFF -> "$currencySymbol${WeightUnitHelper.formatQty(rule.discountValue)} OFF"
        PricingRuleType.FIXED_RATE -> "RATE $currencySymbol${WeightUnitHelper.formatQty(rule.discountValue)}"
        PricingRuleType.FREE_ITEM -> "FREE ×${WeightUnitHelper.formatQty(rule.freeQty)}"
    }

    Surface(
        shape = RoundedCornerShape(NexusRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().testTag("pricing_rule_card_${rule.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(
                modifier = Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "P${rule.priority}",
                                style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = rule.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(shape = RoundedCornerShape(50), color = statusBg) {
                        Text(
                            text = "● $statusLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = "${PricingRuleApplyOn.fromRaw(rule.applyOn).label}: ${rule.targetRefLabel.ifBlank { "All" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = semantics.success.copy(alpha = 0.14f)) {
                    Text(
                        text = effectLabel,
                        style = MaterialTheme.typography.labelSmall.merge(MonoTabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = semantics.success,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (rule.customerSegment != "ALL") {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = rule.customerSegment,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (rule.allowStacking) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Text(
                            text = "Stackable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val conditions = buildList {
                if (rule.minQty > 0.0) add("Min qty ${WeightUnitHelper.formatQty(rule.minQty)}")
                if (rule.minAmount > 0.0) add("Min $currencySymbol${WeightUnitHelper.formatQty(rule.minAmount)}")
                if (rule.validFromMs > 0L || rule.validToMs > 0L) {
                    val from = if (rule.validFromMs > 0L) NexusFormatters.formatDateShort(rule.validFromMs) else "Now"
                    val to = if (rule.validToMs > 0L) NexusFormatters.formatDateShort(rule.validToMs) else "∞"
                    add("$from – $to")
                }
            }
            if (conditions.isNotEmpty() || (usage != null && usage.usageCount > 0)) {
                Text(
                    text = buildList {
                        addAll(conditions)
                        if (usage != null && usage.usageCount > 0) {
                            add("Used ${usage.usageCount}× · Saved ${fmtMoney(currencySymbol, usage.totalSavings)}")
                        }
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (canEdit) {
                InsetRowDivider(startIndent = 0.dp, endIndent = 0.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(
                            checked = rule.active,
                            onCheckedChange = { onToggleActive() },
                            modifier = Modifier.testTag("pricing_rule_toggle_${rule.id}")
                        )
                        Text(
                            text = if (rule.active) "Enabled" else "Paused",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("pricing_rule_edit_${rule.id}")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit rule", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("pricing_rule_delete_${rule.id}")) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete rule", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun PricingRuleEditorDialog(
    existing: PricingRuleEntity?,
    products: List<ProductEntity>,
    categories: List<String>,
    brands: List<String>,
    tags: List<String>,
    currencySymbol: String,
    onSave: (PricingRuleInput) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var applyOn by remember(existing) { mutableStateOf(PricingRuleApplyOn.fromRaw(existing?.applyOn)) }
    var targetRefId by remember(existing) { mutableStateOf(existing?.targetRefId.orEmpty()) }
    var targetDisplayName by remember(existing) { mutableStateOf(existing?.targetRefLabel.orEmpty()) }
    var customerSegment by remember(existing) { mutableStateOf(existing?.customerSegment ?: "ALL") }
    var ruleType by remember(existing) { mutableStateOf(PricingRuleType.fromRaw(existing?.ruleType)) }
    var discountText by remember(existing) {
        mutableStateOf(if (existing != null && existing.discountValue > 0.0) WeightUnitHelper.formatQty(existing.discountValue) else "")
    }
    var freeProductId by remember(existing) { mutableStateOf(existing?.freeProductId.orEmpty()) }
    var freeQtyText by remember(existing) {
        mutableStateOf(if (existing != null && existing.freeQty > 0.0) WeightUnitHelper.formatQty(existing.freeQty) else "1")
    }
    var minQtyText by remember(existing) {
        mutableStateOf(if (existing != null && existing.minQty > 0.0) WeightUnitHelper.formatQty(existing.minQty) else "")
    }
    var minAmountText by remember(existing) {
        mutableStateOf(if (existing != null && existing.minAmount > 0.0) WeightUnitHelper.formatQty(existing.minAmount) else "")
    }
    var priorityText by remember(existing) { mutableStateOf((existing?.priority ?: 10).toString()) }
    var allowStacking by remember(existing) { mutableStateOf(existing?.allowStacking ?: false) }
    var validFromMs by remember(existing) { mutableLongStateOf(existing?.validFromMs ?: 0L) }
    var validToMs by remember(existing) { mutableLongStateOf(existing?.validToMs ?: 0L) }
    var error by remember { mutableStateOf<String?>(null) }

    val dayMs = 86_400_000L


    FullPageFormScaffold(
        title = if (existing == null) "New Pricing Rule" else "Edit Pricing Rule",
        subtitle = "Auto-apply discounts or free items at checkout",
        onBackClick = onDismiss,
        topBarTestTag = "pricing_rule_form_back",
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) {
                    DuplicateWarningBadge(message = error!!, isError = true)
                }
                NexusPrimaryButton(
                    text = if (existing == null) "Save Rule" else "Update Rule",
                    onClick = {
                        val discVal = discountText.toDoubleOrNull() ?: 0.0
                        val freeQty = freeQtyText.toDoubleOrNull() ?: 0.0
                        val minQty = minQtyText.toDoubleOrNull() ?: 0.0
                        val minAmt = minAmountText.toDoubleOrNull() ?: 0.0
                        val priority = (priorityText.toIntOrNull() ?: 10).coerceIn(1, 999)
                        val errs = DocumentLifecycleController.validatePricingRuleFields(
                            title = title,
                            ruleType = ruleType.name,
                            discountValue = discVal,
                            freeProductId = freeProductId,
                            freeQty = freeQty,
                            validFromMs = validFromMs,
                            validToMs = validToMs,
                            minQty = minQty,
                            minAmount = minAmt
                        )
                        if (errs.isNotEmpty()) {
                            error = errs.first()
                            return@NexusPrimaryButton
                        }
                        if (applyOn != PricingRuleApplyOn.TRANSACTION && targetRefId.isBlank()) {
                            error = "Select a target ${applyOn.label.lowercase()}."
                            return@NexusPrimaryButton
                        }
                        error = null
                        onSave(
                            PricingRuleInput(
                                existingId = existing?.id,
                                title = title.trim(),
                                applyOn = applyOn.name,
                                targetRefId = if (applyOn == PricingRuleApplyOn.TRANSACTION) "" else targetRefId,
                                targetDisplayName = if (applyOn == PricingRuleApplyOn.TRANSACTION) "Whole Bill" else targetDisplayName,
                                customerSegment = customerSegment,
                                minQty = minQty,
                                minAmount = minAmt,
                                ruleType = ruleType.name,
                                discountValue = discVal,
                                freeProductId = if (ruleType == PricingRuleType.FREE_ITEM) freeProductId else "",
                                freeQty = if (ruleType == PricingRuleType.FREE_ITEM) freeQty else 0.0,
                                priority = priority,
                                allowStacking = allowStacking,
                                validFromMs = validFromMs,
                                validToMs = validToMs,
                                active = existing?.active ?: true
                            )
                        )
                    },
                    modifier = Modifier.testTag("pricing_rule_save_button")
                )
            }
        }
    ) {
        FormSectionCard(
            icon = Icons.Rounded.LocalOffer,
            title = "Rule Basics & Scope",
            subtitle = "Name the promotion and choose what it applies to"
        ) {
            NexusTextField(
                value = title,
                onValueChange = { title = it.take(60); error = null },
                label = "Rule Title *",
                infoText = "Short name shown on the cart promo pill and receipt savings summary.",
                infoExample = "Weekend 10% Off",
                inputTestTag = "pricing_rule_title_input",
                modifier = Modifier.fillMaxWidth()
            )
            Text("Apply On", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PricingRuleApplyOn.entries.forEach { scope ->
                    CapsuleFilterChip(
                        label = scope.label,
                        selected = applyOn == scope,
                        onClick = {
                            applyOn = scope
                            targetRefId = ""
                            targetDisplayName = ""
                            error = null
                        }
                    )
                }
            }
            when (applyOn) {
                PricingRuleApplyOn.ITEM -> {
                    Text("Target Product", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (products.isEmpty()) {
                        Text("Add products in Stock first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            products.take(40).forEach { p ->
                                CapsuleFilterChip(
                                    label = p.name,
                                    selected = targetRefId == p.id,
                                    onClick = { targetRefId = p.id; targetDisplayName = p.name; error = null }
                                )
                            }
                        }
                    }
                }
                PricingRuleApplyOn.CATEGORY -> {
                    Text("Target Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (categories.isEmpty()) {
                        Text("No product categories found yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.forEach { cat ->
                                CapsuleFilterChip(
                                    label = cat,
                                    selected = targetRefId.equals(cat, true),
                                    onClick = { targetRefId = cat; targetDisplayName = cat; error = null }
                                )
                            }
                        }
                    }
                }
                PricingRuleApplyOn.BRAND -> {
                    Text("Target Brand", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (brands.isEmpty()) {
                        Text("No brands assigned to products yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            brands.forEach { b ->
                                CapsuleFilterChip(
                                    label = b,
                                    selected = targetRefId.equals(b, true),
                                    onClick = { targetRefId = b; targetDisplayName = b; error = null }
                                )
                            }
                        }
                    }
                }
                PricingRuleApplyOn.TAG -> {
                    Text("Target Tag", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val tagOptions = remember(tags) {
                        (tags + com.example.core.domain.ProductTagHelper.PRESET_TAGS).distinctBy { it.lowercase() }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tagOptions.forEach { tag ->
                            CapsuleFilterChip(
                                label = tag,
                                selected = targetRefId.equals(tag, true),
                                onClick = { targetRefId = tag; targetDisplayName = tag; error = null }
                            )
                        }
                    }
                }
                PricingRuleApplyOn.TRANSACTION -> Unit
            }
        }

        FormSectionCard(
            icon = Icons.Rounded.Layers,
            title = "Benefit & Priority",
            subtitle = "Choose the discount type, free item reward, and stacking rules"
        ) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PricingRuleType.entries
                    .filterNot { applyOn == PricingRuleApplyOn.TRANSACTION && it == PricingRuleType.FIXED_RATE }
                    .forEach { rt ->
                        CapsuleFilterChip(
                            label = rt.label,
                            selected = ruleType == rt,
                            onClick = { ruleType = rt; error = null }
                        )
                    }
            }
            if (ruleType == PricingRuleType.FREE_ITEM) {
                Text("Free Product to Award", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    products.take(40).forEach { p ->
                        CapsuleFilterChip(
                            label = p.name,
                            selected = freeProductId == p.id,
                            onClick = { freeProductId = p.id; error = null }
                        )
                    }
                }
                NexusTextField(
                    value = freeQtyText,
                    onValueChange = { freeQtyText = it; error = null },
                    label = "Free Quantity *",
                    infoText = "Quantity awarded free whenever the rule triggers (scales in multiples of Min Qty).",
                    infoExample = "1",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                NexusTextField(
                    value = discountText,
                    onValueChange = { discountText = it; error = null },
                    label = when (ruleType) {
                        PricingRuleType.PERCENT_OFF -> "Discount Percent (%) *"
                        PricingRuleType.FLAT_OFF -> "Flat Discount ($currencySymbol) *"
                        PricingRuleType.FIXED_RATE -> "Special Unit Price ($currencySymbol) *"
                        else -> "Value"
                    },
                    infoText = "Numeric benefit applied automatically to qualifying carts.",
                    infoExample = if (ruleType == PricingRuleType.PERCENT_OFF) "10" else "50",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    inputTestTag = "pricing_rule_value_input",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NexusTextField(
                    value = minQtyText,
                    onValueChange = { minQtyText = it },
                    label = "Min Qty",
                    infoText = "Optional minimum quantity required to trigger this rule.",
                    infoExample = "3",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                NexusTextField(
                    value = minAmountText,
                    onValueChange = { minAmountText = it },
                    label = "Min Amt ($currencySymbol)",
                    infoText = "Optional minimum bill or line amount required to trigger this rule.",
                    infoExample = "500",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Customer Segment", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "REGULAR", "VIP", "WHOLESALE").forEach { seg ->
                    CapsuleFilterChip(
                        label = seg,
                        selected = customerSegment == seg,
                        onClick = { customerSegment = seg }
                    )
                }
            }
            NexusTextField(
                value = priorityText,
                onValueChange = { if (it.all(Char::isDigit)) priorityText = it.take(3) },
                label = "Priority (higher runs first)",
                infoText = "When multiple rules match, higher priority wins first (1–999). Ties break by specificity: Item > Category > Brand > Whole Bill.",
                infoExample = "20",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Allow Stacking", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Let this rule combine with other stackable promotions on the same cart.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = allowStacking, onCheckedChange = { allowStacking = it })
            }
        }

        FormSectionCard(
            icon = Icons.Rounded.Schedule,
            title = "Validity Window",
            subtitle = if (validFromMs == 0L && validToMs == 0L) "Always active (no date limit)" else {
                val f = if (validFromMs > 0L) NexusFormatters.formatDateFull(validFromMs) else "Now"
                val t = if (validToMs > 0L) NexusFormatters.formatDateFull(validToMs) else "No end"
                "$f → $t"
            }
        ) {
            val now = System.currentTimeMillis()
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Always On" to (0L to 0L),
                    "Next 7 Days" to (now to now + 7L * dayMs),
                    "Next 30 Days" to (now to now + 30L * dayMs),
                    "Upcoming" to (now + dayMs to now + 3L * dayMs)
                ).forEach { (label, range) ->
                    val isSelected = (range.first == 0L && validFromMs == 0L && validToMs == 0L)
                    Surface(
                        onClick = { validFromMs = range.first; validToMs = range.second },
                        shape = RoundedCornerShape(NexusRadius.md),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
