package com.vexora.app.ui.screens

import com.vexora.app.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.vexora.app.core.model.ReturnCondition
import com.vexora.app.core.model.ReturnReason
import com.vexora.app.core.model.ReturnType
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.Session
import com.vexora.app.ui.BusinessViewModel
import com.vexora.app.ui.components.EmptyBox
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.ModuleTopBar
import com.vexora.app.ui.components.SearchField
import com.vexora.app.ui.components.SearchableSelectField
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.theme.VexoraColors

private val DueRed = Color(0xFFC62828)
private val PaidGreen = Color(0xFF1B7A43)

/**
 * Return / Replacement against a sale (v1.6.0): pick returned items+qty
 * (max sold minus already returned), type Replacement/Refund/Exchange,
 * reason and condition. Money difference and stock effects are shown
 * before saving; the repository applies them transactionally.
 */
@Composable
fun ReturnScreen(
    session: Session, viewModel: BusinessViewModel, saleId: String, onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val sale = state.sales.firstOrNull { it.id == saleId }
    var typeName by rememberSaveable { mutableStateOf(ReturnType.REPLACEMENT.name) }
    var reasonName by rememberSaveable { mutableStateOf(ReturnReason.CUSTOMER_RETURN.name) }
    var conditionName by rememberSaveable { mutableStateOf(ReturnCondition.RESALEABLE.name) }
    var qtyByItem by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var exchangeItemId by rememberSaveable { mutableStateOf("") }
    var exchangeQtyText by rememberSaveable { mutableStateOf("1") }
    var itemQuery by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val typeLabels = mapOf(
        ReturnType.REPLACEMENT.name to stringResource(R.string.ret_type_replacement),
        ReturnType.REFUND.name to stringResource(R.string.ret_type_refund),
        ReturnType.EXCHANGE.name to stringResource(R.string.ret_type_exchange)
    )
    val reasonLabels = mapOf(
        ReturnReason.EXPIRED.name to stringResource(R.string.ret_reason_expired),
        ReturnReason.DAMAGED.name to stringResource(R.string.ret_reason_damaged),
        ReturnReason.CUSTOMER_RETURN.name to stringResource(R.string.ret_reason_customer),
        ReturnReason.WRONG_ITEM.name to stringResource(R.string.ret_reason_wrong)
    )
    val conditionLabels = mapOf(
        ReturnCondition.RESALEABLE.name to stringResource(R.string.ret_condition_resaleable),
        ReturnCondition.DAMAGED_EXPIRED.name to stringResource(R.string.ret_condition_damaged)
    )

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(
            stringResource(R.string.ret_title),
            sale?.invoiceNumber ?: "", onBack
        )
        if (sale == null) {
            if (state.loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VexoraColors.ElectricBlue)
            } else EmptyBox(stringResource(R.string.sale_not_found))
            return@Column
        }
        val type = ReturnType.valueOf(typeName)
        val reason = ReturnReason.valueOf(reasonName)
        val condition = ReturnCondition.valueOf(conditionName)
        val returnable = BusinessLogic.returnableQty(sale, state.returns)
        val returnedLines = sale.lines.mapNotNull { line ->
            val qty = InventoryLogic.parseNonNegative(qtyByItem[line.itemId].orEmpty()) ?: 0.0
            if (qty > 0) line.copy(quantity = qty) else null
        }
        val exchangeItem = state.items.firstOrNull { it.id == exchangeItemId }
        val exchangeQty = InventoryLogic.parseNonNegative(exchangeQtyText) ?: 0.0
        val replacementLines = if (type == ReturnType.EXCHANGE && exchangeItem != null &&
            exchangeQty > 0
        ) {
            listOf(
                SaleLine(
                    exchangeItem.id, exchangeItem.name, exchangeItem.unit,
                    exchangeQty, exchangeItem.salePrice,
                    taxRate = if (sale.taxApplied)
                        exchangeItem.effectiveTaxRate(session.tenant.defaultTaxRate) else 0.0
                )
            )
        } else emptyList()
        val math = BusinessLogic.returnMath(sale, type, condition, returnedLines, replacementLines)
        val matchingItems = remember(state.items, itemQuery) {
            InventoryLogic.filter(state.items, itemQuery, null).take(20)
        }

        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(localError ?: state.error)
            Text(
                "${sale.invoiceNumber} • ${sale.customerName}",
                style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy
            )

            SearchableSelectField(
                value = typeLabels[typeName].orEmpty(),
                label = stringResource(R.string.ret_type),
                options = typeLabels.values.toList(),
                onSelect = { picked ->
                    typeName = typeLabels.entries.firstOrNull { it.value == picked }?.key
                        ?: ReturnType.REPLACEMENT.name
                    localError = null
                }
            )
            SearchableSelectField(
                value = reasonLabels[reasonName].orEmpty(),
                label = stringResource(R.string.ret_reason),
                options = reasonLabels.values.toList(),
                onSelect = { picked ->
                    reasonName = reasonLabels.entries.firstOrNull { it.value == picked }?.key
                        ?: ReturnReason.CUSTOMER_RETURN.name
                    // Expired/damaged returns normally do not go back to stock.
                    if (reasonName == ReturnReason.EXPIRED.name ||
                        reasonName == ReturnReason.DAMAGED.name
                    ) {
                        conditionName = ReturnCondition.DAMAGED_EXPIRED.name
                    }
                }
            )
            SearchableSelectField(
                value = conditionLabels[conditionName].orEmpty(),
                label = stringResource(R.string.ret_condition),
                options = conditionLabels.values.toList(),
                onSelect = { picked ->
                    conditionName = conditionLabels.entries
                        .firstOrNull { it.value == picked }?.key
                        ?: ReturnCondition.RESALEABLE.name
                }
            )

            Text(stringResource(R.string.ret_pick_items),
                style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            sale.lines.forEach { line ->
                val maxQty = returnable[line.itemId] ?: 0.0
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color.White).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1.4f)) {
                            Text(line.itemName, style = MaterialTheme.typography.titleMedium,
                                color = VexoraColors.Navy)
                            Text(
                                stringResource(
                                    R.string.ret_sold_qty,
                                    InventoryLogic.formatQuantity(line.quantity) + " " + line.unit,
                                    InventoryLogic.formatQuantity(maxQty) + " " + line.unit
                                ) + " @ " + InventoryLogic.formatMoney(line.price),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (maxQty <= 0) DueRed else VexoraColors.Muted
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            VexoraTextField(
                                value = qtyByItem[line.itemId].orEmpty(),
                                onValueChange = {
                                    qtyByItem = qtyByItem + (line.itemId to it)
                                    localError = null
                                },
                                label = stringResource(R.string.ret_return_qty),
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                    }
                }
            }

            if (type == ReturnType.EXCHANGE) {
                Text(stringResource(R.string.ret_exchange_item),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                SearchField(itemQuery, { itemQuery = it },
                    stringResource(R.string.sale_search_item))
                matchingItems.forEach { item ->
                    val selected = item.id == exchangeItemId
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFFE3F0FF) else Color.White)
                        .clickable { exchangeItemId = item.id; localError = null }
                        .padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(
                                    stringResource(R.string.inv_stock_qty,
                                        InventoryLogic.formatQuantity(item.quantity), item.unit) +
                                        " • " + InventoryLogic.formatMoney(item.salePrice),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (item.quantity <= 0) DueRed else VexoraColors.Muted
                                )
                            }
                            if (selected) {
                                Text("✓", fontWeight = FontWeight.Bold,
                                    color = VexoraColors.ElectricBlue)
                                Spacer(Modifier.size(8.dp))
                            }
                            Icon(Icons.Filled.Add,
                                contentDescription = stringResource(R.string.sale_add_named, item.name),
                                tint = VexoraColors.ElectricBlue)
                        }
                    }
                }
                VexoraTextField(
                    value = exchangeQtyText,
                    onValueChange = { exchangeQtyText = it; localError = null },
                    label = stringResource(R.string.ret_exchange_qty),
                    keyboardType = KeyboardType.Decimal
                )
            }

            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReturnTotalRow(stringResource(R.string.ret_return_value), math.returnValue)
                    if (type != ReturnType.REFUND) {
                        ReturnTotalRow(
                            stringResource(R.string.ret_replacement_value), math.replacementValue
                        )
                    }
                    when {
                        math.differenceAmount > 0.001 -> Row {
                            Text(stringResource(R.string.ret_difference_pay), Modifier.weight(1f),
                                color = DueRed, fontWeight = FontWeight.Bold)
                            Text(InventoryLogic.formatMoney(math.differenceAmount),
                                color = DueRed, fontWeight = FontWeight.Bold)
                        }
                        math.differenceAmount < -0.001 -> {
                            Row {
                                Text(stringResource(R.string.ret_difference_refund),
                                    Modifier.weight(1f), color = PaidGreen,
                                    fontWeight = FontWeight.Bold)
                                Text(InventoryLogic.formatMoney(-math.differenceAmount),
                                    color = PaidGreen, fontWeight = FontWeight.Bold)
                            }
                            if (math.dueReduction > 0.001) {
                                ReturnTotalRow(
                                    stringResource(R.string.ret_due_reduced), math.dueReduction
                                )
                            }
                            if (math.cashRefund > 0.001) {
                                ReturnTotalRow(
                                    stringResource(R.string.ret_cash_refund), math.cashRefund
                                )
                            }
                        }
                    }
                }
            }

            GradientButton(
                text = stringResource(R.string.ret_save),
                loading = state.saving,
                onClick = {
                    val stock = state.items.associate { it.id to it.quantity }
                    val problem = BusinessLogic.validateReturn(
                        sale, type, returnedLines, replacementLines,
                        state.returns, stock, condition
                    )
                    if (problem != null) {
                        localError = problem
                    } else {
                        localError = null
                        viewModel.createReturn(
                            sale, type, reason, condition,
                            returnedLines, replacementLines
                        ) { onBack() }
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ReturnTotalRow(label: String, value: Double) {
    Row {
        Text(label, Modifier.weight(1f), color = VexoraColors.Muted,
            style = MaterialTheme.typography.bodyMedium)
        Text(InventoryLogic.formatMoney(value), color = VexoraColors.Ink,
            style = MaterialTheme.typography.bodyMedium)
    }
}
