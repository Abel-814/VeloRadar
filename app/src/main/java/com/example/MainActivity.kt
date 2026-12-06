package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.RadarDatabase
import com.example.data.preferences.RadarPreferencesRepository
import com.example.data.repository.EvidenceRepository
import com.example.location.LocationTracker
import com.example.ui.RadarViewModel
import com.example.ui.RadarViewModelFactory
import com.example.ui.screens.EvidenceScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RadarObsidian
import com.example.ui.theme.RadarSlate
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TelemetryCyanContainer
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VeloRadarTheme
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val ROUTE_RADAR = "radar"
private const val ROUTE_EVIDENCE = "evidence"
private const val ROUTE_SETTINGS = "settings"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val accelDir = File(applicationContext.filesDir, "com.google.mlkit.acceleration")
                if (!accelDir.exists()) accelDir.mkdirs()
                val analyticsFile = File(
                    accelDir,
                    "com.google.perception.acceleration_analytics_storage_v2."
                )
                if (!analyticsFile.exists()) analyticsFile.createNewFile()
            }
        }

        val db = RadarDatabase.getInstance(applicationContext)
        val evidenceRepo = EvidenceRepository(db.evidenceDao(), applicationContext)
        val prefsRepo = RadarPreferencesRepository(applicationContext)
        val locationTracker = LocationTracker(applicationContext)
        val factory = RadarViewModelFactory(prefsRepo, evidenceRepo, locationTracker)

        setContent {
            VeloRadarTheme {
                val viewModel: RadarViewModel = viewModel(factory = factory)
                VeloRadarApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun VeloRadarApp(viewModel: RadarViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        launch {
            viewModel.captureFeedback.collect { fb ->
                val tag = if (fb.isManual) "Captura manual" else if (fb.isViolation) "¡Exceso detectado!" else "Evidencia"
                val plateSuffix = if (fb.detectedPlate.isNotBlank()) " • Placa ${fb.detectedPlate}" else ""
                snackbarHostState.showSnackbar(
                    String.format(Locale.US, "%s • %.1f km/h (%s)%s", tag, fb.speedKmh, fb.label, plateSuffix)
                )
            }
        }
        launch {
            viewModel.statusMessage.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(
                route = ROUTE_RADAR,
                labelRes = R.string.nav_radar,
                selectedIcon = Icons.Filled.Radar,
                unselectedIcon = Icons.Outlined.Radar,
                testTag = "nav_radar_tab"
            ),
            NavDestinationItem(
                route = ROUTE_EVIDENCE,
                labelRes = R.string.nav_evidence,
                selectedIcon = Icons.Filled.PhotoLibrary,
                unselectedIcon = Icons.Outlined.PhotoLibrary,
                testTag = "nav_evidence_tab"
            ),
            NavDestinationItem(
                route = ROUTE_SETTINGS,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Filled.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_settings_tab"
            )
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = RadarObsidian,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = RadarSlate,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TelemetryCyan,
                                    selectedTextColor = TelemetryCyan,
                                    indicatorColor = TelemetryCyanContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = RadarSlate
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TelemetryCyan,
                                    selectedTextColor = TelemetryCyan,
                                    indicatorColor = TelemetryCyanContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_RADAR,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(ROUTE_RADAR) {
                        RadarScreen(
                            viewModel = viewModel,
                            contentPadding = if (useRail) PaddingValues(0.dp) else innerPadding
                        )
                    }
                    composable(ROUTE_EVIDENCE) {
                        EvidenceScreen(
                            viewModel = viewModel,
                            contentPadding = if (useRail) PaddingValues(0.dp) else innerPadding
                        )
                    }
                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            viewModel = viewModel,
                            contentPadding = if (useRail) PaddingValues(0.dp) else innerPadding
                        )
                    }
                }
            }
        }
    }
}
