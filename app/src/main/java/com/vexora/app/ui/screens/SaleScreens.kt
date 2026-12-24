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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.Customer
import com.vexora.app.core.model.HeldBill
import com.vexora.app.core.model.PaymentSplit
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.PrinterLogic
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.core.model.Tenant
import com.vexora.app.data.pdf.ReceiptPdf
import com.vexora.app.data.print.PrinterPrefs
import com.vexora.app.data.print.ReceiptPrinter
import com.vexora.app.ui.BusinessViewModel
import com.vexora.app.ui.components.localizedLabel
import com.vexora.app.ui.components.localizedPaymentMethod
import com.vexora.app.ui.components.EmptyBox
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.ModuleTopBar
import com.vexora.app.ui.components.SearchField
import com.vexora.app.ui.components.SearchableSelectField
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.components.formatDate
import com.vexora.app.ui.components.formatDateTime
import com.vexora.app.ui.components.shareText
import com.vexora.app.ui.components.rememberBarcodeScanner
import com.vexora.app.ui.theme.VexoraColors
import kotlinx.coroutines.launch

private val DueRed = Color(0xFFC62828)
private val PaidGreen = Color(0xFF1B7A43)

fun receiptText(tenant: Tenant, sale: Sale): String = buildString {
    appendLine(tenant.name)
    val companyTaxId = sale.companyTaxId.ifBlank { tenant.taxId }
    if (sale.taxApplied && companyTaxId.isNotBlank()) {
        appendLine("${TaxLogic.taxIdLabel(tenant.country)}: $companyTaxId")
    }
    appendLine("Invoice ${sale.invoiceNumber}")
    appendLine(formatDateTime(sale.createdAtMillis))
    appendLine("Customer: ${sale.customerName}")
    if (sale.taxApplied && sale.customerTaxId.isNotBlank()) {
        appendLine("${TaxLogic.taxIdLabel(tenant.country)}: ${sale.customerTaxId}")
    }
    appendLine("--------------------------------")
    sale.lines.forEach { line ->
        appendLine("${line.itemName}  x${InventoryLogic.formatQuantity(line.quantity)} ${line.unit}" +
            "  @ ${InventoryLogic.formatMoney(line.price)}" +
            "  = ${InventoryLogic.formatMoney(line.lineTotal)}")
    }
    appendLine("--------------------------------")
    appendLine("Subtotal: ${InventoryLogic.formatMoney(sale.subtotal)}")
    if (sale.discount > 0) appendLine("Discount: -${InventoryLogic.formatMoney(sale.discount)}")
    TaxLogic.taxBreakupLines(sale, tenant).forEach { (label, amount) ->
        appendLine("$label: ${InventoryLogic.formatMoney(amount)}")
    }
    appendLine("Total: ${InventoryLogic.formatMoney(sale.total)}")
    if (sale.paymentBreakup.size > 1) {
        appendLine("Paid: ${InventoryLogic.formatMoney(sale.paidAmount)}")
        sale.paymentBreakup.forEach {
            appendLine("  ${it.method}: ${InventoryLogic.formatMoney(it.amount)}")
        }
    } else {
        appendLine("Paid (${sale.paymentMethod}): ${InventoryLogic.formatMoney(sale.paidAmount)}")
    }
    if (sale.loyaltyEarned > 0) {
        appendLine("Loyalty points earned: ${InventoryLogic.formatQuantity(sale.loyaltyEarned)}")
    }
    if (sale.dueAmount > 0.001) appendLine("Balance due: ${InventoryLogic.formatMoney(sale.dueAmount)}")
    if (sale.isVoid) appendLine("*** VOID ***")
    appendLine("Thank you!")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleListScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onNewSale: () -> Unit, onOpenSale: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var todayOnly by rememberSaveable { mutableStateOf(true) }
    val canCreate = RolePermissions.has(session.profile.role, Permission.CREATE_SALES)
    val dayStart = remember { BusinessLogic.dayStartMillis(System.currentTimeMillis()) }
    val visible = remember(state.sales, query, todayOnly) {
        BusinessLogic.filterSales(state.sales, query, if (todayOnly) dayStart else null)
    }
    val todayTotal = remember(state.sales) {
        BusinessLogic.salesTotal(state.sales, dayStart)
    }
    Scaffold(
        containerColor = VexoraColors.Background,
        floatingActionButton = {
            if (canCreate) {
                FloatingActionButton(onClick = onNewSale, containerColor = VexoraColors.ElectricBlue,
                    contentColor = Color.White) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.sale_new_sale))
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ModuleTopBar(stringResource(R.string.module_sales),
                if (session.isPreview) stringResource(R.string.sale_preview_billing) else stringResource(R.string.sale_cloud_billing, session.tenant.name),
                onBack)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(VexoraColors.PrimaryGradient).padding(18.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.report_today_sales), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(InventoryLogic.formatMoney(todayTotal), color = Color.White,
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.report_bills_today), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(
                                BusinessLogic.completedIn(state.sales, dayStart).size.toString(),
                                color = Color.White, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                MessageBanner(state.error)
                MessageBanner(state.info, isError = false)
                if (state.error != null || state.info != null) Spacer(Modifier.height(12.dp))
                SearchField(query, { query = it }, stringResource(R.string.sale_search_hint))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = todayOnly, onClick = { todayOnly = true },
                        label = { Text(stringResource(R.string.common_today)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VexoraColors.ElectricBlue,
                            selectedLabelColor = Color.White, containerColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = !todayOnly, onClick = { todayOnly = false },
                        label = { Text(stringResource(R.string.sale_all_sales)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VexoraColors.ElectricBlue,
                            selectedLabelColor = Color.White, containerColor = Color.White
                        )
                    )
                }
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VexoraColors.ElectricBlue)
                }
                visible.isEmpty() -> EmptyBox(
                    if (canCreate) stringResource(R.string.sale_no_sales_tap)
                    else stringResource(R.string.sale_no_sales_here)
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.id }) { sale ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Color.White).clickable { onOpenSale(sale.id) }
                            .padding(18.dp)) {
                            Row {
                                Column(Modifier.weight(1f)) {
                                    Text(sale.invoiceNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = VexoraColors.Navy)
                                    Text("${sale.customerName} • ${formatDate(sale.createdAtMillis)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VexoraColors.Muted)
                                    Text(
                                        when {
                                            sale.isVoid -> stringResource(R.string.sale_void_caps)
                                            sale.dueAmount > 0.001 ->
                                                stringResource(R.string.sale_due_caps_value, InventoryLogic.formatMoney(sale.dueAmount))
                                            else -> stringResource(R.string.sale_paid_method_caps, localizedPaymentMethod(sale.paymentMethod))
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            sale.isVoid -> DueRed
                                            sale.dueAmount > 0.001 -> DueRed
                                            else -> PaidGreen
                                        }
                                    )
                                }
                                Text(InventoryLogic.formatMoney(sale.total),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold, color = VexoraColors.Ink)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(76.dp)) }
                }
            }
        }
    }
}

@Composable
fun NewSaleScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onSaved: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var customerId by rememberSaveable { mutableStateOf("") }
    var itemQuery by rememberSaveable { mutableStateOf("") }
    var lines by remember { mutableStateOf<List<SaleLine>>(emptyList()) }
    var discountText by rememberSaveable { mutableStateOf("") }
    var discountIsPercent by rememberSaveable { mutableStateOf(false) }
    // Per-bill tax toggle; default follows the company tax setting.
    var applyTax by rememberSaveable(session.tenant.id) {
        mutableStateOf(session.tenant.hasTaxNumber)
    }
    var paidText by rememberSaveable { mutableStateOf("") }
    var paidTouched by rememberSaveable { mutableStateOf(false) }
    var method by rememberSaveable { mutableStateOf("Cash") }
    var priceType by rememberSaveable { mutableStateOf("Retail") }
    var splitOn by rememberSaveable { mutableStateOf(false) }
    var splitCash by rememberSaveable { mutableStateOf("") }
    var splitCard by rememberSaveable { mutableStateOf("") }
    var splitUpi by rememberSaveable { mutableStateOf("") }
    var splitBank by rememberSaveable { mutableStateOf("") }
    var redeemText by rememberSaveable { mutableStateOf("") }
    var showHeld by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var printing by remember { mutableStateOf(false) }

    val customer: Customer? = state.customers.firstOrNull { it.id == customerId }
    val subtotal = lines.sumOf { it.lineTotal }
    val discountInput = InventoryLogic.parseNonNegative(discountText) ?: 0.0
    val discount = if (discountIsPercent)
        BusinessLogic.discountFromPercent(subtotal, discountInput) else discountInput
    val taxOn = applyTax && session.tenant.hasTaxNumber
    val redeemPoints = InventoryLogic.parseNonNegative(redeemText) ?: 0.0
    val redeemValue = if (customer != null && session.tenant.loyaltyEnabled)
        BusinessLogic.loyaltyRedeemValue(
            redeemPoints, customer.loyaltyPoints,
            session.tenant.loyaltyPointValue, subtotal
        ) else 0.0
    val totals = BusinessLogic.saleTotals(lines, discount + redeemValue, taxOn)
    val taxSplit = TaxLogic.indiaSplit(
        totals.taxAmount, session.tenant.country, session.tenant.state,
        customer?.state.orEmpty()
    )
    val taxRows: List<Pair<String, Double>> = when {
        totals.taxAmount <= 0 -> emptyList()
        taxSplit.cgst > 0 || taxSplit.sgst > 0 ->
            listOf("CGST" to taxSplit.cgst, "SGST" to taxSplit.sgst)
        taxSplit.igst > 0 -> listOf("IGST" to taxSplit.igst)
        else -> {
            val rates = totals.lines.map { it.taxRate }.filter { it > 0 }.distinct()
            val label = if (rates.size == 1)
                TaxLogic.rateLabel(session.tenant.country, rates.single())
            else TaxLogic.taxName(session.tenant.country)
            listOf(label to totals.taxAmount)
        }
    }
    val paid = if (!paidTouched) totals.total
        else InventoryLogic.parseNonNegative(paidText) ?: 0.0
    val due = BusinessLogic.dueAmount(totals.total, paid)

    val matchingItems = remember(state.items, itemQuery) {
        InventoryLogic.filter(state.items, itemQuery, null).take(20)
    }
    fun priceFor(item: InventoryItem): Double =
        if (priceType == "Wholesale" && item.wholesalePrice > 0)
            item.wholesalePrice else item.salePrice
    fun addItem(item: InventoryItem) {
        val inCart = lines.firstOrNull { it.itemId == item.id }
        lines = if (inCart == null) {
            lines + SaleLine(
                item.id, item.name, item.unit, 1.0, priceFor(item),
                taxRate = item.effectiveTaxRate(session.tenant.defaultTaxRate)
            )
        } else {
            lines.map {
                if (it.itemId == item.id)
                    it.copy(quantity = it.quantity + 1) else it
            }
        }
        localError = null
    }
    val scanBarcode = rememberBarcodeScanner { code ->
        val found = BusinessLogic.findByBarcode(state.items, code)
        if (found != null) addItem(found)
        else localError = "No item found for barcode $code."
    }
    val splitPayments = listOf(
        PaymentSplit("Cash", InventoryLogic.parseNonNegative(splitCash) ?: 0.0),
        PaymentSplit("Card", InventoryLogic.parseNonNegative(splitCard) ?: 0.0),
        PaymentSplit("UPI", InventoryLogic.parseNonNegative(splitUpi) ?: 0.0),
        PaymentSplit("Bank", InventoryLogic.parseNonNegative(splitBank) ?: 0.0)
    ).filter { it.amount > 0 }
    val effectivePaid = if (splitOn) splitPayments.sumOf { it.amount } else paid
    val effectiveDue = BusinessLogic.dueAmount(totals.total, effectivePaid)

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(stringResource(R.string.sale_new_sale), stringResource(R.string.sale_billing_stock), onBack)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(localError ?: state.error)

            SearchableSelectField(
                value = customer?.name ?: stringResource(R.string.cust_walk_in),
                label = stringResource(R.string.cust_customer),
                options = listOf(stringResource(R.string.cust_walk_in)) + state.customers.map { it.name },
                onSelect = { picked ->
                    customerId = state.customers.firstOrNull { it.name == picked }?.id ?: ""
                }
            )
            if (customer != null && customer.balance > 0.001) {
                Text(stringResource(R.string.cust_existing_due, InventoryLogic.formatMoney(customer.balance)),
                    color = DueRed, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold)
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Retail" to R.string.retail, "Wholesale" to R.string.wholesale)
                    .forEach { (value, labelRes) ->
                        FilterChip(
                            selected = priceType == value,
                            onClick = {
                                priceType = value
                                lines = lines.map { line ->
                                    val item = state.items.firstOrNull {
                                        it.id == line.itemId
                                    }
                                    if (item == null) line else line.copy(
                                        price = if (value == "Wholesale" &&
                                            item.wholesalePrice > 0
                                        ) item.wholesalePrice else item.salePrice
                                    )
                                }
                            },
                            label = { Text(stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VexoraColors.ElectricBlue,
                                selectedLabelColor = Color.White,
                                containerColor = Color.White
                            )
                        )
                    }
                FilterChip(
                    selected = showHeld,
                    onClick = { showHeld = !showHeld },
                    label = {
                        Text(
                            stringResource(R.string.held_bills) +
                                " (${state.heldBills.size})"
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VexoraColors.Gold,
                        selectedLabelColor = Color.White,
                        containerColor = Color.White
                    )
                )
            }
            if (showHeld) {
                if (state.heldBills.isEmpty()) {
                    Text(stringResource(R.string.no_held_bills),
                        color = VexoraColors.Muted)
                }
                state.heldBills.forEach { held ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFFF6E0)).padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    held.label.ifBlank {
                                        held.customerName.ifBlank { "Walk-in" }
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy
                                )
                                Text(
                                    "${held.lines.size} items • " +
                                        InventoryLogic.formatMoney(held.total) +
                                        " • " + formatDateTime(held.createdAtMillis),
                                    color = VexoraColors.Muted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            TextButton(onClick = {
                                lines = held.lines
                                customerId = held.customerId
                                discountText = if (held.discount > 0)
                                    InventoryLogic.formatQuantity(held.discount)
                                else ""
                                discountIsPercent = false
                                applyTax = held.taxApplied
                                priceType = held.priceType
                                paidTouched = false
                                viewModel.deleteHeldBill(held)
                                showHeld = false
                            }) { Text(stringResource(R.string.resume)) }
                            IconButton(onClick = {
                                viewModel.deleteHeldBill(held)
                            }) {
                                Icon(Icons.Filled.Delete,
                                    contentDescription = stringResource(
                                        R.string.common_delete
                                    ), tint = DueRed)
                            }
                        }
                    }
                }
            }
            val quick = BusinessLogic.quickItems(state.items, state.sales)
            if (quick.isNotEmpty()) {
                Text(stringResource(R.string.quick_items),
                    style = MaterialTheme.typography.titleMedium,
                    color = VexoraColors.Navy)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quick.forEach { item ->
                        Box(Modifier.clip(RoundedCornerShape(14.dp))
                            .background(VexoraColors.Navy)
                            .clickable { addItem(item) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Column {
                                Text(item.name, color = Color.White,
                                    fontWeight = FontWeight.Bold)
                                Text(
                                    InventoryLogic.formatMoney(priceFor(item)),
                                    color = VexoraColors.Gold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
            GradientButton(
                text = stringResource(R.string.scan_barcode),
                onClick = scanBarcode
            )
            Text(stringResource(R.string.sale_add_items), style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            SearchField(itemQuery, { itemQuery = it }, stringResource(R.string.sale_search_item))
            if (state.items.isEmpty()) {
                Text(stringResource(R.string.sale_inventory_empty),
                    color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                matchingItems.forEach { item ->
                    val inCart = lines.firstOrNull { it.itemId == item.id }
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color.White).clickable { addItem(item) }
                        .padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(
                                    stringResource(R.string.inv_stock_qty, InventoryLogic.formatQuantity(item.quantity), item.unit) +
                                        " • ${InventoryLogic.formatMoney(priceFor(item))}" +
                                        if (session.tenant.hasTaxNumber)
                                            " • " + TaxLogic.rateLabel(
                                                session.tenant.country,
                                                item.effectiveTaxRate(
                                                    session.tenant.defaultTaxRate
                                                )
                                            )
                                        else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (item.quantity <= 0) DueRed else VexoraColors.Muted
                                )
                            }
                            if (inCart != null) {
                                Text("x${InventoryLogic.formatQuantity(inCart.quantity)}",
                                    fontWeight = FontWeight.Bold, color = VexoraColors.ElectricBlue)
                                Spacer(Modifier.size(8.dp))
                            }
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.sale_add_named, item.name),
                                tint = VexoraColors.ElectricBlue)
                        }
                    }
                }
            }

            if (lines.isNotEmpty()) {
                Text(stringResource(R.string.sale_bill_items), style = MaterialTheme.typography.titleMedium,
                    color = VexoraColors.Navy)
                totals.lines.forEach { line ->
                    CartLineRow(
                        line = line,
                        taxLabel = TaxLogic.taxName(session.tenant.country),
                        showTax = session.tenant.hasTaxNumber,
                        onQty = { qty ->
                            lines = if (qty <= 0) lines.filter { it.itemId != line.itemId }
                            else lines.map { if (it.itemId == line.itemId) it.copy(quantity = qty) else it }
                        },
                        onPrice = { price ->
                            lines = lines.map {
                                if (it.itemId == line.itemId) it.copy(price = price) else it
                            }
                        },
                        onTaxRate = { rate ->
                            lines = lines.map {
                                if (it.itemId == line.itemId) it.copy(taxRate = rate) else it
                            }
                        },
                        onRemove = { lines = lines.filter { it.itemId != line.itemId } }
                    )
                }
            }

            VexoraTextField(discountText, { discountText = it },
                if (discountIsPercent) stringResource(R.string.sale_discount_percent) else stringResource(R.string.sale_discount_amount),
                keyboardType = KeyboardType.Decimal)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.sale_apply_tax, TaxLogic.taxName(session.tenant.country)),
                            style = MaterialTheme.typography.titleMedium,
                            color = VexoraColors.Navy
                        )
                        Text(
                            if (session.tenant.hasTaxNumber)
                                stringResource(R.string.sale_tax_per_item_note)
                            else
                                stringResource(R.string.tax_off_enable_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VexoraColors.Muted
                        )
                    }
                    Switch(
                        checked = taxOn,
                        onCheckedChange = { applyTax = it },
                        enabled = session.tenant.hasTaxNumber
                    )
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !discountIsPercent, onClick = { discountIsPercent = false },
                    label = { Text(stringResource(R.string.sale_discount_amount)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VexoraColors.ElectricBlue,
                        selectedLabelColor = Color.White, containerColor = Color.White
                    )
                )
                FilterChip(
                    selected = discountIsPercent, onClick = { discountIsPercent = true },
                    label = { Text(stringResource(R.string.sale_discount_percent)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VexoraColors.ElectricBlue,
                        selectedLabelColor = Color.White, containerColor = Color.White
                    )
                )
            }

            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TotalRow(stringResource(R.string.common_subtotal), totals.subtotal)
                    if (totals.discount > 0) TotalRow(stringResource(R.string.common_discount), -totals.discount)
                    taxRows.forEach { (label, amount) -> TotalRow(label, amount) }
                    Row {
                        Text(stringResource(R.string.sale_grand_total), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy,
                            fontWeight = FontWeight.Bold)
                        Text(InventoryLogic.formatMoney(totals.total),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = VexoraColors.Navy)
                    }
                    if (effectiveDue > 0.001) {
                        Row {
                            Text(stringResource(R.string.sale_balance_due), Modifier.weight(1f), color = DueRed,
                                fontWeight = FontWeight.Bold)
                            Text(InventoryLogic.formatMoney(effectiveDue), color = DueRed,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (customer != null && session.tenant.loyaltyEnabled) {
                Text(
                    stringResource(R.string.points_balance) + ": " +
                        InventoryLogic.formatQuantity(customer.loyaltyPoints),
                    color = VexoraColors.Navy, fontWeight = FontWeight.Bold
                )
                VexoraTextField(
                    redeemText, { redeemText = it },
                    stringResource(R.string.redeem_points),
                    keyboardType = KeyboardType.Decimal
                )
            }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.split_payment),
                            style = MaterialTheme.typography.titleMedium,
                            color = VexoraColors.Navy)
                        Text(stringResource(R.string.split_payment_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VexoraColors.Muted)
                    }
                    Switch(checked = splitOn,
                        onCheckedChange = { splitOn = it })
                }
            }
            if (splitOn) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) {
                        VexoraTextField(splitCash, { splitCash = it }, "Cash",
                            keyboardType = KeyboardType.Decimal)
                    }
                    Box(Modifier.weight(1f)) {
                        VexoraTextField(splitCard, { splitCard = it }, "Card",
                            keyboardType = KeyboardType.Decimal)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) {
                        VexoraTextField(splitUpi, { splitUpi = it }, "UPI",
                            keyboardType = KeyboardType.Decimal)
                    }
                    Box(Modifier.weight(1f)) {
                        VexoraTextField(splitBank, { splitBank = it }, "Bank",
                            keyboardType = KeyboardType.Decimal)
                    }
                }
                Text(
                    stringResource(R.string.payment_breakup) + ": " +
                        InventoryLogic.formatMoney(effectivePaid) + " / " +
                        InventoryLogic.formatMoney(totals.total),
                    color = VexoraColors.Navy, fontWeight = FontWeight.Bold
                )
            } else {
                SearchableSelectField(method, stringResource(R.string.cust_payment_method), BusinessLogic.PAYMENT_METHODS,
                    onSelect = { method = it })
                VexoraTextField(
                    value = if (!paidTouched) InventoryLogic.formatQuantity(totals.total) else paidText,
                    onValueChange = { paidText = it; paidTouched = true },
                    label = stringResource(R.string.sale_paid_amount), keyboardType = KeyboardType.Decimal
                )
            }
            GradientButton(
                text = stringResource(R.string.hold_bill),
                onClick = {
                    if (lines.isEmpty()) {
                        localError = "Add at least one item to the bill."
                    } else {
                        viewModel.holdBill(
                            HeldBill(
                                id = "", tenantId = session.tenant.id,
                                label = customer?.name ?: "Walk-in",
                                customerId = customer?.id.orEmpty(),
                                customerName = customer?.name.orEmpty(),
                                lines = lines, discount = discount,
                                taxApplied = taxOn, priceType = priceType
                            )
                        ) { onBack() }
                    }
                }
            )

            GradientButton(
                text = if (printing) stringResource(R.string.sale_printing_receipt)
                else stringResource(R.string.sale_save_bill, InventoryLogic.formatMoney(totals.total)),
                loading = state.saving || printing,
                onClick = {
                    if (printing) return@GradientButton
                    val stock = state.items.associate { it.id to it.quantity }
                    val problem = BusinessLogic.validateSale(
                        lines, totals.total, effectivePaid, customer != null, stock
                    ) ?: if (splitOn && splitPayments.isEmpty())
                        "Enter split payment amounts." else null
                    if (problem != null) {
                        localError = problem
                    } else {
                        localError = null
                        viewModel.createSale(
                            customer, lines, discount, taxOn, effectivePaid,
                            method,
                            payments = if (splitOn) splitPayments
                                else emptyList(),
                            priceType = priceType,
                            loyaltyRedeemPoints = redeemPoints
                        ) { sale ->
                            // Sale is saved; auto-print must never block or undo it.
                            val printer = PrinterPrefs.load(context)
                            if (printer.autoPrint && printer.isConfigured) {
                                printing = true
                                scope.launch {
                                    val error = ReceiptPrinter.print(
                                        context, printer,
                                        PrinterLogic.receiptBytes(
                                            session.tenant, sale, printer.paperWidth
                                        )
                                    )
                                    printing = false
                                    android.widget.Toast.makeText(
                                        context,
                                        error ?: context.getString(R.string.sale_receipt_printed),
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                    onSaved(sale.id)
                                }
                            } else {
                                onSaved(sale.id)
                            }
                        }
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TotalRow(label: String, value: Double) {
    Row {
        Text(label, Modifier.weight(1f), color = VexoraColors.Muted,
            style = MaterialTheme.typography.bodyMedium)
        Text(InventoryLogic.formatMoney(value), color = VexoraColors.Ink,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CartLineRow(
    line: SaleLine, taxLabel: String, showTax: Boolean,
    onQty: (Double) -> Unit, onPrice: (Double) -> Unit,
    onTaxRate: (Double) -> Unit, onRemove: () -> Unit
) {
    var qtyText by rememberSaveable(line.itemId, line.quantity) {
        mutableStateOf(InventoryLogic.formatQuantity(line.quantity))
    }
    var priceText by rememberSaveable(line.itemId, line.price) {
        mutableStateOf(InventoryLogic.formatQuantity(line.price))
    }
    var taxText by rememberSaveable(line.itemId, line.taxRate) {
        mutableStateOf(InventoryLogic.formatQuantity(line.taxRate))
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(Color.White).padding(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(line.itemName, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                Text(InventoryLogic.formatMoney(line.lineTotal), fontWeight = FontWeight.Bold)
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.sale_remove_named, line.itemName),
                        tint = DueRed)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { onQty(line.quantity - 1) }) {
                    Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.common_less),
                        tint = VexoraColors.ElectricBlue)
                }
                Box(Modifier.weight(1f)) {
                    VexoraTextField(qtyText, {
                        qtyText = it
                        InventoryLogic.parseNonNegative(it)?.let(onQty)
                    }, stringResource(R.string.sale_qty_unit, line.unit), keyboardType = KeyboardType.Decimal)
                }
                IconButton(onClick = { onQty(line.quantity + 1) }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.common_more),
                        tint = VexoraColors.ElectricBlue)
                }
                Box(Modifier.weight(1f)) {
                    VexoraTextField(priceText, {
                        priceText = it
                        InventoryLogic.parseNonNegative(it)?.let(onPrice)
                    }, stringResource(R.string.sale_price), keyboardType = KeyboardType.Decimal)
                }
            }
            if (showTax) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.weight(1f)) {
                        VexoraTextField(taxText, {
                            taxText = it
                            InventoryLogic.parseNonNegative(it)
                                ?.takeIf { rate -> rate <= 100.0 }?.let(onTaxRate)
                        }, stringResource(R.string.tax_percent_suffix, taxLabel), keyboardType = KeyboardType.Decimal)
                    }
                    Text(
                        stringResource(R.string.common_label_amount, taxLabel, InventoryLogic.formatMoney(line.taxAmount)),
                        Modifier.weight(1f), color = VexoraColors.Muted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun SaleDetailScreen(
    session: Session, viewModel: BusinessViewModel, saleId: String, onBack: () -> Unit,
    onOpenSettings: () -> Unit = {}, onReturn: (String) -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sale = state.sales.firstOrNull { it.id == saleId }
    var confirmVoid by remember { mutableStateOf(false) }
    var printing by remember { mutableStateOf(false) }
    var printResult by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var sharingPdf by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(sale?.invoiceNumber ?: stringResource(R.string.sale_sale), stringResource(R.string.sale_invoice_details), onBack)
        if (sale == null) {
            if (state.loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VexoraColors.ElectricBlue)
            } else EmptyBox(stringResource(R.string.sale_not_found))
            return@Column
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(state.error)
            MessageBanner(state.info, isError = false)
            MessageBanner(printResult?.first, isError = printResult?.second ?: true)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        Text(sale.invoiceNumber, Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge, color = VexoraColors.Navy)
                        Text(
                            when {
                                sale.isVoid -> stringResource(R.string.sale_void_caps)
                                sale.dueAmount > 0.001 -> stringResource(R.string.sale_due_caps)
                                else -> stringResource(R.string.sale_paid_caps)
                            },
                            fontWeight = FontWeight.Bold,
                            color = if (sale.isVoid || sale.dueAmount > 0.001) DueRed else PaidGreen
                        )
                    }
                    Text(sale.customerName + " • " + formatDateTime(sale.createdAtMillis),
                        color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium)
                    if (sale.taxApplied && sale.customerTaxId.isNotBlank()) {
                        Text(
                            stringResource(R.string.tax_customer_id, TaxLogic.taxIdLabel(session.tenant.country), sale.customerTaxId),
                            color = VexoraColors.Muted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    val companyTaxId = sale.companyTaxId.ifBlank { session.tenant.taxId }
                    if (sale.taxApplied && companyTaxId.isNotBlank()) {
                        Text(
                            stringResource(R.string.tax_id_value, TaxLogic.taxIdLabel(session.tenant.country), companyTaxId),
                            color = VexoraColors.Muted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (sale.createdByName.isNotBlank()) {
                        Text(stringResource(R.string.sale_billed_by, sale.createdByName), color = VexoraColors.Muted,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    sale.lines.forEach { line ->
                        Row {
                            Text(
                                "${line.itemName} x${InventoryLogic.formatQuantity(line.quantity)} ${line.unit}" +
                                    " @ ${InventoryLogic.formatMoney(line.price)}",
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                                color = VexoraColors.Ink
                            )
                            Text(InventoryLogic.formatMoney(line.lineTotal),
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    TotalRow(stringResource(R.string.common_subtotal), sale.subtotal)
                    if (sale.discount > 0) TotalRow(stringResource(R.string.common_discount), -sale.discount)
                    TaxLogic.taxBreakupLines(sale, session.tenant)
                        .forEach { (label, amount) -> TotalRow(label, amount) }
                    Row {
                        Text(stringResource(R.string.common_total), Modifier.weight(1f), fontWeight = FontWeight.Bold,
                            color = VexoraColors.Navy)
                        Text(InventoryLogic.formatMoney(sale.total), fontWeight = FontWeight.Bold,
                            color = VexoraColors.Navy)
                    }
                    TotalRow(stringResource(R.string.sale_paid_method, localizedPaymentMethod(sale.paymentMethod)), sale.paidAmount)
                    if (sale.dueAmount > 0.001) {
                        Row {
                            Text(stringResource(R.string.sale_balance_due), Modifier.weight(1f), color = DueRed,
                                fontWeight = FontWeight.Bold)
                            Text(InventoryLogic.formatMoney(sale.dueAmount), color = DueRed,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            GradientButton(
                text = if (printing) stringResource(R.string.sale_printing) else stringResource(R.string.sale_print_receipt),
                icon = Icons.Filled.Print, loading = printing,
                onClick = {
                    if (printing) return@GradientButton
                    val printer = PrinterPrefs.load(context)
                    if (!printer.isConfigured) {
                        printResult = context.getString(R.string.sale_no_printer) to true
                    } else {
                        printing = true
                        printResult = null
                        scope.launch {
                            val error = ReceiptPrinter.print(
                                context, printer,
                                PrinterLogic.receiptBytes(
                                    session.tenant, sale, printer.paperWidth
                                )
                            )
                            printing = false
                            printResult = if (error == null)
                                context.getString(R.string.sale_receipt_sent) to false
                            else error to true
                        }
                    }
                }
            )
            if (printResult?.second == true &&
                !PrinterPrefs.load(context).isConfigured
            ) {
                TextButton(onClick = onOpenSettings) {
                    Text(stringResource(R.string.sale_open_printer_settings))
                }
            }
            GradientButton(
                text = if (sharingPdf) stringResource(R.string.sale_preparing_pdf)
                else stringResource(R.string.sale_share_pdf),
                icon = Icons.Filled.Share, loading = sharingPdf,
                onClick = {
                    if (sharingPdf) return@GradientButton
                    sharingPdf = true
                    scope.launch {
                        runCatching { ReceiptPdf.generate(context, session.tenant, sale) }
                            .onSuccess { file ->
                                ReceiptPdf.share(
                                    context, file, sale.invoiceNumber,
                                    context.getString(R.string.sale_share_pdf)
                                )
                            }
                            .onFailure {
                                printResult =
                                    context.getString(R.string.sale_share_pdf_failed) to true
                            }
                        sharingPdf = false
                    }
                }
            )
            TextButton(
                onClick = {
                    shareText(context, context.getString(R.string.sale_invoice_no, sale.invoiceNumber),
                        receiptText(session.tenant, sale))
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(stringResource(R.string.sale_share_text))
            }
            val saleReturns = state.returns.filter { it.saleId == sale.id }
            if (saleReturns.isNotEmpty()) {
                Text(stringResource(R.string.ret_history),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                saleReturns.forEach { ret ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).padding(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row {
                                Text(ret.returnNumber, Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(formatDate(ret.createdAtMillis),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted)
                            }
                            Text(
                                ret.lines.joinToString(", ") {
                                    "${it.itemName} x${InventoryLogic.formatQuantity(it.quantity)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = VexoraColors.Muted
                            )
                            Text(
                                when {
                                    ret.differenceAmount > 0.001 ->
                                        stringResource(R.string.ret_difference_pay) + ": " +
                                            InventoryLogic.formatMoney(ret.differenceAmount)
                                    ret.differenceAmount < -0.001 ->
                                        stringResource(R.string.ret_difference_refund) + ": " +
                                            InventoryLogic.formatMoney(-ret.differenceAmount)
                                    else -> stringResource(R.string.ret_type_replacement)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = VexoraColors.Ink
                            )
                        }
                    }
                }
            }
            if (!sale.isVoid &&
                RolePermissions.has(session.profile.role, Permission.CREATE_SALES)
            ) {
                GradientButton(
                    text = stringResource(R.string.ret_return_replacement),
                    onClick = { onReturn(sale.id) },
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(Color(0xFF7A4D00), Color(0xFFB97E10))
                    )
                )
            }
            if (!sale.isVoid && BusinessLogic.canVoidSale(session.profile.role)) {
                GradientButton(
                    text = stringResource(R.string.sale_void_sale), icon = Icons.Filled.Delete, loading = state.saving,
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(Color(0xFFB3261E), Color(0xFF8C1D18))
                    ),
                    onClick = { confirmVoid = true }
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmVoid && sale != null) {
        AlertDialog(
            onDismissRequest = { confirmVoid = false },
            title = { Text(stringResource(R.string.sale_void_q, sale.invoiceNumber)) },
            text = {
                Text(stringResource(R.string.sale_void_note))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmVoid = false
                    viewModel.voidSale(sale)
                }) { Text(stringResource(R.string.sale_void_sale), color = DueRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmVoid = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
