package com.glia.exampleapp.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.glia.exampleapp.data.AppState
import com.glia.exampleapp.ui.main.MainScreen
import com.glia.exampleapp.ui.main.MainViewModel
import com.glia.exampleapp.ui.sensitivedata.SensitiveDataScreen
import com.glia.exampleapp.ui.settings.SettingsScreen
import com.glia.exampleapp.ui.settings.SettingsViewModel
import com.glia.exampleapp.ui.visitorinfo.VisitorInfoScreen
import com.glia.exampleapp.ui.visitorinfo.VisitorInfoViewModel

private object Routes {
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val VISITOR_INFO = "visitor_info"
    const val SENSITIVE_DATA = "sensitive_data"
}

/** The screens above the main one slide in from the bottom, like iOS sheets. */
@Composable
fun AppNavigation(appState: AppState, isSettingsRequested: Boolean, onSettingsOpened: () -> Unit, onRestart: () -> Unit) {
    val navController = rememberNavController()

    LaunchedEffect(isSettingsRequested) {
        if (isSettingsRequested) {
            navController.open(Routes.SETTINGS)
            onSettingsOpened()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.MAIN,
        modifier = Modifier
            .fillMaxSize()
            .exposeTestTags(),
        enterTransition = { slideInVertically { it } },
        exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { slideOutVertically { it } }
    ) {
        composable(Routes.MAIN) {
            MainScreen(
                viewModel = viewModel { MainViewModel(appState) },
                onOpenSettings = { navController.open(Routes.SETTINGS) },
                onOpenVisitorInfo = { navController.open(Routes.VISITOR_INFO) },
                onOpenSensitiveData = { navController.open(Routes.SENSITIVE_DATA) },
                onRestart = onRestart
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(viewModel { SettingsViewModel(appState) }, onClose = navController::close)
        }
        composable(Routes.VISITOR_INFO) {
            VisitorInfoScreen(viewModel { VisitorInfoViewModel() }, onClose = navController::close)
        }
        composable(Routes.SENSITIVE_DATA) {
            SensitiveDataScreen(appState, onClose = navController::close)
        }
    }
}

private fun NavHostController.open(route: String): Unit = navigate(route) { launchSingleTop = true }

// A second tap during the closing animation must not close the main screen too.
private fun NavHostController.close() {
    popBackStack(Routes.MAIN, inclusive = false)
}
