package com.mustafasaricay.campaigntrack.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mustafasaricay.campaigntrack.CampaignTrackApp
import com.mustafasaricay.campaigntrack.ui.debug.DebugScreen
import com.mustafasaricay.campaigntrack.ui.debug.DebugViewModel
import com.mustafasaricay.campaigntrack.ui.detail.CampaignDetailScreen
import com.mustafasaricay.campaigntrack.ui.detail.CampaignDetailViewModel
import com.mustafasaricay.campaigntrack.ui.list.CampaignListScreen
import com.mustafasaricay.campaigntrack.ui.list.CampaignListViewModel
import com.mustafasaricay.campaigntrack.ui.settings.SettingsScreen
import com.mustafasaricay.campaigntrack.ui.settings.SettingsViewModel
import java.net.URLDecoder
import java.net.URLEncoder

private const val ROUTE_LIST = "list"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_DEBUG = "debug"
private const val ROUTE_DETAIL = "detail/{sourceUrl}"
private const val ARG_SOURCE_URL = "sourceUrl"

@Composable
fun CampaignTrackNavHost(navController: NavHostController = rememberNavController()) {
    val app = LocalContext.current.applicationContext as CampaignTrackApp

    NavHost(navController = navController, startDestination = ROUTE_LIST) {
        composable(ROUTE_LIST) {
            val viewModel: CampaignListViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        CampaignListViewModel(
                            campaignDao = app.database.campaignDao(),
                            scoringEngine = app.scoringEngine,
                            refreshUseCase = app.refreshUseCase,
                            allScrapers = app.allScrapers,
                            settingsRepository = app.settingsRepository,
                            resolveStructurer = app::structurerFor
                        )
                    }
                }
            )
            CampaignListScreen(
                viewModel = viewModel,
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                onOpenDebug = { navController.navigate(ROUTE_DEBUG) },
                onOpenDetail = { sourceUrl ->
                    val encoded = URLEncoder.encode(sourceUrl, "UTF-8")
                    navController.navigate("detail/$encoded")
                }
            )
        }

        composable(
            route = ROUTE_DETAIL,
            arguments = listOf(navArgument(ARG_SOURCE_URL) { type = NavType.StringType })
        ) { backStackEntry ->
            val encoded = backStackEntry.arguments?.getString(ARG_SOURCE_URL).orEmpty()
            val sourceUrl = URLDecoder.decode(encoded, "UTF-8")
            val viewModel: CampaignDetailViewModel = viewModel(
                key = sourceUrl,
                factory = viewModelFactory {
                    initializer {
                        CampaignDetailViewModel(
                            sourceUrl = sourceUrl,
                            campaignDao = app.database.campaignDao(),
                            scoringEngine = app.scoringEngine
                        )
                    }
                }
            )
            CampaignDetailScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }

        composable(ROUTE_SETTINGS) {
            val viewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { SettingsViewModel(app.settingsRepository, app) }
                }
            )
            SettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }

        composable(ROUTE_DEBUG) {
            val viewModel: DebugViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        DebugViewModel(
                            campaignDao = app.database.campaignDao(),
                            settingsRepository = app.settingsRepository,
                            resolveStructurer = app::structurerFor
                        )
                    }
                }
            )
            DebugScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}
