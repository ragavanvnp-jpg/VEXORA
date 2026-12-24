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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.ui.InventoryViewModel
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.SearchableSelectField
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.components.rememberBarcodeScanner
import com.vexora.app.ui.theme.VexoraColors

@Composable
private fun InventoryTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().background(VexoraColors.HeroGradient)
            .padding(horizontal = 12.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back),
                    tint = Color.White
                )
            }
            Column {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, color = VexoraColors.Silver,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryListScreen(
    session: Session,
    viewModel: InventoryViewModel,
    onBack: () -> Unit,
    onAddItem: () -> Unit,
    onEditItem: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var expiringOnly by rememberSaveable { mutableStateOf(false) }
    var adjustItem by remember { mutableStateOf<InventoryItem?>(null) }

    val categories = remember(state.items) { InventoryLogic.categories(state.items) }
    val nowMillis = remember { System.currentTimeMillis() }
    val visible = remember(state.items, query, category, expiringOnly) {
        val filtered = InventoryLogic.filter(state.items, query, category)
        if (expiringOnly) filtered.filter { it.isExpiringSoon(nowMillis) }
            .sortedBy { it.expiryDateMillis }
        else filtered
    }

    Scaffold(
        containerColor = VexoraColors.Background,
        floatingActionButton = {
            if (state.canManage) {
                FloatingActionButton(
                    onClick = onAddItem,
                    containerColor = VexoraColors.ElectricBlue,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.inv_add_item))
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            InventoryTopBar(
                title = stringResource(R.string.module_inventory),
                subtitle = if (session.isPreview) stringResource(R.string.inv_preview_stock)
                    else stringResource(R.string.inv_cloud_stock, session.tenant.name),
                onBack = onBack
            )

            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                // Summary header
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(VexoraColors.PrimaryGradient).padding(18.dp)
                ) {
                    Row(Modifier.fillMaxWidth()) {
                        SummaryStat(stringResource(R.string.inv_total_items), state.items.size.toString(), Modifier.weight(1f))
                        SummaryStat(
                            stringResource(R.string.inv_stock_value),
                            InventoryLogic.formatMoney(InventoryLogic.totalStockValue(state.items)),
                            Modifier.weight(1.4f)
                        )
                        SummaryStat(
                            stringResource(R.string.inv_low_stock),
                            InventoryLogic.lowStockCount(state.items).toString(),
                            Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))

                MessageBanner(state.error, isError = true)
                if (state.error != null) Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.inv_search_hint), color = VexoraColors.Muted) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null,
                            tint = VexoraColors.ElectricBlue)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = VexoraColors.Ink),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = VexoraColors.Ink,
                        unfocusedTextColor = VexoraColors.Ink,
                        cursorColor = VexoraColors.ElectricBlue,
                        focusedBorderColor = VexoraColors.ElectricBlue,
                        unfocusedBorderColor = VexoraColors.Muted,
                        unfocusedContainerColor = Color.White,
                        focusedContainerColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                val scanBarcode = rememberBarcodeScanner { code -> query = code }
                Spacer(Modifier.height(10.dp))
                GradientButton(
                    text = stringResource(R.string.scan_barcode),
                    onClick = scanBarcode
                )
                if (true) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = category == null,
                            onClick = { category = null },
                            label = { Text(stringResource(R.string.common_all)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VexoraColors.ElectricBlue,
                                selectedLabelColor = Color.White,
                                containerColor = Color.White
                            )
                        )
                        FilterChip(
                            selected = expiringOnly,
                            onClick = { expiringOnly = !expiringOnly },
                            label = { Text(stringResource(R.string.inv_expiring_soon)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFC62828),
                                selectedLabelColor = Color.White,
                                containerColor = Color.White
                            )
                        )
                        categories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = if (category == cat) null else cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VexoraColors.ElectricBlue,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VexoraColors.ElectricBlue)
                }
                state.items.isEmpty() -> EmptyInventory(
                    canManage = state.canManage, onAddItem = onAddItem
                )
                visible.isEmpty() -> Box(
                    Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.inv_no_match),
                        style = MaterialTheme.typography.bodyLarge, color = VexoraColors.Muted
                    )
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.id }) { item ->
                        InventoryRow(
                            item = item,
                            taxText = if (session.tenant.hasTaxNumber)
                                TaxLogic.rateLabel(
                                    session.tenant.country,
                                    item.effectiveTaxRate(session.tenant.defaultTaxRate)
                                )
                            else "",
                            canManage = state.canManage,
                            onClick = { if (state.canManage) onEditItem(item.id) },
                            onQuickAdjust = { delta -> viewModel.adjustStock(item.id, delta) },
                            onAdjust = { adjustItem = item }
                        )
                    }
                    item { Spacer(Modifier.height(76.dp)) }
                }
            }
        }
    }

    adjustItem?.let { item ->
        AdjustStockDialog(
            item = item,
            onDismiss = { adjustItem = null },
            onConfirm = { delta ->
                viewModel.adjustStock(item.id, delta)
                adjustItem = null
            }
        )
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(label, color = VexoraColors.Chrome, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyInventory(canManage: Boolean, onAddItem: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(76.dp).clip(RoundedCornerShape(22.dp))
                .background(VexoraColors.PrimaryGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Inventory2, contentDescription = null,
                tint = Color.White, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.inv_no_items), style = MaterialTheme.typography.titleLarge, color = VexoraColors.Navy)
        Spacer(Modifier.height(8.dp))
        Text(
            if (canManage) stringResource(R.string.inv_add_first)
                else stringResource(R.string.inv_no_items_sub),
            style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
        )
        if (canManage) {
            Spacer(Modifier.height(22.dp))
            GradientButton(stringResource(R.string.inv_add_item_title), onClick = onAddItem, icon = Icons.Filled.Add)
        }
    }
}

@Composable
private fun InventoryRow(
    item: InventoryItem,
    taxText: String = "",
    canManage: Boolean,
    onClick: () -> Unit,
    onQuickAdjust: (Double) -> Unit,
    onAdjust: () -> Unit
) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .clickable(enabled = canManage) { onClick() }
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium,
                        color = VexoraColors.Navy)
                    Text(
                        listOf(item.category, item.sku)
                            .filter { it.isNotBlank() }.joinToString("  •  "),
                        style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.inv_sale_price_value, InventoryLogic.formatMoney(item.salePrice)) +
                            "  " + stringResource(R.string.inv_cost_value, InventoryLogic.formatMoney(item.costPrice)) +
                            if (taxText.isNotBlank()) "  •  $taxText" else "",
                        style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Ink
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${InventoryLogic.formatQuantity(item.quantity)} ${item.unit}",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (item.isLowStock) VexoraColors.Orange else VexoraColors.ElectricBlue
                    )
                    Text(stringResource(R.string.inv_in_stock), fontSize = 11.sp, color = VexoraColors.Muted,
                        fontWeight = FontWeight.Bold)
                }
            }
            if (item.isLowStock) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Color(0xFFFFF1E0))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null,
                        tint = VexoraColors.Orange, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(R.string.inv_low_stock_alert, InventoryLogic.formatQuantity(item.lowStockAlert), item.unit),
                        fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF9A5200)
                    )
                }
            }
            if (item.expiryDateMillis > 0) {
                val now = remember { System.currentTimeMillis() }
                val expired = item.isExpired(now)
                val soon = item.isExpiringSoon(now)
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(
                            when {
                                expired -> Color(0xFFFFE9E9)
                                soon -> Color(0xFFFFF1E0)
                                else -> Color(0xFFE6F0FF)
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null,
                        tint = when {
                            expired -> Color(0xFFC62828)
                            soon -> VexoraColors.Orange
                            else -> VexoraColors.ElectricBlue
                        },
                        modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        (when {
                            expired -> stringResource(R.string.inv_expired_caps) + " • "
                            soon -> stringResource(R.string.inv_expiring_soon_caps) + " • "
                            else -> ""
                        }) + stringResource(
                            R.string.inv_expires_on,
                            com.vexora.app.ui.components.formatDate(item.expiryDateMillis)
                        ),
                        fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        color = when {
                            expired -> Color(0xFF9B1C1C)
                            soon -> Color(0xFF9A5200)
                            else -> VexoraColors.ElectricBlue
                        }
                    )
                }
            }
            if (canManage) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuickAdjustButton(Icons.Filled.Remove, stringResource(R.string.inv_remove_one)) { onQuickAdjust(-1.0) }
                    Spacer(Modifier.size(10.dp))
                    QuickAdjustButton(Icons.Filled.Add, stringResource(R.string.inv_add_one)) { onQuickAdjust(1.0) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onAdjust) {
                        Text(stringResource(R.string.inv_adjust_stock), color = VexoraColors.ElectricBlue,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAdjustButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFE6F0FF))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = VexoraColors.ElectricBlue)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdjustStockDialog(
    item: InventoryItem,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var addMode by rememberSaveable { mutableStateOf(true) }
    var amount by rememberSaveable { mutableStateOf("") }
    val parsed = InventoryLogic.parseNonNegative(amount)
    val delta = if (parsed == null) 0.0 else if (addMode) parsed else -parsed
    val newQty = InventoryLogic.adjustedQuantity(item.quantity, delta)
    val invalid = parsed == null || parsed == 0.0 ||
        (!addMode && parsed > item.quantity)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.inv_adjust_stock), color = VexoraColors.Navy) },
        text = {
            Column {
                Text(
                    stringResource(R.string.inv_item_current, item.name, InventoryLogic.formatQuantity(item.quantity), item.unit),
                    style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = addMode, onClick = { addMode = true },
                        label = { Text(stringResource(R.string.inv_add_stock)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VexoraColors.ElectricBlue,
                            selectedLabelColor = Color.White, containerColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = !addMode, onClick = { addMode = false },
                        label = { Text(stringResource(R.string.inv_remove_stock)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VexoraColors.Orange,
                            selectedLabelColor = Color.White, containerColor = Color.White
                        )
                    )
                }
                Spacer(Modifier.height(14.dp))
                VexoraTextField(
                    value = amount, onValueChange = { amount = it },
                    label = stringResource(R.string.sale_quantity_unit, item.unit),
                    keyboardType = KeyboardType.Decimal,
                    error = when {
                        amount.isBlank() -> null
                        parsed == null || parsed == 0.0 -> "Enter a quantity above 0."
                        !addMode && parsed > item.quantity ->
                            stringResource(R.string.inv_cannot_remove_more)
                        else -> null
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.inv_new_stock, InventoryLogic.formatQuantity(newQty), item.unit),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(delta) }, enabled = !invalid) {
                Text(stringResource(R.string.common_save), color = VexoraColors.ElectricBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel), color = VexoraColors.Muted, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp)
    )
}

/**
 * Add (itemId == "new") or edit an inventory item. Field state is filled once
 * from the existing item, so real-time list updates never overwrite typing.
 */
@Composable
fun InventoryEditScreen(
    session: Session,
    viewModel: InventoryViewModel,
    itemId: String,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val isNew = itemId == "new"
    val existing = if (isNew) null else viewModel.itemById(itemId)

    var name by rememberSaveable(itemId) { mutableStateOf("") }
    var sku by rememberSaveable(itemId) { mutableStateOf("") }
    var category by rememberSaveable(itemId) { mutableStateOf("") }
    var unit by rememberSaveable(itemId) { mutableStateOf("pcs") }
    var quantity by rememberSaveable(itemId) { mutableStateOf("") }
    var costPrice by rememberSaveable(itemId) { mutableStateOf("") }
    var salePrice by rememberSaveable(itemId) { mutableStateOf("") }
    var lowStockAlert by rememberSaveable(itemId) { mutableStateOf("") }
    var taxRate by rememberSaveable(itemId) {
        mutableStateOf(
            InventoryLogic.formatQuantity(session.tenant.defaultTaxRate)
        )
    }
    var notes by rememberSaveable(itemId) { mutableStateOf("") }
    var barcode by rememberSaveable(itemId) { mutableStateOf("") }
    var wholesalePrice by rememberSaveable(itemId) { mutableStateOf("") }
    var favourite by rememberSaveable(itemId) { mutableStateOf(false) }
    var expiryText by rememberSaveable(itemId) { mutableStateOf("") }
    var expiryError by remember { mutableStateOf<String?>(null) }
    var filled by rememberSaveable(itemId) { mutableStateOf(isNew) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(existing?.id) {
        if (!filled && existing != null) {
            name = existing.name
            sku = existing.sku
            category = existing.category
            unit = existing.unit
            quantity = InventoryLogic.formatQuantity(existing.quantity)
            costPrice = InventoryLogic.formatQuantity(existing.costPrice)
            salePrice = InventoryLogic.formatQuantity(existing.salePrice)
            lowStockAlert = InventoryLogic.formatQuantity(existing.lowStockAlert)
            taxRate = InventoryLogic.formatQuantity(
                existing.effectiveTaxRate(session.tenant.defaultTaxRate)
            )
            notes = existing.notes
            barcode = existing.barcode
            wholesalePrice = if (existing.wholesalePrice > 0)
                InventoryLogic.formatQuantity(existing.wholesalePrice) else ""
            favourite = existing.favourite
            expiryText = if (existing.expiryDateMillis > 0)
                java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US)
                    .format(java.util.Date(existing.expiryDateMillis))
            else ""
            filled = true
        }
    }

    val categorySuggestions = remember(state.items) {
        InventoryLogic.categories(state.items)
    }

    Column(
        Modifier.fillMaxSize().background(VexoraColors.Background)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        InventoryTopBar(
            title = if (isNew) stringResource(R.string.inv_add_item_title) else stringResource(R.string.inv_edit_item_title),
            subtitle = if (session.isPreview) stringResource(R.string.common_saved_device)
                else stringResource(R.string.common_saved_cloud, session.tenant.name),
            onBack = onBack
        )

        Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
            MessageBanner(state.error, isError = true)
            if (state.error != null) Spacer(Modifier.height(14.dp))

            if (!isNew && existing == null && state.loading) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = VexoraColors.ElectricBlue)
                }
            } else if (!isNew && existing == null && filled) {
                Text(stringResource(R.string.inv_item_gone),
                    style = MaterialTheme.typography.bodyLarge, color = VexoraColors.Muted)
            } else {
                VexoraTextField(name, { name = it }, stringResource(R.string.inv_item_name_required),
                    icon = Icons.Filled.Inventory2, error = errors["name"],
                    placeholder = stringResource(R.string.inv_item_name_hint))
                Spacer(Modifier.height(16.dp))
                VexoraTextField(sku, { sku = it }, stringResource(R.string.inv_sku),
                    placeholder = stringResource(R.string.inv_sku_hint))
                Spacer(Modifier.height(16.dp))
                val scanItemBarcode = rememberBarcodeScanner { code ->
                    barcode = code
                }
                VexoraTextField(barcode, { barcode = it },
                    stringResource(R.string.barcode),
                    placeholder = stringResource(R.string.enter_barcode))
                Spacer(Modifier.height(8.dp))
                GradientButton(
                    text = stringResource(R.string.scan_barcode),
                    onClick = scanItemBarcode
                )
                Spacer(Modifier.height(16.dp))
                VexoraTextField(category, { category = it }, stringResource(R.string.common_category),
                    icon = Icons.Filled.Category, placeholder = stringResource(R.string.inv_category_hint))
                if (categorySuggestions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categorySuggestions.forEach { suggestion ->
                            Box(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(
                                        if (category == suggestion) VexoraColors.ElectricBlue
                                        else Color.White
                                    )
                                    .clickable { category = suggestion }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    suggestion, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    color = if (category == suggestion) Color.White
                                        else VexoraColors.ElectricBlue
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                SearchableSelectField(
                    value = unit,
                    label = stringResource(R.string.inv_unit_required),
                    options = InventoryLogic.UNITS,
                    onSelect = { unit = it },
                    placeholder = stringResource(R.string.inv_select_unit)
                )
                Spacer(Modifier.height(16.dp))
                VexoraTextField(
                    quantity, { quantity = it },
                    if (isNew) stringResource(R.string.inv_opening_quantity) else stringResource(R.string.inv_current_quantity),
                    keyboardType = KeyboardType.Decimal, error = errors["quantity"],
                    placeholder = "0"
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.weight(1f)) {
                        VexoraTextField(costPrice, { costPrice = it }, stringResource(R.string.inv_cost_price),
                            keyboardType = KeyboardType.Decimal, error = errors["costPrice"],
                            placeholder = "0.00")
                    }
                    Box(Modifier.weight(1f)) {
                        VexoraTextField(salePrice, { salePrice = it }, stringResource(R.string.inv_sale_price),
                            keyboardType = KeyboardType.Decimal, error = errors["salePrice"],
                            placeholder = "0.00")
                    }
                }
                Spacer(Modifier.height(16.dp))
                VexoraTextField(lowStockAlert, { lowStockAlert = it }, stringResource(R.string.inv_low_stock_level),
                    keyboardType = KeyboardType.Decimal, error = errors["lowStockAlert"],
                    placeholder = stringResource(R.string.inv_alert_when))
                Spacer(Modifier.height(16.dp))
                VexoraTextField(
                    taxRate, { taxRate = it },
                    stringResource(R.string.sale_tax_percent_label, TaxLogic.taxName(session.tenant.country)),
                    keyboardType = KeyboardType.Decimal, error = errors["taxRate"],
                    placeholder = InventoryLogic.formatQuantity(
                        session.tenant.defaultTaxRate
                    )
                )
                if (!session.tenant.hasTaxNumber) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.tax_off_company_note) + " " +
                            stringResource(R.string.inv_tax_rate_applies),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VexoraColors.Muted
                    )
                }
                Spacer(Modifier.height(16.dp))
                VexoraTextField(
                    expiryText, { expiryText = it; expiryError = null },
                    stringResource(R.string.inv_expiry_date),
                    keyboardType = KeyboardType.Number, error = expiryError,
                    placeholder = stringResource(R.string.inv_expiry_hint)
                )
                Spacer(Modifier.height(16.dp))
                VexoraTextField(wholesalePrice, { wholesalePrice = it },
                    stringResource(R.string.wholesale_price),
                    keyboardType = KeyboardType.Decimal, placeholder = "0.00")
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.favourite),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            color = VexoraColors.Navy)
                        Switch(checked = favourite,
                            onCheckedChange = { favourite = it })
                    }
                }
                Spacer(Modifier.height(16.dp))
                VexoraTextField(notes, { notes = it }, stringResource(R.string.common_notes), placeholder = stringResource(R.string.common_optional))
                Spacer(Modifier.height(26.dp))

                GradientButton(
                    text = if (isNew) stringResource(R.string.inv_add_item_title) else stringResource(R.string.common_save_changes_caps),
                    loading = state.saving,
                    enabled = state.canManage,
                    onClick = {
                        errors = InventoryLogic.validateForm(
                            name, quantity, costPrice, salePrice, lowStockAlert, taxRate
                        )
                        val expiryMillis = parseExpiryDate(expiryText)
                        expiryError = if (expiryText.isNotBlank() && expiryMillis == null)
                            "Enter expiry as DD/MM/YYYY, or leave blank." else null
                        if (errors.isEmpty() && expiryError == null) {
                            viewModel.saveItem(
                                InventoryItem(
                                    id = if (isNew) "" else itemId,
                                    tenantId = session.tenant.id,
                                    name = name,
                                    sku = sku,
                                    category = category,
                                    unit = unit,
                                    quantity = InventoryLogic.parseNonNegative(quantity) ?: 0.0,
                                    costPrice = InventoryLogic.parseNonNegative(costPrice) ?: 0.0,
                                    salePrice = InventoryLogic.parseNonNegative(salePrice) ?: 0.0,
                                    lowStockAlert =
                                        InventoryLogic.parseNonNegative(lowStockAlert) ?: 0.0,
                                    taxRate = InventoryLogic.parseNonNegative(taxRate)
                                        ?: session.tenant.defaultTaxRate,
                                    expiryDateMillis = expiryMillis ?: 0L,
                                    barcode = barcode.trim(),
                                    wholesalePrice = InventoryLogic
                                        .parseNonNegative(wholesalePrice) ?: 0.0,
                                    favourite = favourite,
                                    notes = notes,
                                    createdAtMillis = existing?.createdAtMillis ?: 0L,
                                    createdByUid = existing?.createdByUid ?: session.profile.uid
                                )
                            ) { onBack() }
                        }
                    }
                )

                if (!isNew && state.canManage) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier.fillMaxWidth().height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFFFE9E9))
                            .clickable(enabled = !state.saving) { confirmDelete = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Delete, contentDescription = null,
                                tint = Color(0xFF9B1C1C))
                            Spacer(Modifier.size(8.dp))
                            Text(stringResource(R.string.inv_delete_item), color = Color(0xFF9B1C1C),
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.inv_delete_item_q), color = VexoraColors.Navy) },
            text = {
                Text(
                    stringResource(R.string.inv_delete_named_long, existing?.name ?: name) + " " +
                        stringResource(R.string.sale_from_inventory),
                    color = VexoraColors.Muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteItem(itemId) { onBack() }
                }) {
                    Text(stringResource(R.string.common_delete), color = Color(0xFF9B1C1C), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.common_cancel), color = VexoraColors.Muted, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }
}


/** Parses DD/MM/YYYY into epoch millis (start of day); null when invalid. */
private fun parseExpiryDate(text: String): Long? {
    val clean = text.trim()
    if (clean.isEmpty()) return null
    val format = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US)
    format.isLenient = false
    return runCatching { format.parse(clean)?.time }.getOrNull()
}
