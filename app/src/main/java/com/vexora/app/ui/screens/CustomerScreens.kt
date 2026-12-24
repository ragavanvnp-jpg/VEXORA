package com.vexora.app.ui.screens

import com.vexora.app.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.Customer
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.ui.BusinessViewModel
import com.vexora.app.ui.components.EmptyBox
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.ModuleTopBar
import com.vexora.app.ui.components.SearchField
import com.vexora.app.ui.components.SearchableSelectField
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.components.formatDate
import com.vexora.app.ui.theme.VexoraColors

private val DueRed = Color(0xFFC62828)
private val PaidGreen = Color(0xFF1B7A43)

@Composable
fun CustomerListScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onAdd: () -> Unit, onOpen: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val canManage = RolePermissions.has(session.profile.role, Permission.CREATE_SALES)
    val visible = remember(state.customers, query) {
        BusinessLogic.filterCustomers(state.customers, query)
    }
    Scaffold(
        containerColor = VexoraColors.Background,
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(onClick = onAdd, containerColor = VexoraColors.ElectricBlue,
                    contentColor = Color.White) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cust_add_customer))
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ModuleTopBar(stringResource(R.string.module_customers),
                if (session.isPreview) stringResource(R.string.cust_preview_ledger) else stringResource(R.string.cust_cloud_ledger, session.tenant.name),
                onBack)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(VexoraColors.PrimaryGradient).padding(18.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.cust_total_customers), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(state.customers.size.toString(), color = Color.White,
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1.4f)) {
                            Text(stringResource(R.string.cust_outstanding_dues), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(InventoryLogic.formatMoney(
                                BusinessLogic.totalOutstanding(state.customers)),
                                color = Color.White, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                MessageBanner(state.error)
                if (state.error != null) Spacer(Modifier.height(12.dp))
                SearchField(query, { query = it }, stringResource(R.string.cust_search_hint))
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VexoraColors.ElectricBlue)
                }
                state.customers.isEmpty() -> EmptyBox(
                    if (canManage) stringResource(R.string.cust_no_customers_tap)
                    else stringResource(R.string.cust_no_customers)
                )
                visible.isEmpty() -> EmptyBox(stringResource(R.string.cust_no_match))
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.id }) { customer ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Color.White).clickable { onOpen(customer.id) }
                            .padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                    .background(VexoraColors.PrimaryGradient),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.People, contentDescription = null,
                                        tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.size(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(customer.name, style = MaterialTheme.typography.titleMedium,
                                        color = VexoraColors.Navy)
                                    Text(
                                        listOf(customer.phone, customer.city)
                                            .filter { it.isNotBlank() }.joinToString(" • ")
                                            .ifBlank { stringResource(R.string.cust_no_phone) },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VexoraColors.Muted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        if (customer.balance > 0.001) stringResource(R.string.sale_due_caps) else stringResource(R.string.common_clear_caps),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VexoraColors.Muted, fontWeight = FontWeight.Bold
                                    )
                                    Text(InventoryLogic.formatMoney(customer.balance),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (customer.balance > 0.001) DueRed else PaidGreen)
                                }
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
fun CustomerEditScreen(
    session: Session, viewModel: BusinessViewModel, customerId: String, onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val existing = state.customers.firstOrNull { it.id == customerId }
    val isNew = customerId == "new"
    var name by rememberSaveable(customerId) { mutableStateOf(existing?.name ?: "") }
    var phone by rememberSaveable(customerId) { mutableStateOf(existing?.phone ?: "") }
    var email by rememberSaveable(customerId) { mutableStateOf(existing?.email ?: "") }
    var address by rememberSaveable(customerId) { mutableStateOf(existing?.address ?: "") }
    var city by rememberSaveable(customerId) { mutableStateOf(existing?.city ?: "") }
    var stateName by rememberSaveable(customerId) { mutableStateOf(existing?.state ?: "") }
    var taxId by rememberSaveable(customerId) { mutableStateOf(existing?.taxId ?: "") }
    var opening by rememberSaveable(customerId) {
        mutableStateOf(existing?.let { InventoryLogic.formatQuantity(it.openingBalance) } ?: "")
    }
    var notes by rememberSaveable(customerId) { mutableStateOf(existing?.notes ?: "") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var openingError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(if (isNew) stringResource(R.string.cust_add_customer) else stringResource(R.string.cust_edit_customer),
            stringResource(R.string.module_customers_sub), onBack)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(state.error)
            VexoraTextField(name, { name = it; nameError = null }, stringResource(R.string.cust_customer_name_required), error = nameError)
            VexoraTextField(phone, { phone = it }, stringResource(R.string.common_phone_whatsapp),
                keyboardType = KeyboardType.Phone)
            VexoraTextField(email, { email = it }, stringResource(R.string.common_email), keyboardType = KeyboardType.Email)
            VexoraTextField(address, { address = it }, stringResource(R.string.common_address))
            VexoraTextField(city, { city = it }, stringResource(R.string.common_city))
            VexoraTextField(stateName, { stateName = it }, stringResource(R.string.common_state_province))
            VexoraTextField(
                taxId, { taxId = it },
                stringResource(R.string.tax_id_buyer_optional, TaxLogic.taxIdLabel(session.tenant.country))
            )
            VexoraTextField(opening, { opening = it; openingError = null },
                stringResource(R.string.cust_opening_balance), keyboardType = KeyboardType.Decimal, error = openingError)
            VexoraTextField(notes, { notes = it }, stringResource(R.string.common_notes))
            if (!isNew && existing != null) {
                Text(stringResource(R.string.cust_current_due, InventoryLogic.formatMoney(existing.balance)),
                    style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted)
            }
            GradientButton(
                text = if (isNew) stringResource(R.string.cust_save_customer) else stringResource(R.string.common_save_changes),
                loading = state.saving,
                onClick = {
                    val openingValue = if (opening.isBlank()) 0.0
                        else InventoryLogic.parseNonNegative(opening)
                    nameError = if (name.isBlank()) "Customer name is required." else null
                    openingError = if (openingValue == null)
                        "Opening balance must be a number of 0 or more." else null
                    if (nameError == null && openingValue != null) {
                        val balance = when {
                            existing == null -> openingValue
                            else -> existing.balance + (openingValue - existing.openingBalance)
                        }
                        viewModel.saveCustomer(
                            Customer(
                                id = existing?.id ?: "", tenantId = session.tenant.id,
                                name = name, phone = phone, email = email, address = address,
                                city = city, state = stateName, taxId = taxId,
                                openingBalance = openingValue, balance = balance,
                                notes = notes,
                                createdAtMillis = existing?.createdAtMillis ?: 0L,
                                createdByUid = existing?.createdByUid ?: ""
                            )
                        ) { onBack() }
                    }
                }
            )
            if (!isNew && existing != null) {
                GradientButton(
                    text = stringResource(R.string.cust_delete_customer), icon = Icons.Filled.Delete,
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(Color(0xFFB3261E), Color(0xFF8C1D18))
                    ),
                    onClick = { confirmDelete = true }
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.inv_delete_named_q, existing.name)) },
            text = {
                Text(
                    if (existing.balance > 0.001)
                        stringResource(R.string.cust_delete_due_note, InventoryLogic.formatMoney(existing.balance))
                    else stringResource(R.string.cust_delete_note2)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteCustomer(existing) { onBack() }
                }) { Text(stringResource(R.string.common_delete), color = DueRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
fun CustomerDetailScreen(
    session: Session, viewModel: BusinessViewModel, customerId: String,
    onBack: () -> Unit, onEdit: (String) -> Unit, onOpenSale: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val customer = state.customers.firstOrNull { it.id == customerId }
    val canManage = RolePermissions.has(session.profile.role, Permission.CREATE_SALES)
    var showPayment by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(customer?.name ?: stringResource(R.string.cust_customer), stringResource(R.string.cust_ledger_history), onBack)
        if (customer == null) {
            if (state.loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VexoraColors.ElectricBlue)
            } else EmptyBox(stringResource(R.string.cust_not_found))
            return@Column
        }
        val customerSales = state.sales.filter { it.customerId == customer.id }
        val customerPayments = state.payments.filter { it.customerId == customer.id }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                MessageBanner(state.error)
                MessageBanner(state.info, isError = false)
            }
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(VexoraColors.HeroGradient).padding(18.dp)) {
                    Column {
                        Text(customer.name, color = Color.White,
                            style = MaterialTheme.typography.titleLarge)
                        Text(
                            listOf(customer.phone, customer.email, customer.city)
                                .filter { it.isNotBlank() }.joinToString(" • "),
                            color = VexoraColors.Silver,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (customer.address.isNotBlank()) {
                            Text(customer.address, color = VexoraColors.Silver,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        if (customer.state.isNotBlank() || customer.taxId.isNotBlank()) {
                            Text(
                                listOf(
                                    customer.state,
                                    if (customer.taxId.isNotBlank())
                                        stringResource(
                                            R.string.tax_id_value,
                                            TaxLogic.taxIdLabel(session.tenant.country), customer.taxId
                                        )
                                    else ""
                                ).filter { it.isNotBlank() }.joinToString(" • "),
                                color = VexoraColors.Silver,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.cust_outstanding_due), color = VexoraColors.Silver,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(InventoryLogic.formatMoney(customer.balance),
                            color = if (customer.balance > 0.001) Color(0xFFFFB4A2) else Color(0xFF9BE7B4),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (canManage) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) {
                            GradientButton(stringResource(R.string.cust_record_payment), onClick = { showPayment = true })
                        }
                        Box(Modifier.weight(1f)) {
                            GradientButton(stringResource(R.string.common_edit), onClick = { onEdit(customer.id) },
                                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(VexoraColors.Navy, Color(0xFF0A2E63))
                                ))
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.cust_sales_history), style = MaterialTheme.typography.titleMedium,
                    color = VexoraColors.Navy)
            }
            if (customerSales.isEmpty()) {
                item { EmptyBox(stringResource(R.string.cust_no_sales)) }
            } else {
                items(customerSales, key = { it.id }) { sale ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).clickable { onOpenSale(sale.id) }
                        .padding(16.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(sale.invoiceNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(formatDate(sale.createdAtMillis) +
                                    if (sale.isVoid) " " + stringResource(R.string.sale_void_marker) else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (sale.isVoid) DueRed else VexoraColors.Muted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(InventoryLogic.formatMoney(sale.total),
                                    fontWeight = FontWeight.Bold, color = VexoraColors.Ink)
                                if (sale.dueAmount > 0.001 && !sale.isVoid) {
                                    Text(stringResource(R.string.sale_due_value, InventoryLogic.formatMoney(sale.dueAmount)),
                                        color = DueRed, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.cust_payments), style = MaterialTheme.typography.titleMedium,
                    color = VexoraColors.Navy)
            }
            if (customerPayments.isEmpty()) {
                item { EmptyBox(stringResource(R.string.cust_no_payments)) }
            } else {
                items(customerPayments, key = { it.id }) { payment ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).padding(16.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(payment.method, style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(formatDate(payment.createdAtMillis) +
                                    if (payment.note.isNotBlank()) " • ${payment.note}" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted)
                            }
                            Text("- ${InventoryLogic.formatMoney(payment.amount)}",
                                fontWeight = FontWeight.Bold, color = PaidGreen)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showPayment && customer != null) {
        var amount by rememberSaveable { mutableStateOf("") }
        var method by rememberSaveable { mutableStateOf("Cash") }
        var note by rememberSaveable { mutableStateOf("") }
        var amountError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPayment = false },
            title = { Text(stringResource(R.string.cust_record_payment)) },
            text = {
                Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.cust_due_value, InventoryLogic.formatMoney(customer.balance)),
                        color = VexoraColors.Muted)
                    VexoraTextField(amount, { amount = it; amountError = null },
                        stringResource(R.string.cust_amount_required), keyboardType = KeyboardType.Decimal, error = amountError)
                    SearchableSelectField(method, stringResource(R.string.common_method), BusinessLogic.PAYMENT_METHODS,
                        onSelect = { method = it })
                    VexoraTextField(note, { note = it }, stringResource(R.string.common_note))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = InventoryLogic.parseNonNegative(amount)
                    if (value == null || value <= 0) {
                        amountError = "Enter an amount more than 0."
                    } else {
                        showPayment = false
                        viewModel.recordPayment(customer, value, method, note) {}
                    }
                }) { Text(stringResource(R.string.cust_save_payment)) }
            },
            dismissButton = {
                TextButton(onClick = { showPayment = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
