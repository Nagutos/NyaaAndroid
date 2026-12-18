package com.nagutos.nyaaandroid

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.nagutos.nyaaandroid.ui.screens.Screen
import com.nagutos.nyaaandroid.ui.screens.detail.DetailScreen
import com.nagutos.nyaaandroid.ui.screens.favorites.FavoritesScreen
import com.nagutos.nyaaandroid.ui.screens.home.HomeScreen
import com.nagutos.nyaaandroid.ui.screens.home.HomeViewModel
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.detailUrlIn
import com.nagutos.nyaaandroid.alerts.EXTRA_SAVED_SEARCH
import com.nagutos.nyaaandroid.ui.screens.settings.SettingsScreen
import com.nagutos.nyaaandroid.ui.theme.NyaaAndroidTheme
import com.nagutos.nyaaandroid.utils.AppTheme
import com.nagutos.nyaaandroid.utils.LocaleManager
import com.nagutos.nyaaandroid.utils.ThemePreferences
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nagutos.nyaaandroid.data.local.entity.FavoriteTorrent
import com.nagutos.nyaaandroid.ui.screens.favorites.FavoritesViewModel
import java.net.URLEncoder

class MainActivity : ComponentActivity() {

    // The Nyaa link the app was opened with (a tapped or shared link), until it is shown.
    private var openedLink by mutableStateOf<String?>(null)
    private var openedWithText by mutableStateOf(false)
    // The saved search a release alert opened, until it is shown.
    private var openedSearchId by mutableStateOf<Int?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readLink(intent)
    }

    private fun readLink(intent: Intent) {
        if (intent.hasExtra(EXTRA_SAVED_SEARCH)) {
            openedSearchId = intent.getIntExtra(EXTRA_SAVED_SEARCH, 0)
            return
        }
        val text = intent.dataString ?: intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        openedLink = detailUrlIn(text)
        openedWithText = openedLink == null
    }

    // Apply the saved in-app language before any resource is resolved.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleManager.applySavedLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Not again when the activity is recreated: the link is already open.
        if (savedInstanceState == null) readLink(intent)

        val themePreferences = ThemePreferences(applicationContext)

        // The launch window and the system bars follow the night mode, not our Compose theme:
        // tell the system the app's own choice so a dark app does not flash white at launch.
        // shortcut: needs Android 12+, older devices keep the system's mode for the launch window.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val uiModeManager = getSystemService(UiModeManager::class.java)
            lifecycleScope.launch {
                themePreferences.themeFlow.collect { theme ->
                    uiModeManager.setApplicationNightMode(
                        when (theme) {
                            AppTheme.LIGHT -> UiModeManager.MODE_NIGHT_NO
                            AppTheme.DARK, AppTheme.AMOLED -> UiModeManager.MODE_NIGHT_YES
                            AppTheme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                        }
                    )
                }
            }
        }

        setContent {
            val currentTheme by themePreferences.themeFlow.collectAsState(initial = AppTheme.SYSTEM)
            val systemInDark = isSystemInDarkTheme()

            val navController = rememberNavController()

            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination

            val favoritesViewModel: FavoritesViewModel = viewModel()

            // Hoisted to the activity so the bottom nav can reset the search back to the
            // index (re-tapping the "Search" tab) using the same instance the Home screen shows.
            val homeViewModel: HomeViewModel = viewModel()

            // Drive the active index from the saved preference; a change resets Home to the
            // fresh index for the new site (taxonomies differ between Nyaa and Sukebei).
            // null until the stored value is read: assuming Nyaa here would reset a Sukebei search
            // every time the activity is recreated (rotation, language change).
            val currentSite by themePreferences.siteFlow.collectAsState(initial = null)
            // null until the stored value is actually read. Using a `false` initial here would
            // race the site flow on cold start: if the saved site (Sukebei) arrives before this
            // preference loads, the fallback below would see `false` and reset it to Nyaa.
            val sukebeiEnabled by themePreferences.sukebeiEnabledFlow.collectAsState(initial = null)
            LaunchedEffect(currentSite) {
                currentSite?.let { homeViewModel.onSiteChanged(it) }
            }
            // If Sukebei is turned off while it's the active index, fall back to Nyaa. Guarded on
            // `== false` (not null) so this only fires once the real preference is known.
            LaunchedEffect(sukebeiEnabled, currentSite) {
                if (sukebeiEnabled == false && currentSite == NyaaSite.SUKEBEI) {
                    themePreferences.setSite(NyaaSite.NYAA)
                }
            }
            val scope = rememberCoroutineScope()

            val favorites by favoritesViewModel.favoriteTorrents.collectAsState(
                initial = emptyList<FavoriteTorrent>()
            )
            val favoritesCount = favorites.size

            val mainScreens = listOf(Screen.Search, Screen.Favorites)

            NyaaAndroidTheme(
                appTheme = currentTheme,
                darkThemeSystem = systemInDark
            ) {
                val currentRoute = currentDestination?.route
                val isMainScreen = mainScreens.any { it.route == currentRoute }

                val onHome = currentRoute == Screen.Search.route
                val onFavorites = currentRoute == Screen.Favorites.route

                // Tapping a site tab persists the choice and shows its home list;
                // tapping the site you're already on resets it to the recent index.
                val selectSite: (NyaaSite) -> Unit = { targetSite ->
                    val alreadyHere = onHome && homeViewModel.site == targetSite
                    scope.launch { themePreferences.setSite(targetSite) }
                    if (alreadyHere) {
                        homeViewModel.resetToIndex()
                    } else {
                        // Saved site already right but another one is on screen (an
                        // uploader opened from a favorite): no change will be emitted.
                        if (currentSite == targetSite) homeViewModel.onSiteChanged(targetSite)
                        navController.navigate(Screen.Search.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }

                // Bottom bar on phones in portrait; a side rail when the window is wide (landscape,
                // tablets), where a bottom bar would eat a quarter of the height.
                val wide = LocalConfiguration.current.screenWidthDp >= 600

                val openDetail: (String) -> Unit = { url ->
                    navController.navigate("detail/${URLEncoder.encode(url, "UTF-8")}")
                }

                class NavEntry(val label: String, val selected: Boolean, val onClick: () -> Unit, val icon: @Composable () -> Unit)
                val navEntries = buildList {
                    // Sukebei first — only when opted in via Settings.
                    if (sukebeiEnabled == true) add(NavEntry(
                        stringResource(R.string.nav_sukebei), onHome && homeViewModel.site == NyaaSite.SUKEBEI,
                        { selectSite(NyaaSite.SUKEBEI) }
                    ) { Icon(Icons.Filled.Whatshot, contentDescription = stringResource(R.string.nav_sukebei)) })
                    add(NavEntry(
                        stringResource(R.string.nav_nyaa), onHome && homeViewModel.site == NyaaSite.NYAA,
                        { selectSite(NyaaSite.NYAA) }
                    ) { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.nav_nyaa)) })
                    add(NavEntry(
                        stringResource(Screen.Favorites.labelRes), onFavorites,
                        {
                            navController.navigate(Screen.Favorites.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    ) {
                        BadgedBox(badge = {
                            if (favoritesCount > 0) Badge { Text(favoritesCount.toString()) }
                        }) {
                            Icon(Screen.Favorites.icon, contentDescription = stringResource(Screen.Favorites.labelRes))
                        }
                    })
                }

                Scaffold(
                    bottomBar = {
                        if (isMainScreen && !wide) {
                            val navColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 8.dp
                            ) {
                                navEntries.forEach { entry ->
                                    NavigationBarItem(
                                        selected = entry.selected,
                                        onClick = entry.onClick,
                                        icon = entry.icon,
                                        label = { Text(entry.label) },
                                        colors = navColors
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row {
                        if (isMainScreen && wide) {
                            val railColors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                navEntries.forEach { entry ->
                                    NavigationRailItem(
                                        selected = entry.selected,
                                        onClick = entry.onClick,
                                        icon = entry.icon,
                                        label = { Text(entry.label) },
                                        colors = railColors
                                    )
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                            .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding()),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = Screen.Search.route,
                                // Instant navigation: the default 700ms crossfade blocked input
                                // during the transition; None keeps the app responsive at all times.
                                enterTransition = { EnterTransition.None },
                                exitTransition = { ExitTransition.None },
                                popEnterTransition = { EnterTransition.None },
                                popExitTransition = { ExitTransition.None },
                                modifier = Modifier.fillMaxSize()
                            ) {
                                // --- Home ---
                                composable(
                                    route = Screen.Search.route
                                ) {
                                    HomeScreen(
                                        viewModel = homeViewModel,
                                        onTorrentClick = openDetail,
                                        onSettingsClick = {
                                            navController.navigate("settings")
                                        }
                                    )
                                }

                                // --- Favorite Screen ---
                                composable(Screen.Favorites.route) {
                                    FavoritesScreen(
                                        onTorrentClick = openDetail,
                                        onSettingsClick = {
                                            navController.navigate("settings")
                                        }
                                    )
                                }

                                // --- Details Screen ---
                                composable("detail/{url}") { backStackEntry ->
                                    val url = backStackEntry.arguments?.getString("url") ?: ""
                                    DetailScreen(
                                        url = url,
                                        onBack = { navController.popBackStack() },
                                        onUploaderClick = { username, site ->
                                            homeViewModel.onUserSearch(username, site)
                                            // Persisted so the site tab matches, unless Sukebei is
                                            // turned off: the fallback above would undo the search.
                                            if (site == NyaaSite.NYAA || sukebeiEnabled == true) {
                                                scope.launch { themePreferences.setSite(site) }
                                            }
                                            navController.navigate(Screen.Search.route) {
                                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }

                                // --- ÉCRAN PARAMÈTRES ---
                                composable("settings") {
                                    SettingsScreen(
                                        currentTheme = currentTheme,
                                        themePreferences = themePreferences,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                            // After the NavHost, so its graph is set when this runs.
                            LaunchedEffect(openedLink, openedWithText, sukebeiEnabled) {
                                if (openedWithText) {
                                    Toast.makeText(this@MainActivity, R.string.link_not_nyaa, Toast.LENGTH_SHORT).show()
                                    openedWithText = false
                                }
                                val link = openedLink ?: return@LaunchedEffect
                                if (NyaaSite.fromUrl(link) == NyaaSite.SUKEBEI) {
                                    // Sukebei stays opt-in, even through a link.
                                    if (sukebeiEnabled == null) return@LaunchedEffect
                                    if (sukebeiEnabled == false) {
                                        Toast.makeText(this@MainActivity, R.string.link_sukebei_off, Toast.LENGTH_LONG).show()
                                        openedLink = null
                                        return@LaunchedEffect
                                    }
                                }
                                openDetail(link)
                                openedLink = null
                            }
                            LaunchedEffect(openedSearchId) {
                                val id = openedSearchId ?: return@LaunchedEffect
                                openedSearchId = null
                                val site = homeViewModel.openSavedSearch(id) ?: return@LaunchedEffect
                                // Persisted so the site tab matches (alerts skip Sukebei while it is off).
                                themePreferences.setSite(site)
                                navController.navigate(Screen.Search.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}