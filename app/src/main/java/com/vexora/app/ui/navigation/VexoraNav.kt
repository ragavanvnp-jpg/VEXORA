package com.vexora.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.vexora.app.ui.AppViewModel
import com.vexora.app.ui.screens.DashboardScreen
import com.vexora.app.ui.screens.LoginScreen
import com.vexora.app.ui.screens.RegisterScreen
import com.vexora.app.ui.screens.SplashScreen
import com.vexora.app.ui.screens.WelcomeScreen

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val DASHBOARD = "dashboard"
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
                DashboardScreen(
                    session = session,
                    onSignOut = {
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
    }
}
