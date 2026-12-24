package com.vexora.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.Customer
import com.vexora.app.core.model.Expense
import com.vexora.app.core.model.HeldBill
import com.vexora.app.core.model.PaymentSplit
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.Purchase
import com.vexora.app.core.model.ReturnCondition
import com.vexora.app.core.model.ReturnReason
import com.vexora.app.core.model.ReturnType
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.SaleReturn
import com.vexora.app.core.model.Supplier
import com.vexora.app.core.model.SupplierPayment
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.StaffInvite
import com.vexora.app.core.model.Tenant
import com.vexora.app.core.model.UserProfile
import com.vexora.app.core.model.UserRole
import com.vexora.app.data.repository.BusinessRepository
import com.vexora.app.data.repository.InventoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BusinessUiState(
    val customers: List<Customer> = emptyList(),
    val sales: List<Sale> = emptyList(),
    val payments: List<com.vexora.app.core.model.CustomerPayment> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    val supplierPayments: List<SupplierPayment> = emptyList(),
    val returns: List<SaleReturn> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val heldBills: List<HeldBill> = emptyList(),
    val members: List<UserProfile> = emptyList(),
    val invites: List<StaffInvite> = emptyList(),
    val items: List<InventoryItem> = emptyList(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
    val info: String? = null
)

/** Shared MVVM for Customers, Sales/POS, Staff, Reports and Settings. */
class BusinessViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BusinessRepository(application)
    private val inventoryRepository = InventoryRepository(application)
    private val _state = MutableStateFlow(BusinessUiState())
    val state: StateFlow<BusinessUiState> = _state.asStateFlow()

    private var session: Session? = null
    private var jobs: List<Job> = emptyList()

    fun start(session: Session) {
        val current = this.session
        if (current?.tenant?.id == session.tenant.id && current.mode == session.mode &&
            jobs.any { it.isActive }
        ) {
            this.session = session
            return
        }
        this.session = session
        jobs.forEach { it.cancel() }
        _state.update { it.copy(loading = true, error = null) }
        fun <T> observe(flow: kotlinx.coroutines.flow.Flow<T>, apply: (BusinessUiState, T) -> BusinessUiState): Job =
            viewModelScope.launch {
                flow.catch { e ->
                    _state.update { it.copy(loading = false, error = e.message ?: "Could not load data.") }
                }.collect { value ->
                    _state.update { apply(it, value).copy(loading = false) }
                }
            }
        jobs = listOf(
            observe(repository.observeCustomers(session)) { s, v -> s.copy(customers = v) },
            observe(repository.observeSales(session)) { s, v -> s.copy(sales = v) },
            observe(repository.observePayments(session)) { s, v -> s.copy(payments = v) },
            observe(repository.observeMembers(session)) { s, v -> s.copy(members = v) },
            observe(repository.observeInvites(session)) { s, v -> s.copy(invites = v) },
            observe(repository.observeSuppliers(session)) { s, v -> s.copy(suppliers = v) },
            observe(repository.observePurchases(session)) { s, v -> s.copy(purchases = v) },
            observe(repository.observeSupplierPayments(session)) { s, v -> s.copy(supplierPayments = v) },
            observe(repository.observeReturns(session)) { s, v -> s.copy(returns = v) },
            observe(repository.observeExpenses(session)) { s, v -> s.copy(expenses = v) },
            observe(repository.observeHeldBills(session)) { s, v -> s.copy(heldBills = v) },
            observe(inventoryRepository.observeItems(session)) { s, v -> s.copy(items = v) }
        )
    }

    private fun can(permission: Permission): Boolean =
        session?.let { RolePermissions.has(it.profile.role, permission) } == true

    private fun run(
        permission: Permission?,
        successInfo: String? = null,
        onDone: (() -> Unit)? = null,
        block: suspend (Session) -> Unit
    ) {
        val active = session ?: return
        if (permission != null && !can(permission)) {
            _state.update { it.copy(error = "You do not have permission for this action.") }
            return
        }
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null, info = null) }
            runCatching { block(active) }
                .onSuccess {
                    _state.update { it.copy(saving = false, info = successInfo) }
                    onDone?.invoke()
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(saving = false, error = e.message ?: "Something went wrong.")
                    }
                }
        }
    }

    // Customers
    fun saveCustomer(customer: Customer, onDone: () -> Unit) =
        run(Permission.CREATE_SALES, onDone = onDone) { repository.saveCustomer(it, customer) }

    fun deleteCustomer(customer: Customer, onDone: () -> Unit) =
        run(Permission.CREATE_SALES, onDone = onDone) { repository.deleteCustomer(it, customer.id) }

    fun recordPayment(customer: Customer, amount: Double, method: String, note: String, onDone: () -> Unit) =
        run(Permission.CREATE_SALES, successInfo = "Payment recorded.", onDone = onDone) {
            repository.recordPayment(it, customer, amount, method, note)
        }

    // Sales
    fun createSale(
        customer: Customer?, lines: List<SaleLine>, discount: Double, taxApplied: Boolean,
        paidAmount: Double, paymentMethod: String,
        payments: List<PaymentSplit> = emptyList(),
        priceType: String = "Retail",
        loyaltyRedeemPoints: Double = 0.0,
        onDone: (Sale) -> Unit
    ) {
        var created: Sale? = null
        run(Permission.CREATE_SALES, onDone = { created?.let(onDone) }) { active ->
            created = repository.createSale(
                active, customer, lines, discount, taxApplied, paidAmount,
                paymentMethod, payments, priceType, loyaltyRedeemPoints
            )
        }
    }

    // Expenses + held bills (v1.7.0)
    fun saveExpense(expense: Expense, onDone: () -> Unit) =
        run(Permission.MANAGE_PURCHASES, successInfo = "Expense saved.", onDone = onDone) {
            repository.saveExpense(it, expense)
        }

    fun deleteExpense(expense: Expense) =
        run(Permission.MANAGE_PURCHASES, successInfo = "Expense deleted.") {
            repository.deleteExpense(it, expense.id)
        }

    fun holdBill(bill: HeldBill, onDone: () -> Unit) =
        run(Permission.CREATE_SALES, successInfo = "Bill held.", onDone = onDone) {
            repository.holdBill(it, bill)
        }

    fun deleteHeldBill(bill: HeldBill) =
        run(Permission.CREATE_SALES) { repository.deleteHeldBill(it, bill.id) }

    fun deleteAccount(onDone: () -> Unit) =
        run(null, onDone = onDone) { repository.deleteAccount(it) }

    fun voidSale(sale: Sale) {
        val active = session ?: return
        if (!BusinessLogic.canVoidSale(active.profile.role)) {
            _state.update { it.copy(error = "Only Owner/Admin/Manager can void a sale.") }
            return
        }
        run(null, successInfo = "Sale ${sale.invoiceNumber} voided. Stock restored.") {
            repository.voidSale(it, sale)
        }
    }

    // Suppliers & purchases (v1.6.0)
    fun saveSupplier(supplier: Supplier, onDone: (Supplier) -> Unit) {
        var saved: Supplier? = null
        run(Permission.MANAGE_PURCHASES, onDone = { saved?.let(onDone) }) {
            saved = repository.saveSupplier(it, supplier)
        }
    }

    fun deleteSupplier(supplier: Supplier, onDone: () -> Unit) =
        run(Permission.MANAGE_PURCHASES, onDone = onDone) {
            repository.deleteSupplier(it, supplier.id)
        }

    fun recordSupplierPayment(
        supplier: Supplier, amount: Double, method: String, note: String, onDone: () -> Unit
    ) = run(
        Permission.MANAGE_PURCHASES,
        successInfo = "Supplier payment recorded.", onDone = onDone
    ) { repository.recordSupplierPayment(it, supplier, amount, method, note) }

    fun createPurchase(
        supplier: Supplier, lines: List<SaleLine>, discount: Double, taxApplied: Boolean,
        paidAmount: Double, paymentMethod: String, onDone: (Purchase) -> Unit
    ) {
        var created: Purchase? = null
        run(Permission.MANAGE_PURCHASES, onDone = { created?.let(onDone) }) { active ->
            created = repository.createPurchase(
                active, supplier, lines, discount, taxApplied, paidAmount, paymentMethod
            )
        }
    }

    fun voidPurchase(purchase: Purchase) {
        val active = session ?: return
        if (!BusinessLogic.canVoidSale(active.profile.role)) {
            _state.update { it.copy(error = "Only Owner/Admin/Manager can void a purchase.") }
            return
        }
        run(null, successInfo = "Purchase ${purchase.purchaseNumber} voided. Stock and payable reversed.") {
            repository.voidPurchase(it, purchase)
        }
    }

    // Sales returns / replacement (v1.6.0)
    fun createReturn(
        sale: Sale, type: ReturnType, reason: ReturnReason, condition: ReturnCondition,
        returnedLines: List<SaleLine>, replacementLines: List<SaleLine>,
        onDone: (SaleReturn) -> Unit
    ) {
        var created: SaleReturn? = null
        run(Permission.CREATE_SALES, onDone = { created?.let(onDone) }) { active ->
            created = repository.createReturn(
                active, sale, type, reason, condition,
                returnedLines, replacementLines, _state.value.returns
            )
        }
    }

    // Staff
    fun createInvite(name: String, email: String, role: UserRole, onDone: (StaffInvite) -> Unit) {
        var invite: StaffInvite? = null
        run(Permission.MANAGE_USERS, onDone = { invite?.let(onDone) }) { active ->
            val problem = when {
                email.isBlank() || !com.vexora.app.core.model.Validators.isValidEmail(email) ->
                    "Enter a valid staff email."
                role == UserRole.OWNER_ADMIN -> "Owner role cannot be invited."
                !RolePermissions.canGrant(active.profile.role, role) ->
                    "You cannot invite a role above your own level."
                _state.value.members.any { it.email.equals(email.trim(), true) } ->
                    "This email is already a member."
                _state.value.invites.any {
                    it.email.equals(email.trim(), true) &&
                        it.status == com.vexora.app.core.model.InviteStatus.PENDING
                } -> "A pending invite already exists for this email."
                else -> null
            }
            if (problem != null) throw IllegalStateException(problem)
            invite = repository.createInvite(active, name, email, role)
        }
    }

    fun cancelInvite(invite: StaffInvite) =
        run(Permission.MANAGE_USERS, successInfo = "Invite cancelled.") {
            repository.cancelInvite(it, invite)
        }

    fun changeRole(member: UserProfile, newRole: UserRole) {
        val active = session ?: return
        BusinessLogic.canChangeRole(active.profile.role, active.profile.uid, member, newRole)
            ?.let { msg -> _state.update { it.copy(error = msg) }; return }
        run(Permission.MANAGE_USERS, successInfo = "${member.name} is now ${newRole.label}.") {
            repository.updateMember(it, member.copy(role = newRole))
        }
    }

    fun setMemberActive(member: UserProfile, activeFlag: Boolean) {
        val active = session ?: return
        if (member.uid == active.profile.uid) {
            _state.update { it.copy(error = "You cannot deactivate yourself.") }; return
        }
        if (member.role == UserRole.OWNER_ADMIN) {
            _state.update { it.copy(error = "The Owner cannot be deactivated.") }; return
        }
        run(Permission.MANAGE_USERS,
            successInfo = if (activeFlag) "${member.name} reactivated." else "${member.name} deactivated.") {
            repository.updateMember(it, member.copy(active = activeFlag))
        }
    }

    fun removeMember(member: UserProfile) {
        val active = session ?: return
        BusinessLogic.canRemoveMember(active.profile.role, active.profile.uid, member)
            ?.let { msg -> _state.update { it.copy(error = msg) }; return }
        run(Permission.MANAGE_USERS, successInfo = "${member.name} removed.") {
            repository.removeMember(it, member)
        }
    }

    // Settings
    fun updateCompany(tenant: Tenant, onDone: (Tenant) -> Unit) {
        var updated: Tenant? = null
        run(Permission.MANAGE_SETTINGS, successInfo = "Company profile saved.",
            onDone = { updated?.let(onDone) }) { active ->
            val saved = repository.updateCompany(active, tenant)
            updated = saved
            session = active.copy(tenant = saved)
        }
    }

    fun clearMessages() = _state.update { it.copy(error = null, info = null) }
}
