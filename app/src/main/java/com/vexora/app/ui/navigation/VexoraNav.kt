package com.vexora.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vexora.app.core.model.Session
import com.vexora.app.ui.AppViewModel
import com.vexora.app.ui.BusinessViewModel
import com.vexora.app.ui.InventoryViewModel
import com.vexora.app.ui.screens.DayClosingScreen
import com.vexora.app.ui.screens.ExpensesScreen
import com.vexora.app.ui.screens.PrivacyScreen
import com.vexora.app.ui.screens.CustomerDetailScreen
import com.vexora.app.ui.screens.CustomerEditScreen
import com.vexora.app.ui.screens.CustomerListScreen
import com.vexora.app.ui.screens.DashboardModule
import com.vexora.app.ui.screens.DashboardScreen
import com.vexora.app.ui.screens.InventoryEditScreen
import com.vexora.app.ui.screens.InventoryListScreen
import com.vexora.app.ui.screens.LoginScreen
import com.vexora.app.ui.screens.NewPurchaseScreen
import com.vexora.app.ui.screens.NewSaleScreen
import com.vexora.app.ui.screens.PurchaseDetailScreen
import com.vexora.app.ui.screens.PurchaseListScreen
import com.vexora.app.ui.screens.ReturnScreen
import com.vexora.app.ui.screens.SupplierDetailScreen
import com.vexora.app.ui.screens.SupplierEditScreen
import com.vexora.app.ui.screens.SupplierListScreen
import com.vexora.app.ui.screens.RegisterScreen
import com.vexora.app.ui.screens.ReportsScreen
import com.vexora.app.ui.screens.SaleDetailScreen
import com.vexora.app.ui.screens.SaleListScreen
import com.vexora.app.ui.screens.SettingsScreen
import com.vexora.app.ui.screens.SplashScreen
import com.vexora.app.ui.screens.StaffScreen
import com.vexora.app.ui.screens.WelcomeScreen

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val DASHBOARD = "dashboard"
    const val INVENTORY = "inventory"
    const val INVENTORY_EDIT = "inventory/edit/{itemId}"
    fun inventoryEdit(itemId: String) = "inventory/edit/$itemId"
    const val CUSTOMERS = "customers"
    const val CUSTOMER_EDIT = "customers/edit/{customerId}"
    fun customerEdit(customerId: String) = "customers/edit/$customerId"
    const val CUSTOMER_DETAIL = "customers/detail/{customerId}"
    fun customerDetail(customerId: String) = "customers/detail/$customerId"
    const val SALES = "sales"
    const val SALE_NEW = "sales/new"
    const val SALE_DETAIL = "sales/detail/{saleId}"
    fun saleDetail(saleId: String) = "sales/detail/$saleId"
    const val PURCHASES = "purchases"
    const val PURCHASE_NEW = "purchases/new"
    const val PURCHASE_DETAIL = "purchases/detail/{purchaseId}"
    fun purchaseDetail(purchaseId: String) = "purchases/detail/$purchaseId"
    const val SUPPLIERS = "suppliers"
    const val SUPPLIER_EDIT = "suppliers/edit/{supplierId}"
    fun supplierEdit(supplierId: String) = "suppliers/edit/$supplierId"
    const val SUPPLIER_DETAIL = "suppliers/detail/{supplierId}"
    fun supplierDetail(supplierId: String) = "suppliers/detail/$supplierId"
    const val SALE_RETURN = "sales/return/{saleId}"
    fun saleReturn(saleId: String) = "sales/return/$saleId"
    const val STAFF = "staff"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val EXPENSES = "expenses"
    const val DAY_CLOSING = "day-closing"
    const val PRIVACY = "privacy"
}

@Composable
fun VexoraNav(
    viewModel: AppViewModel = viewModel(),
    navController: NavHostController = rememberNavController()
) {
    val state by viewModel.state.collectAsState()

    fun goDashboard() {
        navController.navigate(Routes.DASHBOARD) {
            popUpTo(Routes.SPLASH) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun signOut() {
        viewModel.signOut {
            navController.navigate(Routes.WELCOME) {
                popUpTo(Routes.DASHBOARD) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    @Composable
    fun businessVm(session: Session): BusinessViewModel {
        val vm: BusinessViewModel = viewModel()
        LaunchedEffect(session.tenant.id, session.mode) { vm.start(session) }
        return vm
    }

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                hasSession = state.session != null,
                sessionChecked = state.sessionChecked,
                onFinished = { hasSession ->
                    navController.navigate(if (hasSession) Routes.DASHBOARD else Routes.WELCOME) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.WELCOME) {
            WelcomeScreen(
                firebaseConfigured = state.firebaseConfigured,
                onCreateCompany = {
                    viewModel.clearMessages()
                    navController.navigate(Routes.REGISTER)
                },
                onLogin = {
                    viewModel.clearMessages()
                    navController.navigate(Routes.LOGIN)
                }
            )
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                state = state,
                googleWebClientId = viewModel.googleWebClientId(),
                onBack = { navController.popBackStack() },
                onLogin = { email, password -> viewModel.login(email, password) { goDashboard() } },
                onGoogleToken = { token -> viewModel.loginWithGoogle(token) { goDashboard() } },
                onForgotPassword = { email -> viewModel.sendPasswordReset(email) },
                onCreateCompany = {
                    viewModel.clearMessages()
                    navController.navigate(Routes.REGISTER)
                },
                onError = { message -> viewModel.setError(message) }
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onRegister = { draft -> viewModel.registerCompany(draft) { goDashboard() } }
            )
        }
        composable(Routes.DASHBOARD) {
            val session = state.session
            if (session == null) {
                WelcomeScreen(
                    firebaseConfigured = state.firebaseConfigured,
                    onCreateCompany = { navController.navigate(Routes.REGISTER) },
                    onLogin = { navController.navigate(Routes.LOGIN) }
                )
            } else {
                val dashVm = businessVm(session)
                val dashState by dashVm.state.collectAsState()
                val nowMillis = System.currentTimeMillis()
                DashboardScreen(
                    session = session,
                    lowStockCount = dashState.items.count { it.isLowStock },
                    expiringCount = dashState.items.count {
                        it.isExpiringSoon(nowMillis)
                    },
                    onOpenModule = { module ->
                        navController.navigate(
                            when (module) {
                                DashboardModule.INVENTORY -> Routes.INVENTORY
                                DashboardModule.SALES -> Routes.SALES
                                DashboardModule.PURCHASES -> Routes.PURCHASES
                                DashboardModule.CUSTOMERS -> Routes.CUSTOMERS
                                DashboardModule.STAFF -> Routes.STAFF
                                DashboardModule.REPORTS -> Routes.REPORTS
                                DashboardModule.EXPENSES -> Routes.EXPENSES
                                DashboardModule.DAY_CLOSING -> Routes.DAY_CLOSING
                                DashboardModule.SETTINGS -> Routes.SETTINGS
                            }
                        )
                    },
                    onSignOut = { signOut() }
                )
            }
        }
        composable(Routes.INVENTORY) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                val inventoryViewModel: InventoryViewModel = viewModel()
                LaunchedEffect(session.tenant.id, session.mode) {
                    inventoryViewModel.start(session)
                }
                InventoryListScreen(
                    session = session,
                    viewModel = inventoryViewModel,
                    onBack = { navController.popBackStack() },
                    onAddItem = { navController.navigate(Routes.inventoryEdit("new")) },
                    onEditItem = { id -> navController.navigate(Routes.inventoryEdit(id)) }
                )
            }
        }
        composable(
            Routes.INVENTORY_EDIT,
            arguments = listOf(navArgument("itemId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val itemId = entry.arguments?.getString("itemId") ?: "new"
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                val inventoryViewModel: InventoryViewModel = viewModel()
                LaunchedEffect(session.tenant.id, session.mode) {
                    inventoryViewModel.start(session)
                }
                InventoryEditScreen(
                    session = session,
                    viewModel = inventoryViewModel,
                    itemId = itemId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.CUSTOMERS) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                CustomerListScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onAdd = { navController.navigate(Routes.customerEdit("new")) },
                    onOpen = { id -> navController.navigate(Routes.customerDetail(id)) }
                )
            }
        }
        composable(
            Routes.CUSTOMER_EDIT,
            arguments = listOf(navArgument("customerId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val customerId = entry.arguments?.getString("customerId") ?: "new"
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                CustomerEditScreen(
                    session = session, viewModel = businessVm(session),
                    customerId = customerId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(
            Routes.CUSTOMER_DETAIL,
            arguments = listOf(navArgument("customerId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val customerId = entry.arguments?.getString("customerId").orEmpty()
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                CustomerDetailScreen(
                    session = session, viewModel = businessVm(session),
                    customerId = customerId,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Routes.customerEdit(id)) },
                    onOpenSale = { id -> navController.navigate(Routes.saleDetail(id)) }
                )
            }
        }
        composable(Routes.SALES) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                SaleListScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onNewSale = { navController.navigate(Routes.SALE_NEW) },
                    onOpenSale = { id -> navController.navigate(Routes.saleDetail(id)) }
                )
            }
        }
        composable(Routes.SALE_NEW) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                NewSaleScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onSaved = { saleId ->
                        navController.navigate(Routes.saleDetail(saleId)) {
                            popUpTo(Routes.SALES)
                        }
                    }
                )
            }
        }
        composable(
            Routes.SALE_DETAIL,
            arguments = listOf(navArgument("saleId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val saleId = entry.arguments?.getString("saleId").orEmpty()
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                SaleDetailScreen(
                    session = session, viewModel = businessVm(session),
                    saleId = saleId,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onReturn = { id -> navController.navigate(Routes.saleReturn(id)) }
                )
            }
        }

        composable(Routes.PURCHASES) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                PurchaseListScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onNewPurchase = { navController.navigate(Routes.PURCHASE_NEW) },
                    onOpenPurchase = { id -> navController.navigate(Routes.purchaseDetail(id)) },
                    onOpenSuppliers = { navController.navigate(Routes.SUPPLIERS) }
                )
            }
        }
        composable(Routes.PURCHASE_NEW) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                NewPurchaseScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onSaved = { purchaseId ->
                        navController.navigate(Routes.purchaseDetail(purchaseId)) {
                            popUpTo(Routes.PURCHASES)
                        }
                    }
                )
            }
        }
        composable(
            Routes.PURCHASE_DETAIL,
            arguments = listOf(navArgument("purchaseId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val purchaseId = entry.arguments?.getString("purchaseId").orEmpty()
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                PurchaseDetailScreen(
                    session = session, viewModel = businessVm(session),
                    purchaseId = purchaseId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.SUPPLIERS) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                SupplierListScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onAdd = { navController.navigate(Routes.supplierEdit("new")) },
                    onOpen = { id -> navController.navigate(Routes.supplierDetail(id)) }
                )
            }
        }
        composable(
            Routes.SUPPLIER_EDIT,
            arguments = listOf(navArgument("supplierId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val supplierId = entry.arguments?.getString("supplierId") ?: "new"
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                SupplierEditScreen(
                    session = session, viewModel = businessVm(session),
                    supplierId = supplierId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(
            Routes.SUPPLIER_DETAIL,
            arguments = listOf(navArgument("supplierId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val supplierId = entry.arguments?.getString("supplierId").orEmpty()
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                SupplierDetailScreen(
                    session = session, viewModel = businessVm(session),
                    supplierId = supplierId,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Routes.supplierEdit(id)) },
                    onOpenPurchase = { id -> navController.navigate(Routes.purchaseDetail(id)) }
                )
            }
        }
        composable(
            Routes.SALE_RETURN,
            arguments = listOf(navArgument("saleId") { type = NavType.StringType })
        ) { entry ->
            val session = state.session
            val saleId = entry.arguments?.getString("saleId").orEmpty()
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                ReturnScreen(
                    session = session, viewModel = businessVm(session),
                    saleId = saleId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.STAFF) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                StaffScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.REPORTS) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                ReportsScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onOpenSale = { id -> navController.navigate(Routes.saleDetail(id)) }
                )
            }
        }
        composable(Routes.SETTINGS) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                SettingsScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() },
                    onCompanySaved = { tenant -> viewModel.updateSessionTenant(tenant) },
                    onSignOut = { signOut() },
                    onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                    onAccountDeleted = {
                        viewModel.signOut {
                            navController.navigate(Routes.WELCOME) {
                                popUpTo(Routes.DASHBOARD) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
        composable(Routes.EXPENSES) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                ExpensesScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.DAY_CLOSING) {
            val session = state.session
            if (session == null) {
                LaunchedEffect(Unit) { navController.navigate(Routes.WELCOME) }
            } else {
                DayClosingScreen(
                    session = session, viewModel = businessVm(session),
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable(Routes.PRIVACY) {
            PrivacyScreen(onBack = { navController.popBackStack() })
        }
    }
}
