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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.InviteStatus
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.StaffInvite
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.core.model.Tenant
import com.vexora.app.core.model.UserProfile
import com.vexora.app.core.model.UserRole
import com.vexora.app.ui.BusinessViewModel
import com.vexora.app.ui.components.LanguageSettingsSection
import com.vexora.app.ui.components.localizedLabel
import com.vexora.app.ui.components.localizedPaymentMethod
import com.vexora.app.ui.components.EmptyBox
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.core.model.LocationData
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.ModuleTopBar
import com.vexora.app.ui.components.PrinterSettingsSection
import com.vexora.app.ui.components.SearchableSelectField
import com.vexora.app.ui.components.StatCard
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.components.formatDate
import com.vexora.app.ui.components.shareText
import com.vexora.app.ui.theme.VexoraColors
import kotlinx.coroutines.launch

private val DueRed = Color(0xFFC62828)
private val PaidGreen = Color(0xFF1B7A43)

fun inviteShareText(invite: StaffInvite): String =
    "You are invited to join ${invite.companyName} on VEXORA as ${invite.role.label}.\n\n" +
        "1. Install the VEXORA app\n" +
        "2. Register or log in with this email: ${invite.email}\n" +
        "3. You will automatically join ${invite.companyName}\n\n" +
        "VEXORA - Your Business. One Smart Platform."

@Composable
private fun RoleBadge(role: UserRole, active: Boolean) {
    Box(Modifier.clip(RoundedCornerShape(50))
        .background(if (active) VexoraColors.Gold else Color(0xFFDCE7F5))
        .padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(
            role.localizedLabel().uppercase() + if (active) "" else " " + stringResource(R.string.common_inactive_caps),
            fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
            color = if (active) Color(0xFF3A2C00) else VexoraColors.Muted
        )
    }
}

@Composable
fun StaffScreen(session: Session, viewModel: BusinessViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val canManage = RolePermissions.has(session.profile.role, Permission.MANAGE_USERS)
    var showInvite by remember { mutableStateOf(false) }
    var manageMember by remember { mutableStateOf<UserProfile?>(null) }
    val pendingInvites = state.invites.filter { it.status == InviteStatus.PENDING }

    Scaffold(
        containerColor = VexoraColors.Background,
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(onClick = { showInvite = true },
                    containerColor = VexoraColors.ElectricBlue, contentColor = Color.White) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.staff_invite_staff))
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ModuleTopBar(stringResource(R.string.module_staff), stringResource(R.string.staff_team_access, session.tenant.name), onBack)
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MessageBanner(state.error)
                    MessageBanner(state.info, isError = false)
                }
                if (state.loading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = VexoraColors.ElectricBlue)
                        }
                    }
                }
                item {
                    Text(stringResource(R.string.staff_members_count, state.members.size),
                        style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                }
                if (state.members.isEmpty() && !state.loading) {
                    item { EmptyBox(stringResource(R.string.staff_no_members)) }
                }
                items(state.members, key = { it.uid }) { member ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .clickable(enabled = canManage) { manageMember = member }
                        .padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(VexoraColors.PrimaryGradient),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Groups, contentDescription = null,
                                    tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.size(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    member.name.ifBlank { member.email } +
                                        if (member.uid == session.profile.uid) " " + stringResource(R.string.common_you_suffix) else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy
                                )
                                Text(member.email, style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted)
                                Spacer(Modifier.height(6.dp))
                                RoleBadge(member.role, member.active)
                            }
                        }
                    }
                }
                if (canManage) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.staff_pending_invites_count, pendingInvites.size),
                            style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                    }
                    if (pendingInvites.isEmpty()) {
                        item { EmptyBox(stringResource(R.string.staff_no_pending_invites)) }
                    }
                    items(pendingInvites, key = { it.id }) { invite ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Color.White).padding(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(invite.name.ifBlank { invite.email },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = VexoraColors.Navy)
                                        Text("${invite.email} • ${formatDate(invite.createdAtMillis)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VexoraColors.Muted)
                                    }
                                    RoleBadge(invite.role, true)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        shareText(context, context.getString(R.string.staff_invite_title), inviteShareText(invite))
                                    }) {
                                        Icon(Icons.Filled.Share, contentDescription = null,
                                            modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text(stringResource(R.string.staff_share_invite))
                                    }
                                    TextButton(onClick = { viewModel.cancelInvite(invite) }) {
                                        Text(stringResource(R.string.staff_cancel_invite), color = DueRed)
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(76.dp)) }
            }
        }
    }

    if (showInvite) {
        var name by rememberSaveable { mutableStateOf("") }
        var email by rememberSaveable { mutableStateOf("") }
        var roleLabel by rememberSaveable { mutableStateOf(UserRole.STAFF.label) }
        val roleOptions = UserRole.entries
            .filter { it != UserRole.OWNER_ADMIN && RolePermissions.canGrant(session.profile.role, it) }
            .map { it.label }
        AlertDialog(
            onDismissRequest = { showInvite = false },
            title = { Text(stringResource(R.string.staff_invite_staff)) },
            text = {
                Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.staff_invite_note, session.tenant.name),
                        color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
                    )
                    VexoraTextField(name, { name = it }, stringResource(R.string.staff_name))
                    VexoraTextField(email, { email = it }, stringResource(R.string.staff_email_required),
                        keyboardType = KeyboardType.Email)
                    SearchableSelectField(roleLabel, stringResource(R.string.common_role), roleOptions,
                        onSelect = { roleLabel = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val role = UserRole.entries.first { it.label == roleLabel }
                    showInvite = false
                    viewModel.createInvite(name, email, role) { invite ->
                        shareText(context, context.getString(R.string.staff_invite_title), inviteShareText(invite))
                    }
                }) { Text(stringResource(R.string.staff_create_share_invite)) }
            },
            dismissButton = {
                TextButton(onClick = { showInvite = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    manageMember?.let { member ->
        val isSelf = member.uid == session.profile.uid
        val isOwnerMember = member.role == UserRole.OWNER_ADMIN
        AlertDialog(
            onDismissRequest = { manageMember = null },
            title = { Text(member.name.ifBlank { member.email }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(member.email + " • " + member.role.localizedLabel() +
                        if (member.active) "" else " " + stringResource(R.string.common_inactive_suffix),
                        color = VexoraColors.Muted)
                    if (isSelf) Text(stringResource(R.string.staff_own_role_note),
                        color = VexoraColors.Muted)
                    if (isOwnerMember && !isSelf) Text(stringResource(R.string.staff_owner_no_change),
                        color = VexoraColors.Muted)
                    if (!isSelf && !isOwnerMember) {
                        Text(stringResource(R.string.staff_change_role), fontWeight = FontWeight.Bold, color = VexoraColors.Navy)
                        UserRole.entries
                            .filter { it != UserRole.OWNER_ADMIN }
                            .forEach { role ->
                                TextButton(
                                    enabled = role != member.role &&
                                        RolePermissions.canGrant(session.profile.role, role),
                                    onClick = {
                                        manageMember = null
                                        viewModel.changeRole(member, role)
                                    }
                                ) {
                                    Text(role.localizedLabel() +
                                        if (role == member.role) " " + stringResource(R.string.common_current_suffix) else "")
                                }
                            }
                        TextButton(onClick = {
                            manageMember = null
                            viewModel.setMemberActive(member, !member.active)
                        }) {
                            Text(if (member.active) stringResource(R.string.staff_deactivate_member) else stringResource(R.string.staff_reactivate_member),
                                color = if (member.active) DueRed else PaidGreen)
                        }
                        if (session.profile.role == UserRole.OWNER_ADMIN) {
                            TextButton(onClick = {
                                manageMember = null
                                viewModel.removeMember(member)
                            }) { Text(stringResource(R.string.staff_remove_member), color = DueRed) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { manageMember = null }) { Text(stringResource(R.string.common_close)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onOpenSale: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var range by remember { mutableStateOf(BusinessLogic.ReportRange.TODAY) }
    val now = remember { System.currentTimeMillis() }
    val from = BusinessLogic.rangeStartMillis(range, now)
    val todayFrom = BusinessLogic.dayStartMillis(now)
    val monthFrom = BusinessLogic.rangeStartMillis(BusinessLogic.ReportRange.THIS_MONTH, now)
    val rangeSales = BusinessLogic.completedIn(state.sales, from)
    val last7 = BusinessLogic.last7Days(state.sales, now)
    val maxDay = last7.maxOfOrNull { it.second } ?: 0.0
    val top = BusinessLogic.topItems(state.sales, from)
    val payments = BusinessLogic.paymentBreakdown(state.sales, from)
    val recent = state.sales.take(10)

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(stringResource(R.string.module_reports), stringResource(R.string.report_summary, session.tenant.name), onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                MessageBanner(state.error)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BusinessLogic.ReportRange.entries.forEach { r ->
                        FilterChip(
                            selected = range == r, onClick = { range = r },
                            label = { Text(r.localizedLabel()) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VexoraColors.ElectricBlue,
                                selectedLabelColor = Color.White, containerColor = Color.White
                            )
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.report_sales_range, range.localizedLabel().lowercase()),
                        InventoryLogic.formatMoney(rangeSales.sumOf { it.total }),
                        Modifier.weight(1f))
                    StatCard(stringResource(R.string.report_bills), rangeSales.size.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.report_today_sales),
                        InventoryLogic.formatMoney(BusinessLogic.salesTotal(state.sales, todayFrom)),
                        Modifier.weight(1f))
                    StatCard(stringResource(R.string.common_this_month),
                        InventoryLogic.formatMoney(BusinessLogic.salesTotal(state.sales, monthFrom)),
                        Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.cust_dues_outstanding),
                        InventoryLogic.formatMoney(BusinessLogic.totalOutstanding(state.customers)),
                        Modifier.weight(1f))
                    StatCard(stringResource(R.string.inv_stock_value),
                        InventoryLogic.formatMoney(InventoryLogic.totalStockValue(state.items)),
                        Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(stringResource(R.string.report_low_stock_items),
                        InventoryLogic.lowStockCount(state.items).toString(), Modifier.weight(1f))
                    StatCard(stringResource(R.string.module_customers), state.customers.size.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        stringResource(R.string.report_tax_collected, TaxLogic.taxName(session.tenant.country), range.localizedLabel().lowercase()),
                        InventoryLogic.formatMoney(
                            BusinessLogic.taxCollected(state.sales, from)
                        ),
                        Modifier.weight(1f)
                    )
                    StatCard(
                        stringResource(R.string.report_tax_this_month, TaxLogic.taxName(session.tenant.country)),
                        InventoryLogic.formatMoney(
                            BusinessLogic.taxCollected(state.sales, monthFrom)
                        ),
                        Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        stringResource(R.string.report_purchases_range, range.localizedLabel().lowercase()),
                        InventoryLogic.formatMoney(
                            BusinessLogic.purchasesTotal(state.purchases, from)
                        ),
                        Modifier.weight(1f)
                    )
                    StatCard(
                        stringResource(R.string.report_supplier_payables),
                        InventoryLogic.formatMoney(
                            BusinessLogic.totalPayable(state.suppliers)
                        ),
                        Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        stringResource(R.string.expenses),
                        InventoryLogic.formatMoney(
                            BusinessLogic.expensesTotal(state.expenses, from)
                        ),
                        Modifier.weight(1f)
                    )
                    StatCard(
                        stringResource(R.string.profit),
                        InventoryLogic.formatMoney(
                            BusinessLogic.profit(
                                state.sales, state.purchases, state.expenses, from
                            )
                        ),
                        Modifier.weight(1f)
                    )
                }
            }
            item {
                Text(stringResource(R.string.report_daily_last7), style = MaterialTheme.typography.titleMedium,
                    color = VexoraColors.Navy)
            }
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color.White).padding(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        last7.forEach { (date, total) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    date.dayOfWeek.name.take(3) + " " + date.dayOfMonth,
                                    Modifier.size(width = 64.dp, height = 20.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted
                                )
                                Box(Modifier.weight(1f).height(18.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFE7EEF8))) {
                                    val fraction = if (maxDay > 0) (total / maxDay).toFloat() else 0f
                                    if (fraction > 0f) {
                                        Box(Modifier.fillMaxWidth(fraction).height(18.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(VexoraColors.PrimaryGradient))
                                    }
                                }
                                Spacer(Modifier.size(10.dp))
                                Text(InventoryLogic.formatMoney(total),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.report_top_items, range.localizedLabel().lowercase()),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            }
            if (top.isEmpty()) {
                item { EmptyBox(stringResource(R.string.report_no_sales_period)) }
            } else {
                items(top, key = { it.name }) { item ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).padding(16.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(stringResource(R.string.inv_qty, InventoryLogic.formatQuantity(item.quantity)),
                                    color = VexoraColors.Muted,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(InventoryLogic.formatMoney(item.revenue),
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.report_payments_by_method, range.localizedLabel().lowercase()),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            }
            if (payments.isEmpty()) {
                item { EmptyBox(stringResource(R.string.report_no_payments_period)) }
            } else {
                items(payments, key = { it.first }) { (method, amount) ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).padding(16.dp)) {
                        Row {
                            Text(method, Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                            Text(InventoryLogic.formatMoney(amount), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.report_recent_sales), style = MaterialTheme.typography.titleMedium,
                    color = VexoraColors.Navy)
            }
            if (recent.isEmpty()) {
                item { EmptyBox(stringResource(R.string.sale_no_sales)) }
            } else {
                items(recent, key = { it.id }) { sale ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color.White).clickable { onOpenSale(sale.id) }
                        .padding(16.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(sale.invoiceNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text("${sale.customerName} • ${formatDate(sale.createdAtMillis)}" +
                                    if (sale.isVoid) " " + stringResource(R.string.sale_void_marker) else "",
                                    color = if (sale.isVoid) DueRed else VexoraColors.Muted,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(InventoryLogic.formatMoney(sale.total),
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun SettingsScreen(
    session: Session, viewModel: BusinessViewModel,
    onBack: () -> Unit, onCompanySaved: (Tenant) -> Unit, onSignOut: () -> Unit,
    onOpenPrivacy: () -> Unit = {}, onAccountDeleted: () -> Unit = {}
) {
    val context = LocalContext.current
    var showDeleteAccount by remember { mutableStateOf(false) }
    var deleteConfirmText by rememberSaveable { mutableStateOf("") }
    val state by viewModel.state.collectAsState()
    val clipboard = LocalClipboard.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val tenant = session.tenant
    val canEdit = RolePermissions.has(session.profile.role, Permission.MANAGE_SETTINGS) ||
        RolePermissions.has(session.profile.role, Permission.MANAGE_COMPANY)

    var name by rememberSaveable(tenant.id) { mutableStateOf(tenant.name) }
    var businessType by rememberSaveable(tenant.id) { mutableStateOf(tenant.businessType.label) }
    var email by rememberSaveable(tenant.id) { mutableStateOf(tenant.email) }
    var phone by rememberSaveable(tenant.id) { mutableStateOf(tenant.phone) }
    var country by rememberSaveable(tenant.id) { mutableStateOf(tenant.country) }
    var stateName by rememberSaveable(tenant.id) { mutableStateOf(tenant.state) }
    var district by rememberSaveable(tenant.id) { mutableStateOf(tenant.district) }
    var city by rememberSaveable(tenant.id) { mutableStateOf(tenant.city) }
    var hasTaxNumber by rememberSaveable(tenant.id) { mutableStateOf(tenant.hasTaxNumber) }
    var taxId by rememberSaveable(tenant.id) { mutableStateOf(tenant.taxId) }
    var taxRateText by rememberSaveable(tenant.id) {
        mutableStateOf(InventoryLogic.formatQuantity(tenant.defaultTaxRate))
    }
    var loyaltyEnabled by rememberSaveable(tenant.id) {
        mutableStateOf(tenant.loyaltyEnabled)
    }
    var loyaltyPer100Text by rememberSaveable(tenant.id) {
        mutableStateOf(InventoryLogic.formatQuantity(tenant.loyaltyPointsPer100))
    }
    var loyaltyValueText by rememberSaveable(tenant.id) {
        mutableStateOf(InventoryLogic.formatQuantity(tenant.loyaltyPointValue))
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    var taxRateError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(VexoraColors.Background)) {
        ModuleTopBar(stringResource(R.string.module_settings), stringResource(R.string.settings_company_profile_sub), onBack)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MessageBanner(state.error)
            MessageBanner(state.info, isError = false)

            Text(stringResource(R.string.settings_company_profile), style = MaterialTheme.typography.titleMedium,
                color = VexoraColors.Navy)
            if (!canEdit) {
                Text(stringResource(R.string.settings_view_only_note),
                    color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium)
            }
            VexoraTextField(name, { if (canEdit) { name = it; nameError = null } },
                stringResource(R.string.auth_company_name_required), error = nameError)
            SearchableSelectField(
                businessType, stringResource(R.string.auth_business_type),
                BusinessType.entries.map { it.label },
                onSelect = { if (canEdit) businessType = it },
                enabled = canEdit
            )
            VexoraTextField(email, { if (canEdit) email = it }, stringResource(R.string.auth_business_email),
                keyboardType = KeyboardType.Email)
            VexoraTextField(phone, { if (canEdit) phone = it }, stringResource(R.string.common_phone_whatsapp),
                keyboardType = KeyboardType.Phone)
            // Cascading location, same as registration: Country -> State -> District.
            SearchableSelectField(
                value = LocationData.countryByName(country)?.label ?: country,
                label = stringResource(R.string.common_country),
                options = LocationData.countries.map { it.label },
                onSelect = { label ->
                    val picked = LocationData.countries.firstOrNull { it.label == label }
                    if (canEdit && picked != null && picked.name != country) {
                        country = picked.name; stateName = ""; district = ""
                        if (hasTaxNumber) {
                            taxRateText = InventoryLogic.formatQuantity(
                                TaxLogic.defaultRate(picked.name)
                            )
                        }
                    }
                },
                enabled = canEdit, placeholder = stringResource(R.string.loc_select_country)
            )
            val countryCode = LocationData.countryByName(country)?.code ?: ""
            val stateOptions = LocationData.statesFor(countryCode)
            if (stateOptions.isNotEmpty()) {
                SearchableSelectField(
                    value = stateName, label = stringResource(R.string.common_state_province), options = stateOptions,
                    onSelect = { if (canEdit && it != stateName) { stateName = it; district = "" } },
                    enabled = canEdit, placeholder = stringResource(R.string.loc_select_state)
                )
            } else {
                VexoraTextField(stateName, { if (canEdit) stateName = it }, stringResource(R.string.common_state_province))
            }
            val districtOptions = LocationData.districtsFor(countryCode, stateName)
            if (districtOptions.isNotEmpty()) {
                SearchableSelectField(
                    value = district, label = stringResource(R.string.common_district), options = districtOptions,
                    onSelect = { if (canEdit) district = it },
                    enabled = canEdit, placeholder = stringResource(R.string.loc_select_district)
                )
            } else {
                VexoraTextField(district, { if (canEdit) district = it }, stringResource(R.string.common_district))
            }
            VexoraTextField(city, { if (canEdit) city = it }, stringResource(R.string.common_city))

            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.settings_tax), style = MaterialTheme.typography.titleMedium,
                color = VexoraColors.Navy)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.tax_have_number_label, TaxLogic.taxIdLabel(country)),
                            style = MaterialTheme.typography.titleMedium,
                            color = VexoraColors.Navy
                        )
                        Text(
                            if (hasTaxNumber)
                                stringResource(R.string.tax_on_note, TaxLogic.taxName(country))
                            else
                                stringResource(R.string.tax_off_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VexoraColors.Muted
                        )
                    }
                    Switch(
                        checked = hasTaxNumber,
                        onCheckedChange = { on ->
                            if (canEdit) {
                                hasTaxNumber = on
                                taxRateError = null
                                if (on) {
                                    taxRateText = InventoryLogic.formatQuantity(
                                        TaxLogic.defaultRate(country)
                                    )
                                }
                            }
                        },
                        enabled = canEdit
                    )
                }
            }
            if (hasTaxNumber) {
                VexoraTextField(
                    taxId, { if (canEdit) taxId = it },
                    stringResource(R.string.tax_id_registration, TaxLogic.taxIdLabel(country))
                )
                VexoraTextField(
                    taxRateText, { if (canEdit) { taxRateText = it; taxRateError = null } },
                    stringResource(R.string.tax_default_rate, TaxLogic.taxName(country)),
                    keyboardType = KeyboardType.Decimal, error = taxRateError
                )
                Text(
                    stringResource(R.string.tax_standard_suggestion, country) + " " +
                        stringResource(R.string.tax_default_rate_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VexoraColors.Muted
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.loyalty_settings),
                style = MaterialTheme.typography.titleMedium,
                color = VexoraColors.Navy)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.loyalty_enable),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = VexoraColors.Navy)
                    Switch(checked = loyaltyEnabled,
                        onCheckedChange = { if (canEdit) loyaltyEnabled = it },
                        enabled = canEdit)
                }
            }
            if (loyaltyEnabled) {
                VexoraTextField(loyaltyPer100Text,
                    { if (canEdit) loyaltyPer100Text = it },
                    stringResource(R.string.loyalty_per_100),
                    keyboardType = KeyboardType.Decimal)
                VexoraTextField(loyaltyValueText,
                    { if (canEdit) loyaltyValueText = it },
                    stringResource(R.string.loyalty_point_value),
                    keyboardType = KeyboardType.Decimal)
            }
            if (canEdit) {
                GradientButton(
                    text = stringResource(R.string.settings_save_company), loading = state.saving,
                    onClick = {
                        val parsedRate = InventoryLogic.parseNonNegative(taxRateText)
                        taxRateError = if (hasTaxNumber &&
                            (parsedRate == null || parsedRate > 100.0)
                        ) "Enter a tax rate between 0 and 100." else null
                        if (name.isBlank()) {
                            nameError = "Company name is required."
                        } else if (taxRateError != null) {
                            // error shown under the tax rate field
                        } else {
                            viewModel.updateCompany(
                                tenant.copy(
                                    name = name.trim(),
                                    businessType = BusinessType.entries
                                        .firstOrNull { it.label == businessType }
                                        ?: tenant.businessType,
                                    email = email.trim(), phone = phone.trim(),
                                    country = country.trim(), state = stateName.trim(),
                                    district = district.trim(), city = city.trim(),
                                    hasTaxNumber = hasTaxNumber,
                                    taxId = if (hasTaxNumber) taxId.trim() else "",
                                    defaultTaxRate = if (hasTaxNumber)
                                        parsedRate ?: 0.0 else 0.0,
                                    loyaltyEnabled = loyaltyEnabled,
                                    loyaltyPointsPer100 = InventoryLogic
                                        .parseNonNegative(loyaltyPer100Text) ?: 1.0,
                                    loyaltyPointValue = InventoryLogic
                                        .parseNonNegative(loyaltyValueText) ?: 1.0
                                )
                            ) { saved -> onCompanySaved(saved) }
                        }
                    }
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.settings_workspace), style = MaterialTheme.typography.titleMedium,
                color = VexoraColors.Navy)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null,
                            tint = VexoraColors.ElectricBlue)
                        Spacer(Modifier.size(10.dp))
                        Text(stringResource(R.string.dash_your_workspace),
                            style = MaterialTheme.typography.titleMedium,
                            color = VexoraColors.Navy)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.dash_tenant_id), Modifier.weight(1f), color = VexoraColors.Muted,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(tenant.id, style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold, color = VexoraColors.Ink)
                        TextButton(onClick = {
                            scope.launch {
                                clipboard.setClipEntry(
                                    ClipEntry(android.content.ClipData.newPlainText("Tenant ID", tenant.id))
                                )
                            }
                        }) {
                            Icon(Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.dash_copy_tenant_id),
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(stringResource(R.string.common_copy))
                        }
                    }
                    SettingsLine(
                        stringResource(R.string.dash_location),
                        listOf(tenant.city, tenant.district, tenant.state, tenant.country)
                            .filter { it.isNotBlank() }.joinToString(", ")
                            .ifBlank { "—" }
                    )
                    SettingsLine(stringResource(R.string.dash_admin),
                        "${session.profile.name}  (${session.profile.email})")
                    SettingsLine(stringResource(R.string.common_role), session.profile.role.localizedLabel())
                    SettingsLine(
                        stringResource(R.string.settings_tax),
                        if (tenant.hasTaxNumber)
                            TaxLogic.rateLabel(tenant.country, tenant.defaultTaxRate) +
                                if (tenant.taxId.isNotBlank())
                                    " • ${TaxLogic.taxIdLabel(tenant.country)} ${tenant.taxId}"
                                else ""
                        else stringResource(R.string.tax_no_number_plain)
                    )
                    SettingsLine(
                        stringResource(R.string.dash_data_location),
                        if (session.isPreview) stringResource(R.string.dash_device_only)
                        else stringResource(R.string.dash_firestore_path, tenant.id)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (session.isPreview) Icons.Filled.Lock
                            else Icons.Filled.CloudDone,
                            contentDescription = null, tint = VexoraColors.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            if (session.isPreview)
                                stringResource(R.string.settings_connect_firebase_note)
                            else
                                stringResource(R.string.dash_isolation_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VexoraColors.Muted
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            LanguageSettingsSection()

            Spacer(Modifier.height(8.dp))
            PrinterSettingsSection(session)

            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.settings_my_profile), style = MaterialTheme.typography.titleMedium,
                color = VexoraColors.Navy)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsLine(stringResource(R.string.common_name), session.profile.name.ifBlank { "—" })
                    SettingsLine(stringResource(R.string.common_email), session.profile.email)
                    SettingsLine(stringResource(R.string.common_role), session.profile.role.localizedLabel())
                }
            }

            Text(stringResource(R.string.settings_app_info), style = MaterialTheme.typography.titleMedium,
                color = VexoraColors.Navy)
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color.White).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsLine(stringResource(R.string.settings_app), stringResource(R.string.app_name))
                    SettingsLine(stringResource(R.string.common_version), "1.7.0")
                    SettingsLine(stringResource(R.string.common_mode), if (session.isPreview) stringResource(R.string.common_preview_device) else stringResource(R.string.common_cloud_synced))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.dash_tenant_id), Modifier.weight(1f), color = VexoraColors.Muted,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(tenant.id, style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = {
                            scope.launch {
                                clipboard.setClipEntry(
                                    ClipEntry(android.content.ClipData.newPlainText("Tenant ID", tenant.id))
                                )
                            }
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.dash_copy_tenant_id),
                                modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(stringResource(R.string.common_copy))
                        }
                    }
                }
            }

            GradientButton(
                text = stringResource(R.string.share_vexora),
                icon = Icons.Filled.Share,
                onClick = {
                    shareText(
                        context, "VEXORA",
                        context.getString(R.string.share_vexora_text)
                    )
                }
            )
            GradientButton(
                text = stringResource(R.string.privacy_policy),
                onClick = onOpenPrivacy
            )
            Box(
                Modifier.fillMaxWidth().height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFFE9E9))
                    .clickable { showDeleteAccount = true },
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.delete_account),
                    color = Color(0xFF9B1C1C),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold)
            }
            GradientButton(
                text = stringResource(R.string.settings_sign_out), icon = Icons.AutoMirrored.Filled.Logout,
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(VexoraColors.Navy, Color(0xFF0A2E63))
                ),
                onClick = onSignOut
            )
            Spacer(Modifier.height(24.dp))
        }
    }
    if (showDeleteAccount) {
        AlertDialog(
            onDismissRequest = { showDeleteAccount = false },
            title = { Text(stringResource(R.string.delete_account)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.delete_account_warning))
                    VexoraTextField(
                        deleteConfirmText, { deleteConfirmText = it },
                        stringResource(R.string.delete_account_confirm)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = deleteConfirmText.trim() == "DELETE" &&
                        !state.saving,
                    onClick = {
                        showDeleteAccount = false
                        viewModel.deleteAccount { onAccountDeleted() }
                    }
                ) {
                    Text(stringResource(R.string.common_delete),
                        color = Color(0xFF9B1C1C),
                        fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccount = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = VexoraColors.Muted,
            style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold, color = VexoraColors.Ink)
    }
}
