package com.flumine.hush.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.flumine.hush.ui.history.HistoryScreen
import com.flumine.hush.ui.main.MainScreen
import com.flumine.hush.ui.permissions.PermissionsScreen
import com.flumine.hush.ui.settings.SettingsScreen
import com.flumine.hush.ui.theme.HushTheme

/**
 * Single activity that hosts the Compose navigation graph.
 *
 * Routes:
 *  - [Route.MAIN]        main screen with the duration buttons and the active session card
 *  - [Route.SETTINGS]    user preferences
 *  - [Route.HISTORY]     list of finished sessions
 *  - [Route.PERMISSIONS] DND access, notification and exact alarm permissions
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HushTheme {
                HushNavHost()
            }
        }
    }
}

private object Route {
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val HISTORY = "history"
    const val PERMISSIONS = "permissions"
}

@Composable
private fun HushNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Route.MAIN
    ) {
        composable(Route.MAIN) {
            MainScreen(
                onOpenSettings = { navController.navigate(Route.SETTINGS) },
                onOpenHistory = { navController.navigate(Route.HISTORY) },
                onOpenPermissions = { navController.navigate(Route.PERMISSIONS) }
            )
        }

        composable(Route.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Route.HISTORY) {
            HistoryScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Route.PERMISSIONS) {
            PermissionsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
