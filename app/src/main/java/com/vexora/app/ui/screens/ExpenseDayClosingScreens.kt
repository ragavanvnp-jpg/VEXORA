package com.vexora.app.ui.screens

import com.vexora.app.R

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.Expense
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Session
import com.vexora.app.data.print.PrinterPrefs
import com.vexora.app.data.print.ReceiptPrinter
import com.vexora.app.ui.BusinessViewModel
import com.vexora.app.ui.components.EmptyBox
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.ModuleTopBar
import com.vexora.app.ui.components.SearchableSelectField
import com.vexora.app.ui.components.StatCard
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.components.formatDate
import com.vexora.app.ui.components.shareText
import com.vexora.app.ui.theme.VexoraColors
import kotlinx.coroutines.launch

private val ExpenseRed = Color(0xFFC62828)

/** Expenses module (v1.7.0): rent, salary, transport and daily costs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    session: Session, viewModel: BusinessViewModel, onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var category by rememberSaveable { mutableStateOf("Rent") }
    var customCategory by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf("Cash") }
    var note by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val canManage = RolePermissions.has(
        session.profile.role, Permission.MANAGE_PURCHASES
    )
    val monthFrom = BusinessLogic.rangeStartMillis(
        BusinessLogic.ReportRange.THIS_MONTH, System.currentTimeMillis()
    )
    val todayFrom = BusinessLogic.dayStartMillis(System.currentTimeMillis())

    fun openForm(expense: Expense?) {
        editing = expense
        category = expense?.category?.takeIf {
            it in BusinessLogic.EXPENSE_CATEGORIES
        } ?: "Other"
        customCategory = expense?.category?.takeIf {
            it !in BusinessLogic.EXPENSE_CATEGORIES
        }.orEmpty()
        amountText = expense?.let {
            InventoryLogic.formatQuantity(it.amount)
        }.orEmpty()
        method = expense?.method ?: "Cash"
        note = expense?.note.orEmpty()
        localError = null
        showForm = true
    }

    Scaffold(
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(
                    onClick = { openForm(null) },
                    containerColor = VexoraColors.ElectricBlue
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(R.string.add_expense),
                        tint = Color.White
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().background(VexoraColors.Background)
                .padding(padding)
        ) {
            ModuleTopBar(
                stringResource(R.string.expenses),
                stringResource(R.string.expenses_subtitle), onBack
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item { MessageBanner(state.error) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(
                            stringResource(R.string.today_summary),
                            InventoryLogic.formatMoney(
                                BusinessLogic.expensesTotal(state.expenses, todayFrom)
                            ),
                            Modifier.weight(1f)
                        )
                        StatCard(
                            stringResource(R.string.total_expenses),
                            InventoryLogic.formatMoney(
                                BusinessLogic.expensesTotal(state.expenses, monthFrom)
                            ),
                            Modifier.weight(1f)
                        )
                    }
                }
                if (state.expenses.isEmpty()) {
                    item { EmptyBox(stringResource(R.string.no_expenses)) }
                }
                items(state.expenses, key = { it.id }) { expense ->
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .clickable(enabled = canManage) { openForm(expense) }
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    expense.category,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy
                                )
                                Text(
                                    formatDate(expense.expenseDateMillis) +
                                        " • " + expense.method +
                                        if (expense.note.isNotBlank())
                                            " • " + expense.note else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted
                                )
                            }
                            Text(
                                InventoryLogic.formatMoney(expense.amount),
                                fontWeight = FontWeight.Bold, color = ExpenseRed
                            )
                            if (canManage) {
                                IconButton(onClick = {
                                    viewModel.deleteExpense(expense)
                                }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(
                                            R.string.delete_expense
                                        ),
                                        tint = ExpenseRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = {
                Text(
                    stringResource(
                        if (editing == null) R.string.add_expense
                        else R.string.edit_expense
                    )
                )
            },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MessageBanner(localError)
                    SearchableSelectField(
                        category, stringResource(R.string.expense_category),
                        BusinessLogic.EXPENSE_CATEGORIES,
                        onSelect = { category = it }
                    )
                    if (category == "Other") {
                        VexoraTextField(
                            customCategory, { customCategory = it },
                            stringResource(R.string.custom_category)
                        )
                    }
                    VexoraTextField(
                        amountText, { amountText = it },
                        stringResource(R.string.expense_amount),
                        keyboardType = KeyboardType.Decimal
                    )
                    SearchableSelectField(
                        method, stringResource(R.string.cust_payment_method),
                        BusinessLogic.SPLIT_METHODS,
                        onSelect = { method = it }
                    )
                    VexoraTextField(
                        note, { note = it },
                        stringResource(R.string.expense_note)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amount = InventoryLogic.parseNonNegative(amountText)
                    if (amount == null || amount <= 0) {
                        localError = "Expense amount must be more than 0."
                    } else {
                        val now = System.currentTimeMillis()
                        viewModel.saveExpense(
                            (editing ?: Expense(
                                id = "", tenantId = session.tenant.id,
                                category = category, amount = amount
                            )).copy(
                                category = if (category == "Other" &&
                                    customCategory.isNotBlank()
                                ) customCategory.trim() else category,
                                amount = amount, method = method,
                                note = note.trim(),
                                expenseDateMillis = editing?.expenseDateMillis
                                    ?.takeIf { it > 0 } ?: now
                            )
                        ) { showForm = false }
                    }
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showForm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/** Day closing Z report (v1.7.0). */
@Composable
fun DayClosingScreen(
    session: Session, viewModel: BusinessViewModel, onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var printing by remember { mutableStateOf(false) }
    val dayStart = BusinessLogic.dayStartMillis(System.currentTimeMillis())
    val z = BusinessLogic.dayClosing(
        state.sales, state.purchases, state.expenses, state.returns,
        state.payments, dayStart
    )
    fun money(v: Double) = InventoryLogic.formatMoney(v)
    val reportText = buildString {
        appendLine(session.tenant.name)
        appendLine("Day closing - " + formatDate(dayStart))
        appendLine("--------------------------------")
        appendLine("Bills: ${z.billsCount}")
        appendLine("Sales total: ${money(z.salesTotal)}")
        z.paymentBreakup.forEach { (m, amt) ->
            appendLine("  $m: ${money(amt)}")
        }
        appendLine("Dues created: ${money(z.duesCreated)}")
        appendLine("Dues collected: ${money(z.duesCollected)}")
        appendLine("Purchases: ${money(z.purchasesTotal)}")
        appendLine("Expenses: ${money(z.expensesTotal)}")
        appendLine("Returns: ${z.returnsCount}  Refunds: ${money(z.refundsTotal)}")
        appendLine("--------------------------------")
        appendLine("Net cash expected: ${money(z.netCashExpected)}")
        appendLine("Powered by VEXORA")
    }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(
            stringResource(R.string.day_closing),
            stringResource(R.string.day_closing_subtitle) +
                " • " + formatDate(dayStart), onBack
        )
        Column(
            Modifier.fillMaxSize().imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MessageBanner(state.error)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    stringResource(R.string.bills_count), z.billsCount.toString(),
                    Modifier.weight(1f)
                )
                StatCard(
                    stringResource(R.string.report_today_sales),
                    money(z.salesTotal), Modifier.weight(1f)
                )
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color.White).padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.payment_breakup),
                        style = MaterialTheme.typography.titleMedium,
                        color = VexoraColors.Navy
                    )
                    if (z.paymentBreakup.isEmpty()) {
                        Text("-", color = VexoraColors.Muted)
                    }
                    z.paymentBreakup.forEach { (m, amt) ->
                        ZRow(m, money(amt))
                    }
                    Spacer(Modifier.height(4.dp))
                    ZRow(stringResource(R.string.dues_created), money(z.duesCreated))
                    ZRow(
                        stringResource(R.string.dues_collected),
                        money(z.duesCollected)
                    )
                    ZRow(
                        stringResource(R.string.module_purchases),
                        money(z.purchasesTotal)
                    )
                    ZRow(stringResource(R.string.expenses), money(z.expensesTotal))
                    ZRow(
                        stringResource(R.string.returns_refunds),
                        "${z.returnsCount} • ${money(z.refundsTotal)}"
                    )
                }
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(VexoraColors.Navy).padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.net_cash_expected),
                        Modifier.weight(1f), color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        money(z.netCashExpected), color = VexoraColors.Gold,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            GradientButton(
                text = stringResource(R.string.share_report),
                onClick = {
                    shareText(
                        context,
                        context.getString(R.string.day_closing), reportText
                    )
                }
            )
            GradientButton(
                text = stringResource(R.string.print_report),
                loading = printing,
                onClick = {
                    val printer = PrinterPrefs.load(context)
                    if (!printer.isConfigured) {
                        android.widget.Toast.makeText(
                            context, R.string.enter_barcode,
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    } else if (!printing) {
                        printing = true
                        scope.launch {
                            val bytes = com.vexora.app.core.model.PrinterLogic
                                .plainTextBytes(reportText, printer.paperWidth)
                            val error = ReceiptPrinter.print(
                                context, printer, bytes
                            )
                            printing = false
                            android.widget.Toast.makeText(
                                context,
                                error ?: context.getString(
                                    R.string.sale_receipt_printed
                                ),
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ZRow(label: String, value: String) {
    Row {
        Text(
            label, Modifier.weight(1f), color = VexoraColors.Muted,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            value, color = VexoraColors.Ink,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/** In-app privacy policy (Play Store readiness). EN/TA/AR full text. */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val lang = java.util.Locale.getDefault().language
    val text = when (lang) {
        "ta" -> PRIVACY_TA
        "ar" -> PRIVACY_AR
        else -> PRIVACY_EN
    }
    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(stringResource(R.string.privacy_policy), "VEXORA", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color.White).padding(18.dp)
            ) {
                Text(
                    text, style = MaterialTheme.typography.bodyMedium,
                    color = VexoraColors.Ink
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private const val PRIVACY_EN = """VEXORA Privacy Policy

Last updated: 24 December 2026

VEXORA is a business management app (billing, inventory, POS, customers, suppliers, purchases, expenses and reports).

Data we collect
- Account data: your name, email address and company details you enter during registration.
- Business data: the inventory, sales, purchases, customers, suppliers, expenses and other records you create in the app. This data belongs to your company.
- Device data: basic technical information needed to run the app.

How we use data
- To provide the app: sign-in, cloud sync of your company data, staff roles and reports.
- We do not sell your data. We do not show ads. We do not use your business data for marketing.

Storage and security
- Cloud data is stored in Google Firebase (Authentication and Firestore) with tenant isolation: only members of your company can access your company data.
- Receipt printing and PDF sharing happen on your device; documents are shared only when you choose to share them.

Your rights
- You can edit or delete your business records in the app.
- You can delete your account in Settings > Delete my account. If you are the company Owner, deleting your account also deletes your company and all its data. This cannot be undone.
- For any privacy question, contact the company admin who invited you, or the app publisher through the Play Store listing.

Children
VEXORA is a business tool and is not directed at children.

Changes
We may update this policy; the latest version is shown in the app."""

private const val PRIVACY_TA = """VEXORA தனியுரிமைக் கொள்கை

கடைசியாக புதுப்பிக்கப்பட்டது: 24 டிசம்பர் 2026

VEXORA என்பது வணிக மேலாண்மை செயலி (பில்லிங், சரக்கு, POS, வாடிக்கையாளர்கள், சப்ளையர்கள், கொள்வனவு, செலவுகள், அறிக்கைகள்).

நாங்கள் சேகரிக்கும் தரவு
- கணக்கு தரவு: பதிவின்போது நீங்கள் உள்ளிடும் பெயர், மின்னஞ்சல், நிறுவன விவரங்கள்.
- வணிக தரவு: செயலியில் நீங்கள் உருவாக்கும் சரக்கு, விற்பனை, கொள்வனவு, வாடிக்கையாளர், சப்ளையர், செலவு பதிவுகள். இது உங்கள் நிறுவனத்தின் தரவு.
- சாதன தரவு: செயலி இயங்க தேவையான அடிப்படை தொழில்நுட்ப தகவல்.

தரவு பயன்பாடு
- செயலியை வழங்க: உள்நுழைவு, உங்கள் நிறுவன தரவின் cloud ஒத்திசைவு, ஊழியர் பங்குகள், அறிக்கைகள்.
- உங்கள் தரவை விற்க மாட்டோம். விளம்பரங்கள் இல்லை. வணிக தரவை சந்தைப்படுத்தலுக்கு பயன்படுத்த மாட்டோம்.

சேமிப்பு மற்றும் பாதுகாப்பு
- Cloud தரவு Google Firebase-இல் tenant isolation உடன் சேமிக்கப்படுகிறது: உங்கள் நிறுவன உறுப்பினர்கள் மட்டுமே அணுக முடியும்.
- ரசீது அச்சு மற்றும் PDF பகிர்வு உங்கள் சாதனத்திலேயே நடக்கும்; நீங்கள் தேர்வு செய்யும்போது மட்டுமே பகிரப்படும்.

உங்கள் உரிமைகள்
- வணிக பதிவுகளை செயலியில் திருத்தலாம், நீக்கலாம்.
- Settings > Delete my account மூலம் கணக்கை நீக்கலாம். நீங்கள் Owner எனில் நிறுவனமும் அதன் அனைத்து தரவும் நீக்கப்படும். இதை மீட்க முடியாது.

குழந்தைகள்
VEXORA வணிக கருவி; குழந்தைகளுக்கானது அல்ல.

மாற்றங்கள்
இந்தக் கொள்கை புதுப்பிக்கப்படலாம்; சமீபத்திய பதிப்பு செயலியில் காட்டப்படும்."""

private const val PRIVACY_AR = """سياسة خصوصية VEXORA

آخر تحديث: 24 ديسمبر 2026

VEXORA تطبيق لإدارة الأعمال (الفوترة، المخزون، نقاط البيع، العملاء، الموردون، المشتريات، المصروفات والتقارير).

البيانات التي نجمعها
- بيانات الحساب: الاسم والبريد الإلكتروني وتفاصيل الشركة التي تدخلها عند التسجيل.
- بيانات الأعمال: المخزون والمبيعات والمشتريات والعملاء والموردون والمصروفات والسجلات التي تنشئها في التطبيق. هذه البيانات ملك لشركتك.
- بيانات الجهاز: معلومات تقنية أساسية لتشغيل التطبيق.

كيف نستخدم البيانات
- لتقديم التطبيق: تسجيل الدخول، مزامنة بيانات شركتك سحابياً، أدوار الموظفين والتقارير.
- لا نبيع بياناتك. لا نعرض إعلانات. لا نستخدم بيانات أعمالك للتسويق.

التخزين والأمان
- تُحفظ البيانات السحابية في Google Firebase مع عزل لكل شركة: أعضاء شركتك فقط يمكنهم الوصول إلى بياناتها.
- طباعة الإيصالات ومشاركة PDF تتم على جهازك؛ ولا تتم المشاركة إلا عندما تختار ذلك.

حقوقك
- يمكنك تعديل سجلات أعمالك أو حذفها في التطبيق.
- يمكنك حذف حسابك من الإعدادات > حذف حسابي. إذا كنت مالك الشركة، فسيؤدي حذف حسابك أيضاً إلى حذف شركتك وجميع بياناتها. لا يمكن التراجع عن ذلك.

الأطفال
VEXORA أداة أعمال وليست موجهة للأطفال.

التغييرات
قد نحدّث هذه السياسة؛ وتظهر أحدث نسخة في التطبيق."""
