package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.ComposeScreen
import com.example.ui.screens.LookupScreen
import com.example.ui.screens.PasteDetailScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.PasteBoxTheme
import kotlinx.coroutines.launch

object PasteBoxRoutes {
    const val COMPOSE = "compose"
    const val VAULT = "vault"
    const val LOOKUP = "lookup"
    const val ACCOUNT = "account"
    const val DETAIL = "detail/{pasteKey}"

    fun detailRoute(pasteKey: String): String = "detail/$pasteKey"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    NavTab(
        route = PasteBoxRoutes.COMPOSE,
        labelRes = R.string.nav_compose,
        selectedIcon = Icons.Filled.Edit,
        unselectedIcon = Icons.Outlined.Edit,
        testTag = "nav_tab_compose"
    ),
    NavTab(
        route = PasteBoxRoutes.VAULT,
        labelRes = R.string.nav_vault,
        selectedIcon = Icons.Filled.FolderCopy,
        unselectedIcon = Icons.Outlined.FolderCopy,
        testTag = "nav_tab_vault"
    ),
    NavTab(
        route = PasteBoxRoutes.LOOKUP,
        labelRes = R.string.nav_fetch,
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
        testTag = "nav_tab_lookup"
    ),
    NavTab(
        route = PasteBoxRoutes.ACCOUNT,
        labelRes = R.string.nav_account,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_tab_account"
    )
)

@Composable
fun PasteBoxApp(viewModel: MainViewModel = viewModel()) {
    val userPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val filteredPastes by viewModel.filteredPastes.collectAsStateWithLifecycle()
    val recentPastes by viewModel.recentPastes.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showChromeNav = currentRoute in bottomTabs.map { it.route }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    PasteBoxTheme(themeMode = userPrefs.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (showChromeNav && !useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showChromeNav && useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = PasteBoxRoutes.COMPOSE,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 860.dp)
                        ) {
                            composable(PasteBoxRoutes.COMPOSE) {
                                ComposeScreen(
                                    editorState = editorState,
                                    isApiKeyConfigured = viewModel.isApiKeyConfigured,
                                    isSignedIn = !userPrefs.apiUserKey.isNullOrBlank(),
                                    username = userPrefs.username,
                                    onTitleChange = viewModel::updateEditorTitle,
                                    onContentChange = viewModel::updateEditorContent,
                                    onFormatChange = viewModel::updateEditorFormat,
                                    onPrivacyChange = viewModel::updateEditorPrivacy,
                                    onExpirationChange = viewModel::updateEditorExpiration,
                                    onPublish = viewModel::publishPaste,
                                    onReset = viewModel::resetEditor,
                                    onDismissBanner = viewModel::dismissPublishedBanner,
                                    onOpenPaste = { key ->
                                        navController.navigate(PasteBoxRoutes.detailRoute(key))
                                    },
                                    onShowMessage = showMessage
                                )
                            }

                            composable(PasteBoxRoutes.VAULT) {
                                VaultScreen(
                                    pastes = filteredPastes,
                                    vaultState = vaultState,
                                    isSignedIn = !userPrefs.apiUserKey.isNullOrBlank(),
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onFilterChange = viewModel::updateVaultFilter,
                                    onSyncCloud = viewModel::syncCloudPastes,
                                    onToggleFavorite = { paste ->
                                        viewModel.toggleFavorite(paste.pasteKey, paste.isFavorite)
                                    },
                                    onOpenPaste = { key ->
                                        navController.navigate(PasteBoxRoutes.detailRoute(key))
                                    },
                                    onGoToCompose = { navigateToTab(PasteBoxRoutes.COMPOSE) },
                                    onShowMessage = showMessage
                                )
                            }

                            composable(PasteBoxRoutes.LOOKUP) {
                                LookupScreen(
                                    lookupState = lookupState,
                                    recentPastes = recentPastes,
                                    onInputChange = viewModel::updateLookupInput,
                                    onFetchPaste = { query ->
                                        viewModel.fetchPasteAndOpen(query) { pasteKey ->
                                            navController.navigate(PasteBoxRoutes.detailRoute(pasteKey))
                                        }
                                    },
                                    onOpenPaste = { key ->
                                        navController.navigate(PasteBoxRoutes.detailRoute(key))
                                    },
                                    onShowMessage = showMessage
                                )
                            }

                            composable(PasteBoxRoutes.ACCOUNT) {
                                AccountScreen(
                                    accountState = accountState,
                                    userPrefs = userPrefs,
                                    isApiKeyConfigured = viewModel.isApiKeyConfigured,
                                    isSyncing = vaultState.isSyncing,
                                    onUsernameChange = viewModel::updateUsernameInput,
                                    onPasswordChange = viewModel::updatePasswordInput,
                                    onSignIn = viewModel::signIn,
                                    onSignOut = viewModel::signOut,
                                    onSyncPastes = viewModel::syncCloudPastes,
                                    onThemeModeChange = viewModel::setThemeMode
                                )
                            }

                            composable(
                                route = PasteBoxRoutes.DETAIL,
                                arguments = listOf(navArgument("pasteKey") { type = NavType.StringType })
                            ) { entry ->
                                val pasteKey = entry.arguments?.getString("pasteKey").orEmpty()
                                val pasteFlow = remember(pasteKey) { viewModel.observePaste(pasteKey) }
                                val paste by pasteFlow.collectAsStateWithLifecycle()

                                PasteDetailScreen(
                                    pasteKey = pasteKey,
                                    paste = paste,
                                    themeMode = userPrefs.themeMode,
                                    isSignedIn = !userPrefs.apiUserKey.isNullOrBlank(),
                                    onBack = { navController.popBackStack() },
                                    onEnsureLoaded = viewModel::ensurePasteContentLoaded,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDelete = { key, cloud ->
                                        viewModel.deletePaste(key, cloud) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onForkToEditor = { entity ->
                                        viewModel.loadIntoEditor(entity)
                                        navigateToTab(PasteBoxRoutes.COMPOSE)
                                    },
                                    onShowMessage = showMessage
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
