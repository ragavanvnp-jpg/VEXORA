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
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.Supplier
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
import com.vexora.app.ui.components.formatDateTime
import com.vexora.app.ui.components.localizedPaymentMethod
import com.vexora.app.ui.theme.VexoraColors

private val DueRed = Color(0xFFC62828)
private val PaidGreen = Color(0xFF1B7A43)

/** Purchases & Suppliers module (v1.6.0). */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseListScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onNewPurchase: () -> Unit,
    onOpenPurchase: (String) -> Unit, onOpenSuppliers: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var todayOnly by rememberSaveable { mutableStateOf(true) }
    val canManage = RolePermissions.has(session.profile.role, Permission.MANAGE_PURCHASES)
    val dayStart = remember { BusinessLogic.dayStartMillis(System.currentTimeMillis()) }
    val visible = remember(state.purchases, query, todayOnly) {
        BusinessLogic.filterPurchases(state.purchases, query, if (todayOnly) dayStart else null)
    }
    Scaffold(
        containerColor = VexoraColors.Background,
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(onClick = onNewPurchase, containerColor = VexoraColors.ElectricBlue,
                    contentColor = Color.White) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.pur_new_purchase))
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ModuleTopBar(stringResource(R.string.module_purchases),
                stringResource(R.string.module_purchases_sub), onBack)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(VexoraColors.PrimaryGradient).padding(18.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.pur_total_suppliers), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(state.suppliers.size.toString(), color = Color.White,
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1.4f)) {
                            Text(stringResource(R.string.pur_total_payable), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(InventoryLogic.formatMoney(
                                BusinessLogic.totalPayable(state.suppliers)),
                                color = Color.White, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = stringResource(R.string.pur_suppliers),
                    icon = Icons.Filled.LocalShipping, onClick = onOpenSuppliers,
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(VexoraColors.Navy, Color(0xFF0A2E63))
                    )
                )
                Spacer(Modifier.height(14.dp))
                MessageBanner(state.error)
                if (state.error != null) Spacer(Modifier.height(12.dp))
                SearchField(query, { query = it }, stringResource(R.string.pur_search_hint))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = todayOnly, onClick = { todayOnly = true },
                        label = { Text(stringResource(R.string.pur_today)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VexoraColors.ElectricBlue,
                            selectedLabelColor = Color.White, containerColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = !todayOnly, onClick = { todayOnly = false },
                        label = { Text(stringResource(R.string.pur_all_purchases)) },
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
                    if (canManage) stringResource(R.string.pur_no_purchases_tap)
                    else stringResource(R.string.pur_no_purchases_here)
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.id }) { purchase ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Color.White).clickable { onOpenPurchase(purchase.id) }
                            .padding(18.dp)) {
                            Row {
                                Column(Modifier.weight(1f)) {
                                    Text(purchase.purchaseNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = VexoraColors.Navy)
                                    Text("${purchase.supplierName} • ${formatDate(purchase.createdAtMillis)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VexoraColors.Muted)
                                    Text(
                                        when {
                                            purchase.isVoid -> stringResource(R.string.sale_void_caps)
                                            purchase.dueAmount > 0.001 ->
                                                stringResource(R.string.pur_payable_caps_value,
                                                    InventoryLogic.formatMoney(purchase.dueAmount))
                                            else -> stringResource(R.string.pur_paid_method_caps,
                                                localizedPaymentMethod(purchase.paymentMethod))
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            purchase.isVoid -> DueRed
                                            purchase.dueAmount > 0.001 -> DueRed
                                            else -> PaidGreen
                                        }
                                    )
                                }
                                Text(InventoryLogic.formatMoney(purchase.total),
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
fun SupplierListScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onAdd: () -> Unit, onOpen: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val canManage = RolePermissions.has(session.profile.role, Permission.MANAGE_PURCHASES)
    val visible = remember(state.suppliers, query) {
        BusinessLogic.filterSuppliers(state.suppliers, query)
    }
    Scaffold(
        containerColor = VexoraColors.Background,
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(onClick = onAdd, containerColor = VexoraColors.ElectricBlue,
                    contentColor = Color.White) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.pur_add_supplier))
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ModuleTopBar(stringResource(R.string.pur_suppliers),
                stringResource(R.string.module_purchases_sub), onBack)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(VexoraColors.PrimaryGradient).padding(18.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.pur_total_suppliers), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(state.suppliers.size.toString(), color = Color.White,
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1.4f)) {
                            Text(stringResource(R.string.pur_total_payable), color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(InventoryLogic.formatMoney(
                                BusinessLogic.totalPayable(state.suppliers)),
                                color = Color.White, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                MessageBanner(state.error)
                if (state.error != null) Spacer(Modifier.height(12.dp))
                SearchField(query, { query = it }, stringResource(R.string.pur_search_supplier_hint))
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VexoraColors.ElectricBlue)
                }
                state.suppliers.isEmpty() -> EmptyBox(
                    if (canManage) stringResource(R.string.pur_no_suppliers_tap)
                    else stringResource(R.string.pur_no_suppliers)
                )
                visible.isEmpty() -> EmptyBox(stringResource(R.string.pur_no_supplier_match))
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.id }) { supplier ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Color.White).clickable { onOpen(supplier.id) }
                            .padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                    .background(VexoraColors.PrimaryGradient),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.LocalShipping, contentDescription = null,
                                        tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.size(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(supplier.name, style = MaterialTheme.typography.titleMedium,
                                        color = VexoraColors.Navy)
                                    Text(
                                        listOf(supplier.phone, supplier.email)
                                            .filter { it.isNotBlank() }.joinToString(" • ")
                                            .ifBlank { stringResource(R.string.cust_no_phone) },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VexoraColors.Muted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        if (supplier.balance > 0.001) stringResource(R.string.pur_payable)
                                        else stringResource(R.string.common_clear_caps),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VexoraColors.Muted, fontWeight = FontWeight.Bold
                                    )
                                    Text(InventoryLogic.formatMoney(supplier.balance),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (supplier.balance > 0.001) DueRed else PaidGreen)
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
fun SupplierEditScreen(
    session: Session, viewModel: BusinessViewModel, supplierId: String, onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val existing = state.suppliers.firstOrNull { it.id == supplierId }
    val isNew = supplierId == "new"
    var name by rememberSaveable(supplierId) { mutableStateOf(existing?.name ?: "") }
    var phone by rememberSaveable(supplierId) { mutableStateOf(existing?.phone ?: "") }
    var email by rememberSaveable(supplierId) { mutableStateOf(existing?.email ?: "") }
    var address by rememberSaveable(supplierId) { mutableStateOf(existing?.address ?: "") }
    var taxId by rememberSaveable(supplierId) { mutableStateOf(existing?.taxId ?: "") }
    var opening by rememberSaveable(supplierId) {
        mutableStateOf(existing?.let { InventoryLogic.formatQuantity(it.openingBalance) } ?: "")
    }
    var notes by rememberSaveable(supplierId) { mutableStateOf(existing?.notes ?: "") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var openingError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(if (isNew) stringResource(R.string.pur_add_supplier)
            else stringResource(R.string.pur_edit_supplier),
            stringResource(R.string.module_purchases_sub), onBack)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(state.error)
            VexoraTextField(name, { name = it; nameError = null },
                stringResource(R.string.pur_supplier_name_required), error = nameError)
            VexoraTextField(phone, { phone = it }, stringResource(R.string.common_phone_whatsapp),
                keyboardType = KeyboardType.Phone)
            VexoraTextField(email, { email = it }, stringResource(R.string.common_email),
                keyboardType = KeyboardType.Email)
            VexoraTextField(address, { address = it }, stringResource(R.string.common_address))
            VexoraTextField(
                taxId, { taxId = it },
                stringResource(R.string.tax_id_buyer_optional, TaxLogic.taxIdLabel(session.tenant.country))
            )
            VexoraTextField(opening, { opening = it; openingError = null },
                stringResource(R.string.pur_opening_payable),
                keyboardType = KeyboardType.Decimal, error = openingError)
            VexoraTextField(notes, { notes = it }, stringResource(R.string.common_notes))
            if (!isNew && existing != null) {
                Text(stringResource(R.string.pur_current_payable,
                    InventoryLogic.formatMoney(existing.balance)),
                    style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted)
            }
            GradientButton(
                text = if (isNew) stringResource(R.string.pur_save_supplier)
                else stringResource(R.string.common_save_changes),
                loading = state.saving,
                onClick = {
                    val openingValue = if (opening.isBlank()) 0.0
                        else InventoryLogic.parseNonNegative(opening)
                    nameError = if (name.isBlank()) "Supplier name is required." else null
                    openingError = if (openingValue == null)
                        "Opening payable must be a number of 0 or more." else null
                    if (nameError == null && openingValue != null) {
                        val balance = when {
                            existing == null -> openingValue
                            else -> existing.balance + (openingValue - existing.openingBalance)
                        }
                        viewModel.saveSupplier(
                            Supplier(
                                id = existing?.id ?: "", tenantId = session.tenant.id,
                                name = name, phone = phone, email = email, address = address,
                                taxId = taxId, openingBalance = openingValue, balance = balance,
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
                    text = stringResource(R.string.pur_delete_supplier), icon = Icons.Filled.Delete,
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
                        stringResource(R.string.pur_delete_payable_note,
                            InventoryLogic.formatMoney(existing.balance))
                    else stringResource(R.string.pur_delete_note)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteSupplier(existing) { onBack() }
                }) { Text(stringResource(R.string.common_delete), color = DueRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
fun SupplierDetailScreen(
    session: Session, viewModel: BusinessViewModel, supplierId: String,
    onBack: () -> Unit, onEdit: (String) -> Unit, onOpenPurchase: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val supplier = state.suppliers.firstOrNull { it.id == supplierId }
    val canManage = RolePermissions.has(session.profile.role, Permission.MANAGE_PURCHASES)
    var showPayment by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(supplier?.name ?: stringResource(R.string.pur_supplier),
            stringResource(R.string.pur_purchase_history), onBack)
        if (supplier == null) {
            if (state.loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VexoraColors.ElectricBlue)
            } else EmptyBox(stringResource(R.string.pur_supplier_not_found))
            return@Column
        }
        val supplierPurchases = state.purchases.filter { it.supplierId == supplier.id }
        val supplierPayments = state.supplierPayments.filter { it.supplierId == supplier.id }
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
                        Text(supplier.name, color = Color.White,
                            style = MaterialTheme.typography.titleLarge)
                        Text(
                            listOf(supplier.phone, supplier.email)
                                .filter { it.isNotBlank() }.joinToString(" • "),
                            color = VexoraColors.Silver,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (supplier.address.isNotBlank()) {
                            Text(supplier.address, color = VexoraColors.Silver,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        if (supplier.taxId.isNotBlank()) {
                            Text(
                                stringResource(
                                    R.string.tax_id_value,
                                    TaxLogic.taxIdLabel(session.tenant.country), supplier.taxId
                                ),
                                color = VexoraColors.Silver,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.pur_payable), color = VexoraColors.Silver,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(InventoryLogic.formatMoney(supplier.balance),
                            color = if (supplier.balance > 0.001) Color(0xFFFFB4A2)
                            else Color(0xFF9BE7B4),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (canManage) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) {
                            GradientButton(stringResource(R.string.pur_record_payment),
                                onClick = { showPayment = true })
                        }
                        Box(Modifier.weight(1f)) {
                            GradientButton(stringResource(R.string.common_edit),
                                onClick = { onEdit(supplier.id) },
                                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(VexoraColors.Navy, Color(0xFF0A2E63))
                                ))
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.pur_purchase_history),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            }
            if (supplierPurchases.isEmpty()) {
                item { EmptyBox(stringResource(R.string.pur_no_purchases_supplier)) }
            } else {
                items(supplierPurchases, key = { it.id }) { purchase ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).clickable { onOpenPurchase(purchase.id) }
                        .padding(16.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(purchase.purchaseNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(formatDate(purchase.createdAtMillis) +
                                    if (purchase.isVoid) " " + stringResource(R.string.sale_void_marker) else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (purchase.isVoid) DueRed else VexoraColors.Muted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(InventoryLogic.formatMoney(purchase.total),
                                    fontWeight = FontWeight.Bold, color = VexoraColors.Ink)
                                if (purchase.dueAmount > 0.001 && !purchase.isVoid) {
                                    Text(stringResource(R.string.pur_payable_value,
                                        InventoryLogic.formatMoney(purchase.dueAmount)),
                                        color = DueRed, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.pur_payments),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            }
            if (supplierPayments.isEmpty()) {
                item { EmptyBox(stringResource(R.string.pur_no_payments)) }
            } else {
                items(supplierPayments, key = { it.id }) { payment ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).padding(16.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(localizedPaymentMethod(payment.method),
                                    style = MaterialTheme.typography.titleMedium,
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

    if (showPayment && supplier != null) {
        var amount by rememberSaveable { mutableStateOf("") }
        var method by rememberSaveable { mutableStateOf("Cash") }
        var note by rememberSaveable { mutableStateOf("") }
        var amountError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPayment = false },
            title = { Text(stringResource(R.string.pur_record_payment)) },
            text = {
                Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.pur_payable_value,
                        InventoryLogic.formatMoney(supplier.balance)),
                        color = VexoraColors.Muted)
                    VexoraTextField(amount, { amount = it; amountError = null },
                        stringResource(R.string.pur_amount_required),
                        keyboardType = KeyboardType.Decimal, error = amountError)
                    SearchableSelectField(method, stringResource(R.string.common_method),
                        BusinessLogic.PAYMENT_METHODS, onSelect = { method = it })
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
                        viewModel.recordSupplierPayment(supplier, value, method, note) {}
                    }
                }) { Text(stringResource(R.string.pur_save_payment)) }
            },
            dismissButton = {
                TextButton(onClick = { showPayment = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewPurchaseScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onSaved: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var supplierId by rememberSaveable { mutableStateOf("") }
    var itemQuery by rememberSaveable { mutableStateOf("") }
    var lines by remember { mutableStateOf<List<SaleLine>>(emptyList()) }
    var discountText by rememberSaveable { mutableStateOf("") }
    var discountIsPercent by rememberSaveable { mutableStateOf(false) }
    var applyTax by rememberSaveable(session.tenant.id) {
        mutableStateOf(session.tenant.hasTaxNumber)
    }
    var paidText by rememberSaveable { mutableStateOf("") }
    var paidTouched by rememberSaveable { mutableStateOf(false) }
    var method by rememberSaveable { mutableStateOf("Cash") }
    var localError by remember { mutableStateOf<String?>(null) }
    var showQuickAdd by remember { mutableStateOf(false) }

    val supplier: Supplier? = state.suppliers.firstOrNull { it.id == supplierId }
    val subtotal = lines.sumOf { it.lineTotal }
    val discountInput = InventoryLogic.parseNonNegative(discountText) ?: 0.0
    val discount = if (discountIsPercent)
        BusinessLogic.discountFromPercent(subtotal, discountInput) else discountInput
    val taxOn = applyTax && session.tenant.hasTaxNumber
    val totals = BusinessLogic.saleTotals(lines, discount, taxOn)
    val taxRows: List<Pair<String, Double>> = when {
        totals.taxAmount <= 0 -> emptyList()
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

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(stringResource(R.string.pur_new_purchase),
            stringResource(R.string.pur_stock_in_note), onBack)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(localError ?: state.error)

            SearchableSelectField(
                value = supplier?.name ?: "",
                label = stringResource(R.string.pur_supplier),
                options = state.suppliers.map { it.name },
                placeholder = stringResource(R.string.pur_select_supplier),
                onSelect = { picked ->
                    supplierId = state.suppliers.firstOrNull { it.name == picked }?.id ?: ""
                    localError = null
                }
            )
            TextButton(onClick = { showQuickAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.pur_quick_add_supplier))
            }
            if (supplier != null && supplier.balance > 0.001) {
                Text(stringResource(R.string.pur_existing_payable,
                    InventoryLogic.formatMoney(supplier.balance)),
                    color = DueRed, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold)
            }

            Text(stringResource(R.string.pur_add_items),
                style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            SearchField(itemQuery, { itemQuery = it }, stringResource(R.string.pur_search_item))
            if (state.items.isEmpty()) {
                Text(stringResource(R.string.sale_inventory_empty),
                    color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                matchingItems.forEach { item ->
                    val inCart = lines.firstOrNull { it.itemId == item.id }
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color.White).clickable {
                            lines = if (inCart == null) {
                                lines + SaleLine(
                                    item.id, item.name, item.unit, 1.0, item.costPrice,
                                    taxRate = item.effectiveTaxRate(session.tenant.defaultTaxRate)
                                )
                            } else {
                                lines.map {
                                    if (it.itemId == item.id) it.copy(quantity = it.quantity + 1) else it
                                }
                            }
                            localError = null
                        }.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(
                                    stringResource(R.string.inv_stock_qty,
                                        InventoryLogic.formatQuantity(item.quantity), item.unit) +
                                        " • " + stringResource(R.string.pur_cost_price) +
                                        " ${InventoryLogic.formatMoney(item.costPrice)}" +
                                        if (session.tenant.hasTaxNumber)
                                            " • " + TaxLogic.rateLabel(
                                                session.tenant.country,
                                                item.effectiveTaxRate(session.tenant.defaultTaxRate)
                                            )
                                        else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted
                                )
                            }
                            if (inCart != null) {
                                Text("x${InventoryLogic.formatQuantity(inCart.quantity)}",
                                    fontWeight = FontWeight.Bold, color = VexoraColors.ElectricBlue)
                                Spacer(Modifier.size(8.dp))
                            }
                            Icon(Icons.Filled.Add,
                                contentDescription = stringResource(R.string.sale_add_named, item.name),
                                tint = VexoraColors.ElectricBlue)
                        }
                    }
                }
            }

            if (lines.isNotEmpty()) {
                Text(stringResource(R.string.pur_purchase_items),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                totals.lines.forEach { line ->
                    PurchaseCartLineRow(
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
                if (discountIsPercent) stringResource(R.string.sale_discount_percent)
                else stringResource(R.string.sale_discount_amount),
                keyboardType = KeyboardType.Decimal)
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
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.sale_apply_tax,
                                TaxLogic.taxName(session.tenant.country)),
                            style = MaterialTheme.typography.titleMedium,
                            color = VexoraColors.Navy
                        )
                        Text(
                            if (session.tenant.hasTaxNumber)
                                stringResource(R.string.sale_tax_per_item_note)
                            else stringResource(R.string.tax_off_enable_note),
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

            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PurchaseTotalRow(stringResource(R.string.common_subtotal), totals.subtotal)
                    if (totals.discount > 0)
                        PurchaseTotalRow(stringResource(R.string.common_discount), -totals.discount)
                    taxRows.forEach { (label, amount) -> PurchaseTotalRow(label, amount) }
                    Row {
                        Text(stringResource(R.string.sale_grand_total), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy,
                            fontWeight = FontWeight.Bold)
                        Text(InventoryLogic.formatMoney(totals.total),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = VexoraColors.Navy)
                    }
                    if (due > 0.001) {
                        Row {
                            Text(stringResource(R.string.pur_balance_payable), Modifier.weight(1f),
                                color = DueRed, fontWeight = FontWeight.Bold)
                            Text(InventoryLogic.formatMoney(due), color = DueRed,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            SearchableSelectField(method, stringResource(R.string.cust_payment_method),
                BusinessLogic.PAYMENT_METHODS, onSelect = { method = it })
            VexoraTextField(
                value = if (!paidTouched) InventoryLogic.formatQuantity(totals.total) else paidText,
                onValueChange = { paidText = it; paidTouched = true },
                label = stringResource(R.string.sale_paid_amount),
                keyboardType = KeyboardType.Decimal
            )

            GradientButton(
                text = stringResource(R.string.pur_save_purchase,
                    InventoryLogic.formatMoney(totals.total)),
                loading = state.saving,
                onClick = {
                    val problem = BusinessLogic.validatePurchase(
                        lines, totals.total, paid, supplier != null
                    )
                    if (problem != null || supplier == null) {
                        localError = problem ?: "Select a supplier for this purchase."
                    } else {
                        localError = null
                        viewModel.createPurchase(
                            supplier, lines, discount, taxOn, paid, method
                        ) { purchase -> onSaved(purchase.id) }
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showQuickAdd) {
        var quickName by rememberSaveable { mutableStateOf("") }
        var quickPhone by rememberSaveable { mutableStateOf("") }
        var quickError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showQuickAdd = false },
            title = { Text(stringResource(R.string.pur_quick_add_supplier)) },
            text = {
                Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VexoraTextField(quickName, { quickName = it; quickError = null },
                        stringResource(R.string.pur_supplier_name_required), error = quickError)
                    VexoraTextField(quickPhone, { quickPhone = it },
                        stringResource(R.string.common_phone_whatsapp),
                        keyboardType = KeyboardType.Phone)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (quickName.isBlank()) {
                        quickError = "Supplier name is required."
                    } else {
                        showQuickAdd = false
                        viewModel.saveSupplier(
                            Supplier(
                                id = "", tenantId = session.tenant.id,
                                name = quickName, phone = quickPhone
                            )
                        ) { saved -> supplierId = saved.id }
                    }
                }) { Text(stringResource(R.string.pur_save_supplier)) }
            },
            dismissButton = {
                TextButton(onClick = { showQuickAdd = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun PurchaseTotalRow(label: String, value: Double) {
    Row {
        Text(label, Modifier.weight(1f), color = VexoraColors.Muted,
            style = MaterialTheme.typography.bodyMedium)
        Text(InventoryLogic.formatMoney(value), color = VexoraColors.Ink,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PurchaseCartLineRow(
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
                    Icon(Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.sale_remove_named, line.itemName),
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
                    }, stringResource(R.string.sale_qty_unit, line.unit),
                        keyboardType = KeyboardType.Decimal)
                }
                IconButton(onClick = { onQty(line.quantity + 1) }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.common_more),
                        tint = VexoraColors.ElectricBlue)
                }
                Box(Modifier.weight(1f)) {
                    VexoraTextField(priceText, {
                        priceText = it
                        InventoryLogic.parseNonNegative(it)?.let(onPrice)
                    }, stringResource(R.string.pur_cost_price), keyboardType = KeyboardType.Decimal)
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
                        }, stringResource(R.string.tax_percent_suffix, taxLabel),
                            keyboardType = KeyboardType.Decimal)
                    }
                    Text(
                        stringResource(R.string.common_label_amount, taxLabel,
                            InventoryLogic.formatMoney(line.taxAmount)),
                        Modifier.weight(1f), color = VexoraColors.Muted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun PurchaseDetailScreen(
    session: Session, viewModel: BusinessViewModel, purchaseId: String, onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val purchase = state.purchases.firstOrNull { it.id == purchaseId }
    var confirmVoid by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(purchase?.purchaseNumber ?: stringResource(R.string.module_purchases),
            stringResource(R.string.pur_purchase_details), onBack)
        if (purchase == null) {
            if (state.loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VexoraColors.ElectricBlue)
            } else EmptyBox(stringResource(R.string.pur_purchase_not_found))
            return@Column
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(state.error)
            MessageBanner(state.info, isError = false)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row {
                        Text(purchase.purchaseNumber, Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge, color = VexoraColors.Navy)
                        Text(
                            when {
                                purchase.isVoid -> stringResource(R.string.sale_void_caps)
                                purchase.dueAmount > 0.001 -> stringResource(R.string.pur_payable)
                                else -> stringResource(R.string.sale_paid_caps)
                            },
                            fontWeight = FontWeight.Bold,
                            color = if (purchase.isVoid || purchase.dueAmount > 0.001)
                                DueRed else PaidGreen
                        )
                    }
                    Text(purchase.supplierName + " • " + formatDateTime(purchase.createdAtMillis),
                        color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium)
                    if (purchase.taxApplied && purchase.supplierTaxId.isNotBlank()) {
                        Text(
                            stringResource(R.string.tax_id_value,
                                TaxLogic.taxIdLabel(session.tenant.country), purchase.supplierTaxId),
                            color = VexoraColors.Muted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (purchase.createdByName.isNotBlank()) {
                        Text(stringResource(R.string.pur_purchased_by, purchase.createdByName),
                            color = VexoraColors.Muted,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    purchase.lines.forEach { line ->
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
                    PurchaseTotalRow(stringResource(R.string.common_subtotal), purchase.subtotal)
                    if (purchase.discount > 0)
                        PurchaseTotalRow(stringResource(R.string.common_discount), -purchase.discount)
                    TaxLogic.taxBreakupLines(purchase, session.tenant)
                        .forEach { (label, amount) -> PurchaseTotalRow(label, amount) }
                    Row {
                        Text(stringResource(R.string.common_total), Modifier.weight(1f),
                            fontWeight = FontWeight.Bold, color = VexoraColors.Navy)
                        Text(InventoryLogic.formatMoney(purchase.total),
                            fontWeight = FontWeight.Bold, color = VexoraColors.Navy)
                    }
                    PurchaseTotalRow(
                        stringResource(R.string.pur_paid_method,
                            localizedPaymentMethod(purchase.paymentMethod)),
                        purchase.paidAmount
                    )
                    if (purchase.dueAmount > 0.001) {
                        Row {
                            Text(stringResource(R.string.pur_balance_payable), Modifier.weight(1f),
                                color = DueRed, fontWeight = FontWeight.Bold)
                            Text(InventoryLogic.formatMoney(purchase.dueAmount), color = DueRed,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (!purchase.isVoid && BusinessLogic.canVoidSale(session.profile.role)) {
                GradientButton(
                    text = stringResource(R.string.pur_void_purchase), icon = Icons.Filled.Delete,
                    loading = state.saving,
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(Color(0xFFB3261E), Color(0xFF8C1D18))
                    ),
                    onClick = { confirmVoid = true }
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmVoid && purchase != null) {
        AlertDialog(
            onDismissRequest = { confirmVoid = false },
            title = { Text(stringResource(R.string.pur_void_q, purchase.purchaseNumber)) },
            text = { Text(stringResource(R.string.pur_void_note)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmVoid = false
                    viewModel.voidPurchase(purchase)
                }) { Text(stringResource(R.string.pur_void_purchase), color = DueRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmVoid = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
