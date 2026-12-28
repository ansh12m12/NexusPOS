package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.AutomationSettings
import com.example.core.config.FeatureFlags
import com.example.core.config.SmsTemplateTag
import com.example.ui.components.AsyncBrandedArtwork
import com.example.ui.components.NexusSearchField
import com.example.ui.components.NexusTonalButton

private enum class HelpCategory(val label: String) {
    ALL("All"),
    BASICS("Basics"),
    POS_DINING("POS & Dining"),
    STOCK("Stock"),
    CUSTOMERS("Customers"),
    SMS_ALERTS("SMS & Templates"),
    REPORTS_ADMIN("Reports & Admin")
}

private enum class HelpSmsTagTab(val label: String, val exampleTemplate: String) {
    CREDIT_SALE(
        "Credit Sale",
        "Hi {customer} ({company}), {credit_amount} added on {date} at {time} ({invoice}). Prev: {prev_balance}, Paid: {paid_now}, New Balance: {balance} (due {due_date}). Pay: {upi_id} {shop_phone}"
    ),
    REMINDER(
        "Reminder",
        "Hello {customer}, reminder from {shop} ({shop_phone}): {amount} due ({overdue_days}d open). Limit left: {available_credit}. Pay UPI: {upi_id}{upi_link}"
    ),
    RECEIPT(
        "Receipt",
        "Thank you {customer}! {shop} received {amount} via {mode} on {date} {time}. Prev: {prev_balance}, Remaining: {remaining} ({balance_status})."
    )
}

private enum class HelpTarget {
    HOME, POS, RESTAURANT, STOCK, CUSTOMERS, LOYALTY, FINANCE, FEATURES, OPERATIONS, SETTINGS, STAFF
}

private data class HelpGuide(
    val id: String,
    val category: HelpCategory,
    val icon: ImageVector,
    @DrawableRes val imageRes: Int,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val proTip: String,
    val targetLabel: String,
    val target: HelpTarget
)

private data class FieldGlossaryEntry(
    val term: String,
    val whereUsed: String,
    val explanation: String,
    val example: String
)

private data class FaqItem(
    val question: String,
    val answer: String
)

@Composable
fun HelpHubScreen(
    featureFlags: FeatureFlags,
    onOpenHome: () -> Unit,
    onOpenPos: () -> Unit,
    onOpenStock: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenRestaurant: () -> Unit,
    onOpenLoyalty: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenFeatures: () -> Unit,
    onOpenOperations: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStaff: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(HelpCategory.ALL) }
    var expandedGuideId by rememberSaveable { mutableStateOf<String?>("getting_started") }
    var expandedFaqIdx by rememberSaveable { mutableStateOf<Int?>(null) }

    val guides = remember {
        listOf(
            HelpGuide(
                id = "getting_started",
                category = HelpCategory.BASICS,
                icon = Icons.Rounded.Security,
                imageRes = R.drawable.hero_retail_pos_1798128046092,
                title = "Getting Started & Quick-PIN Security",
                summary = "Set up your store profile, work offline or with Google cloud sync, and switch cashiers safely with salted PINs.",
                steps = listOf(
                    "Complete Store Setup with Business Name, Branch Code, Tax System (GST / VAT / None), and a 4–6 digit Owner PIN.",
                    "Tap any field's blue info icon (i) to see what to enter, required format, and an example.",
                    "Choose Local-Only mode for strict offline use, or sign in with Google for encrypted multi-device sync.",
                    "Add Cashiers, Managers, and Stock Managers under More → Employees & Roles. Lock the counter anytime to switch shifts."
                ),
                proTip = "PINs are hashed with PBKDF2 and per-user salt—never stored as plain text.",
                targetLabel = "Open Staff & Roles",
                target = HelpTarget.STAFF
            ),
            HelpGuide(
                id = "pos_billing",
                category = HelpCategory.POS_DINING,
                icon = Icons.Rounded.PointOfSale,
                imageRes = R.drawable.img_empty_pos_1798133087032,
                title = "POS Billing, Discounts & Split Payments",
                summary = "Ring up sales in seconds with barcode scanning, quick cash tenders, held bills, returns, and tax invoices.",
                steps = listOf(
                    "Tap products or use the barcode camera button to add items to the cart.",
                    "Tap any cart line to adjust quantity, override unit price (role-gated), or add a line discount.",
                    "Use Hold to park a customer's basket and serve the next shopper, then Resume anytime.",
                    "At Checkout, choose Cash (with Exact / +100 / +500 / +1000 chips), UPI, Card, Credit (Khata), or Split payment.",
                    "Print, share, or export invoices as PDF, and process partial or full returns directly from History."
                ),
                proTip = "Keep one hand on the bottom checkout sheet—taps trigger subtle haptic ticks so you never miss a scan.",
                targetLabel = "Open POS Billing",
                target = HelpTarget.POS
            ),
            HelpGuide(
                id = "restaurant_mode",
                category = HelpCategory.POS_DINING,
                icon = Icons.Rounded.Restaurant,
                imageRes = R.drawable.img_empty_pos_1798133087032,
                title = "Restaurant Mode: Tables, KDS & Modifiers",
                summary = "Manage floor tables, fire Kitchen Order Tickets (KOT), track prep urgency timers, and tag Veg/Non-Veg dishes.",
                steps = listOf(
                    "Enable Restaurant Mode inside More → Features & Modules (or select Restaurant / Hybrid preset).",
                    "In Restaurant Suite, create floor zones and tables, then tap a table to assign guests or open it in POS.",
                    "Inside POS, pick Dine-In, Takeaway, or Delivery, add items, and press Send KOT to route delta items to the kitchen.",
                    "In the KDS tab, watch live prep timers and swipe or tap to move tickets from Pending → Preparing → Ready → Served.",
                    "Add Modifier Groups (e.g., Spice Level, Extra Cheese) with optional price add-ons under Modifiers."
                ),
                proTip = "Only newly added items are printed when you send a second KOT to an already open table.",
                targetLabel = "Open Restaurant Suite",
                target = HelpTarget.RESTAURANT
            ),
            HelpGuide(
                id = "inventory_stock",
                category = HelpCategory.STOCK,
                icon = Icons.Rounded.Inventory2,
                imageRes = R.drawable.img_empty_inventory_1798133086692,
                title = "Inventory, Barcodes, Batches & Suppliers",
                summary = "Track stock value, purchase prices, MRP, HSN/tax codes, expiry dates, CSV imports, and supplier purchase orders.",
                steps = listOf(
                    "Tap + in Stock to create a product with SKU, barcode scan, Cost/Sell/MRP prices, HSN, and minimum alert level.",
                    "Swipe a product row right to edit quickly or left to record stock-in, damage, or expiry adjustments.",
                    "Use Pharmacy Mode in Settings when batch numbers and expiry days are legally required at intake.",
                    "Manage Suppliers and create Purchase Orders to track supplier payables and receive goods cleanly.",
                    "Check Low Stock and Expiring tabs daily to reorder before shelves run empty."
                ),
                proTip = "Cost prices and gross margins are automatically hidden from Cashier accounts for privacy.",
                targetLabel = "Open Stock & Inventory",
                target = HelpTarget.STOCK
            ),
            HelpGuide(
                id = "customers_credit",
                category = HelpCategory.CUSTOMERS,
                icon = Icons.Rounded.People,
                imageRes = R.drawable.img_empty_customers_1798133086918,
                title = "Customers & Credit Ledger (Khata)",
                summary = "Maintain an append-only credit ledger with due dates, ageing buckets (0–90+ days), reminders, and PDF statements.",
                steps = listOf(
                    "Create customer profiles with phone, credit limit, due days, segment (Retail/Wholesale/VIP), and default discount %.",
                    "When billing on Credit, NexusPOS checks credit limits and records an immutable debit entry.",
                    "Swipe a customer row to Collect Payment or Debit quickly, or open their profile to view the ageing breakdown.",
                    "Tap PDF to export a clean statement, or Remind to share a friendly balance reminder message.",
                    "Mistakes are corrected with compensating Reversal entries—never deleting past history."
                ),
                proTip = "Record advance deposits by ticking 'Record as advance deposit' inside Collect Payment.",
                targetLabel = "Open Customers",
                target = HelpTarget.CUSTOMERS
            ),
            HelpGuide(
                id = "loyalty_qr",
                category = HelpCategory.CUSTOMERS,
                icon = Icons.Rounded.QrCode2,
                imageRes = R.drawable.img_empty_customers_1798133086918,
                title = "QR Membership Cards & Loyalty Points",
                summary = "Issue tamper-proof HMAC-SHA256 QR cards, reward repeat shoppers with tiers, and redeem points right at checkout.",
                steps = listOf(
                    "Open More → QR Membership & Loyalty to issue a unique QR card for any customer.",
                    "Share or display the member QR—scanning reveals no personal phone or email inside the code.",
                    "Configure points earn rates, tier thresholds, and redemptions inside Loyalty Rules.",
                    "Every earn, bonus, or redemption is logged in the immutable points ledger for clean reconciliation."
                ),
                proTip = "Lost a card? Re-issue a new QR card to invalidate the old token instantly.",
                targetLabel = "Open Loyalty",
                target = HelpTarget.LOYALTY
            ),
            HelpGuide(
                id = "analytics_finance",
                category = HelpCategory.REPORTS_ADMIN,
                icon = Icons.Rounded.Assessment,
                imageRes = R.drawable.img_empty_analytics_1798133087362,
                title = "Dashboard Charts, Expenses & Cash Drawer",
                summary = "Monitor interactive revenue charts, sparklines, gross profit, operating expenses, and end-of-day cash drawer counts.",
                steps = listOf(
                    "On Home, tap 7D / 30D / 12M chips on the revenue chart and press any point to inspect exact sales.",
                    "Customize visible Home widgets from the dashboard grid icon to keep counters clutter-free.",
                    "Open More → Reports, Expenses & Cash to record rent, utilities, wages, and petty cash.",
                    "At shift close, count physical notes & coins against expected cash to log any short/over variance.",
                    "Review P&L summaries to compare net sales, cost of goods, expenses, and true margin."
                ),
                proTip = "Use Cash/UPI/Card split cards on Home to reconcile bank settlements faster.",
                targetLabel = "Open Reports & Finance",
                target = HelpTarget.FINANCE
            ),
            HelpGuide(
                id = "modules_admin",
                category = HelpCategory.REPORTS_ADMIN,
                icon = Icons.Rounded.Tune,
                imageRes = R.drawable.hero_retail_pos_1798128046092,
                title = "Feature Toggles, Multi-Branch & Backups",
                summary = "Switch unwanted modules off for a simpler workspace, manage multiple branches, and export AES-256 encrypted backups.",
                steps = listOf(
                    "Open More → Features & Modules to pick a preset (Retail, Cafe, Restaurant, Pharmacy, Hybrid) or toggle individual modules.",
                    "Turn off Restaurant Mode, Credit Ledger, Loyalty, Multi-Branch, or Finance anytime—data stays safe even while hidden.",
                    "In Settings → Look, switch Theme (Light / Dark / System), color-visible Dark Palettes, OLED True Black, Dock pins, and Language.",
                    "In Branches, Sync & Backups, monitor cloud quota and save password-encrypted AES-256 backup files via Android Storage."
                ),
                proTip = "All features run offline-first on SQLite WAL, so toggling or syncing never interrupts active checkout.",
                targetLabel = "Open Features & Modules",
                target = HelpTarget.FEATURES
            ),
            HelpGuide(
                id = "company_identity_title",
                category = HelpCategory.CUSTOMERS,
                icon = Icons.Rounded.Badge,
                imageRes = R.drawable.img_empty_customers_1798133086918,
                title = "Company Name & Private Identity Title",
                summary = "Save where each customer works and add a private nickname or cue to tell apart look-alike names—without ever showing it in SMS.",
                steps = listOf(
                    "Open Customers and add or edit a customer profile.",
                    "Enter Company / Workplace (e.g., Apex Textiles) so you can search by workplace and optionally include {company} in SMS templates.",
                    "Enter Identity Title (e.g., Blue Bike Main Rd) to quickly pinpoint customers who share similar names during POS checkout or Khata lookup.",
                    "Your Identity Title appears only inside the app to your staff—it is automatically stripped from every SMS, WhatsApp, and shared message."
                ),
                proTip = "Even if someone types {identity_title} into a custom SMS template, the app removes it before sending.",
                targetLabel = "Open Customers",
                target = HelpTarget.CUSTOMERS
            ),
            HelpGuide(
                id = "auto_credit_sms",
                category = HelpCategory.SMS_ALERTS,
                icon = Icons.Rounded.Sms,
                imageRes = R.drawable.img_empty_customers_1798133086918,
                title = "Auto Credit Balance SMS & Messaging Services",
                summary = "Automatically send updated Khata balances right after credit sales, and enable or disable every messaging channel individually.",
                steps = listOf(
                    "Go to Settings → SMS to manage Auto credit sale balance SMS (on by default after SMS permission is granted).",
                    "Turn off individual services anytime: Payment reminder SMS, Payment receipt SMS, WhatsApp messaging, Manual SMS app fallback, or System share sheet.",
                    "Control when auto-SMS fires: allow/skip partial credit bills, manual Khata debits, UPI link inclusion, and set a minimum credit amount.",
                    "To opt out a single customer, open their profile in Customers → edit SMS preferences and toggle off Auto Credit SMS (or choose a custom preset).",
                    "Use Batch Credit SMS Settings inside Customers to turn auto-SMS on/off or assign a preset for many customers at once."
                ),
                proTip = "Grant SEND_SMS permission once so credit balance SMS uses your SIM plan directly with real SENT / DELIVERED tracking.",
                targetLabel = "Open Settings",
                target = HelpTarget.SETTINGS
            ),
            HelpGuide(
                id = "sms_preset_editor",
                category = HelpCategory.SMS_ALERTS,
                icon = Icons.Rounded.EditNote,
                imageRes = R.drawable.img_empty_customers_1798133086918,
                title = "SMS Preset Editor & Custom Templates",
                summary = "Edit built-in presets, create your own named templates, insert dynamic tags with one tap, and preview messages live.",
                steps = listOf(
                    "Go to Settings → SMS and tap Preset Editor.",
                    "Pick a built-in preset (Standard, Friendly, Formal Invoice, Hinglish, Custom) or tap New Preset to create your own named template (up to 25).",
                    "Use the Credit Sale tab for post-purchase balance messages and the Reminder & Receipt tab for Polite, Firm, Overdue, and Thank-You receipts.",
                    "Tap any tag chip below the editor (or open Tag Guide) to insert tags like {customer}, {company}, {prev_balance}, {paid_now}, {balance}, {due_days}, {credit_limit}, {date}, {time}, {shop_phone}, or {upi_id}.",
                    "Check the Live Preview box, tap Set Default if desired, then press Save All Presets."
                ),
                proTip = "Use {upi_id} instead of {upi_link} when you want a short, single-part SMS that still shows your UPI address.",
                targetLabel = "Open Settings",
                target = HelpTarget.SETTINGS
            ),
            HelpGuide(
                id = "settings_themes_dock",
                category = HelpCategory.BASICS,
                icon = Icons.Rounded.Palette,
                imageRes = R.drawable.hero_retail_pos_1798128046092,
                title = "Balanced Settings Tabs, Dock & Dark Palettes",
                summary = "Find every setting faster across five focused tabs, customize your bottom navigation dock, and enjoy vibrant tinted dark themes.",
                steps = listOf(
                    "Store tab: Business Profile, Tax Scheme, Currency, Store UPI ID, App Lock PIN, Pharmacy Mode, and Business Management.",
                    "Rules tab: POS tax-inclusive default, receipt footer, thermal paper width, low stock threshold, Khata due days, negative stock policy, and collapsible Overdue Fees.",
                    "SMS tab: Individual messaging service toggles, Auto Credit SMS rules, quick template editor, and full SMS Preset Editor.",
                    "Look tab: Automatic/Light/Dark mode, 9 color-visible dark palettes, OLED True Black mode, Bottom Navigation Dock customization, scanner beep, and language.",
                    "Admin tab: Modules, Sync & Backups, Loyalty, Staff & PINs, Audit Log, Help & Guide, Error Logs, Lock, and Sign Out."
                ),
                proTip = "OLED True Black keeps pure black backgrounds while preserving each palette's signature accent hue on cards and borders.",
                targetLabel = "Open Settings",
                target = HelpTarget.SETTINGS
            )
        )
    }

    val glossary = remember {
        listOf(
            FieldGlossaryEntry("SKU", "Products", "Unique Stock Keeping Unit code used to identify each item internally.", "RICE-BAS-5KG"),
            FieldGlossaryEntry("HSN / SAC", "Products", "Harmonized System / tax classification code printed on GST invoices.", "1006 / 9963"),
            FieldGlossaryEntry("GSTIN / Tax ID", "Setup & Settings", "Official business tax registration number shown on customer receipts.", "27ABCDE1234F1Z5"),
            FieldGlossaryEntry("MRP", "Products", "Maximum Retail Price printed on the package; helps track discounts vs. selling price.", "240.00"),
            FieldGlossaryEntry("Credit Limit", "Customers", "Maximum unpaid Khata balance allowed before checkout warns the cashier.", "15000"),
            FieldGlossaryEntry("Due Days", "Customers & Invoices", "Number of days after a credit sale before the balance becomes overdue.", "15 or 30"),
            FieldGlossaryEntry("Company / Workplace", "Customers & SMS", "Where the customer works or their business name; searchable and usable via {company} in SMS.", "Apex Textiles"),
            FieldGlossaryEntry("Identity Title", "Customers (Internal)", "Private clue shown only to your staff to distinguish similar customer names. Never sent in SMS.", "Blue Bike Main Rd"),
            FieldGlossaryEntry("Auto Credit SMS", "Settings → SMS & Khata", "Automatically sends the updated balance via SIM SMS immediately after a credit sale.", "On / Off per customer"),
            FieldGlossaryEntry("SMS Preset", "Settings → SMS", "Reusable named message template assigned as the store default or to individual customers.", "Standard, Hinglish, VIP Net-30"),
            FieldGlossaryEntry("Dynamic Tag", "SMS Preset Editor", "Placeholder inside curly braces replaced with real sale, balance, date, or customer details.", "{prev_balance}, {upi_id}"),
            FieldGlossaryEntry("{upi_id} vs {upi_link}", "SMS Templates", "{upi_id} inserts your short UPI address; {upi_link} inserts a full clickable payment URL.", "shop@okaxis vs upi://pay?..."),
            FieldGlossaryEntry("OLED True Black", "Settings → Look", "Switches dark mode canvas to pure black while keeping tinted palette accents on cards and controls.", "On / Off"),
            FieldGlossaryEntry("KOT", "Restaurant Mode", "Kitchen Order Ticket sent to Kitchen/Bar/Grill screens with only new items.", "KOT-042 · Table T3"),
            FieldGlossaryEntry("Batch & Expiry", "Stock & Pharmacy", "Manufacturer lot code and remaining shelf life in days for FIFO & expiry alerts.", "B2409 · 180 days")
        )
    }

    val faqs = remember {
        listOf(
            FaqItem("Does NexusPOS work without internet?", "Yes. Billing, stock updates, credit ledger, KOT kitchen tickets, and reports all run locally in an offline SQLite WAL database. Cloud sync resumes automatically when online."),
            FaqItem("Will turning off a feature delete my saved data?", "No. Turning off Restaurant Mode, Loyalty, or Credit Ledger only hides its tabs and menu entries. Turning it back on restores all your records immediately."),
            FaqItem("Will Identity Title ever appear in a customer's SMS or WhatsApp?", "Never. Identity Title is strictly internal for spotting similar names inside NexusPOS. Even if typed manually as {identity_title} or {identity}, it is automatically stripped before sending."),
            FaqItem("How do I turn off auto credit SMS for just one customer?", "Open Customers, tap the customer to edit their profile (or SMS preferences), and toggle off Auto Credit SMS. You can also turn off Auto Credit SMS globally or batch-update customers from Settings → SMS."),
            FaqItem("What is the difference between {upi_id} and {upi_link}?", "{upi_id} prints only your short UPI address (like myshop@okaxis), keeping SMS concise. {upi_link} appends the full clickable upi://pay link with the pre-filled balance amount."),
            FaqItem("Where did Dock customization and SMS settings move?", "Settings now uses five balanced tabs: Dock customization moved into the Look tab alongside themes and palettes, SMS controls and the Preset Editor live in the SMS tab, and POS/stock/overdue rules are in the Rules tab."),
            FaqItem("How do I see help for any form field?", "Every input field has a blue info icon (i) on the right side. Tap it to read what to enter, rules, and an example without leaving the screen."),
            FaqItem("Why are some tabs or profit numbers hidden?", "NexusPOS enforces role-based access (Owner, Manager, Cashier, Stock Manager). Ask your Store Owner to adjust your role or unlock cost/profit permissions.")
        )
    }

    val query = search.trim().lowercase()
    val filteredGuides = remember(guides, selectedCategory, query) {
        guides.filter { g ->
            val catOk = selectedCategory == HelpCategory.ALL || g.category == selectedCategory
            val qOk = query.isBlank() ||
                g.title.lowercase().contains(query) ||
                g.summary.lowercase().contains(query) ||
                g.steps.any { it.lowercase().contains(query) } ||
                g.proTip.lowercase().contains(query)
            catOk && qOk
        }
    }
    val filteredGlossary = remember(glossary, query) {
        if (query.isBlank()) glossary
        else glossary.filter {
            it.term.lowercase().contains(query) ||
                it.explanation.lowercase().contains(query) ||
                it.whereUsed.lowercase().contains(query)
        }
    }

    fun navigateTo(target: HelpTarget) {
        when (target) {
            HelpTarget.HOME -> onOpenHome()
            HelpTarget.POS -> onOpenPos()
            HelpTarget.RESTAURANT -> onOpenRestaurant()
            HelpTarget.STOCK -> onOpenStock()
            HelpTarget.CUSTOMERS -> onOpenCustomers()
            HelpTarget.LOYALTY -> onOpenLoyalty()
            HelpTarget.FINANCE -> onOpenFinance()
            HelpTarget.FEATURES -> onOpenFeatures()
            HelpTarget.OPERATIONS -> onOpenOperations()
            HelpTarget.SETTINGS -> onOpenSettings()
            HelpTarget.STAFF -> onOpenStaff()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.HelpOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Help & Visual Guide",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Illustrated walkthroughs for every NexusPOS screen, button, and form field.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        AsyncBrandedArtwork(
                            drawableRes = R.drawable.hero_retail_pos_1798128046092,
                            contentDescription = "NexusPOS help center overview banner",
                            aspectRatio = 16f / 7f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Tip: Every form field across the app includes a tappable info icon (i) with format tips and examples.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Search Input
            item {
                NexusSearchField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Search guides, SMS tags, fields, or FAQs",
                    infoTitle = "Search Help",
                    infoText = "Filter illustrated tutorials, SMS template tags (like {prev_balance}, {upi_id}, {company}), field explanations, and FAQs.",
                    infoExample = "SMS, identity title, {upi_id}, KOT, dark mode",
                    inputTestTag = "help_search_input",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Category Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HelpCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("help_cat_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            // Active Modules Indicator
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Illustrated Guides (${filteredGuides.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Surface(
                        shape = RoundedCornerShape(100),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${featureFlags.activeModuleCount} modules ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Illustrated Guide Cards
            if (filteredGuides.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No guides matched \"$search\"", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Try searching for POS, Stock, Credit, KOT, Barcode, or Backup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredGuides, key = { it.id }) { guide ->
                    val expanded = expandedGuideId == guide.id
                    HelpGuideCard(
                        guide = guide,
                        expanded = expanded,
                        onToggle = { expandedGuideId = if (expanded) null else guide.id },
                        onOpenFeature = { navigateTo(guide.target) }
                    )
                }
            }

            // Interactive SMS Template & Tag Reference Guide
            item {
                Spacer(Modifier.height(4.dp))
                SmsTemplateGuideSection(
                    query = query,
                    onOpenSettings = onOpenSettings
                )
            }

            // Field Glossary Section
            if (filteredGlossary.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Field & Term Quick Glossary",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            filteredGlossary.forEachIndexed { idx, entry ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = entry.term,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(100),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = entry.whereUsed,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = entry.explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Example: ${entry.example}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (idx < filteredGlossary.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }

            // FAQ Accordion
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Frequently Asked Questions",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        faqs.forEachIndexed { idx, faq ->
                            val isOpen = expandedFaqIdx == idx
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedFaqIdx = if (isOpen) null else idx }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("help_faq_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = faq.question,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (isOpen) "Collapse answer" else "Expand answer",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(
                                    visible = isOpen,
                                    enter = expandVertically(),
                                    exit = shrinkVertically()
                                ) {
                                    Text(
                                        text = faq.answer,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                            if (idx < faqs.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HelpGuideCard(
    guide: HelpGuide,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenFeature: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (expanded) 1.5.dp else 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("help_guide_${guide.id}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    AsyncBrandedArtwork(
                        drawableRes = guide.imageRes,
                        contentDescription = guide.title,
                        aspectRatio = 1f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = guide.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = guide.category.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = guide.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = guide.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 4 else 2
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse guide" else "Expand guide",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AsyncBrandedArtwork(
                        drawableRes = guide.imageRes,
                        contentDescription = "${guide.title} visual guide",
                        aspectRatio = 16f / 9f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "How to use",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    guide.steps.forEachIndexed { idx, step ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pro Tip: ${guide.proTip}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        NexusTonalButton(
                            text = guide.targetLabel,
                            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                            onClick = onOpenFeature
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmsTemplateGuideSection(
    query: String,
    onOpenSettings: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(HelpSmsTagTab.CREDIT_SALE) }
    val activeTags: List<SmsTemplateTag> = remember(selectedTab, query) {
        val base = when (selectedTab) {
            HelpSmsTagTab.CREDIT_SALE -> AutomationSettings.CREDIT_SALE_TAGS
            HelpSmsTagTab.REMINDER -> AutomationSettings.REMINDER_TAGS
            HelpSmsTagTab.RECEIPT -> AutomationSettings.RECEIPT_TAGS
        }
        if (query.isBlank()) base
        else base.filter {
            it.token.lowercase().contains(query) ||
                it.label.lowercase().contains(query) ||
                it.description.lowercase().contains(query) ||
                it.example.lowercase().contains(query)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("help_sms_template_guide"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SMS Template & Tag Guide",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f)
            )
            NexusTonalButton(
                text = "Open Settings",
                leadingIcon = Icons.Rounded.EditNote,
                onClick = onOpenSettings
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Place any tag in curly braces inside a preset or template and NexusPOS fills in live sale, balance, customer, or store details automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Privacy rule: {identity_title} and {identity} are internal-only and are automatically removed from every outgoing message.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HelpSmsTagTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("help_sms_tab_${tab.name.lowercase()}")
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Sample ${selectedTab.label} Template",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = selectedTab.exampleTemplate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (activeTags.isEmpty()) {
                    Text(
                        text = "No tags in ${selectedTab.label} matched \"$query\". Switch tabs or clear search.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    activeTags.forEachIndexed { idx, tag ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tag.token,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    shape = RoundedCornerShape(100),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = tag.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = tag.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Example: ${tag.example}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < activeTags.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}
