package com.mangaviewer.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.i18n.AppLocale
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.UiStrings
import com.mangaviewer.app.i18n.stringsFor
import com.mangaviewer.app.ui.components.FloatingNavigationBar
import com.mangaviewer.app.ui.components.MangaTab
import com.mangaviewer.app.ui.screens.DetailScreen
import com.mangaviewer.app.ui.screens.DownloadsScreen
import com.mangaviewer.app.ui.screens.FavoritesScreen
import com.mangaviewer.app.ui.screens.GateScreen
import com.mangaviewer.app.ui.screens.HistoryScreen
import com.mangaviewer.app.ui.screens.HomeScreen
import com.mangaviewer.app.ui.screens.LoginScreen
import com.mangaviewer.app.ui.screens.ReaderScreen
import com.mangaviewer.app.ui.screens.SearchScreen
import com.mangaviewer.app.ui.screens.SettingsScreen
import com.mangaviewer.app.ui.screens.TagBrowseScreen
import com.mangaviewer.app.ui.screens.TagScreen
import com.mangaviewer.app.ui.theme.MangaMotion
import com.mangaviewer.app.ui.theme.MangaTheme
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

private data class TabRoute(
    val route: String,
    val label: (UiStrings) -> String,
    val icon: ImageVector,
)

private val TAB_ROUTES = listOf(
    TabRoute("home", { it.nav.home }, Icons.Filled.Home),
    TabRoute("browse", { it.nav.browse }, Icons.Filled.Sell),
    TabRoute("favorites", { it.nav.favorites }, Icons.Filled.Favorite),
    TabRoute("downloads", { it.nav.downloads }, Icons.Filled.Download),
    TabRoute("settings", { it.nav.settings }, Icons.Filled.Settings),
)

private val TAB_ROUTE_NAMES = TAB_ROUTES.map { it.route }.toSet()

private fun String?.isTabRoute(): Boolean = this != null && this in TAB_ROUTE_NAMES

internal fun isHomeTabRefresh(currentRoute: String?, targetRoute: String): Boolean =
    targetRoute == "home" && currentRoute == "home"

/**
 * 一级 Tab 之间的切换（含返回栈 pop 回某个 Tab）不做页面级淡入淡出：
 * 两页同时组合并各跑一遍入场/共享元素动画，是底栏切换明显掉帧的主要来源。
 * 二级页面（详情、标签、阅读器等）仍保留淡入淡出走转场。
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    initialState.destination.route.isTabRoute() && targetState.destination.route.isTabRoute()

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabAwareEnter(): EnterTransition =
    if (isTabSwitch()) EnterTransition.None else fadeIn(tween(180))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabAwareExit(): ExitTransition =
    if (isTabSwitch()) ExitTransition.None else fadeOut(tween(140))

@Composable
fun MangaRoot(container: AppContainer) {
    val settingsRepo = container.settings
    val scope = rememberCoroutineScope()
    val settings by settingsRepo.settingsFlow.collectAsState(initial = null)
    val current = settings
    if (current == null) return
    val strings = stringsFor(current.language)
    LaunchedEffect(current.language) { AppLocale.apply(current.language) }
    CompositionLocalProvider(LocalStrings provides strings) {
        MangaTheme(current) {
            if (!current.adultConfirmed) {
                GateScreen(onConfirm = { scope.launch { settingsRepo.setAdultConfirmed(true) } })
                return@MangaTheme
            }
            val navController = rememberNavController()
            // tabs 与 onSelect 保持引用稳定，避免底栏 5 项跟着重组。
            val tabs = remember(strings) {
                TAB_ROUTES.map { MangaTab(it.route, it.label(strings), it.icon) }
            }
            val homeRefreshEvents = remember {
                MutableSharedFlow<Unit>(
                    extraBufferCapacity = 1,
                    onBufferOverflow = BufferOverflow.DROP_OLDEST,
                )
            }
            val onTabSelect = remember(navController, homeRefreshEvents) {
                { tab: MangaTab ->
                    val currentRoute = navController.currentBackStackEntry?.destination?.route
                    if (isHomeTabRefresh(currentRoute, tab.route)) {
                        homeRefreshEvents.tryEmit(Unit)
                    } else {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                    Unit
                }
            }

            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = "home",
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = { tabAwareEnter() },
                            exitTransition = { tabAwareExit() },
                            popEnterTransition = { tabAwareEnter() },
                            popExitTransition = { tabAwareExit() },
                            // Android 15/16 的预测式返回（手势 / 系统返回键）走 NavHost 的 predictivePop*
                            // 而非 popEnter/popExit；不传时默认用 DefaultNavTransitions：
                            // predictivePopExit = scaleOut(0.7f)，退出页会先缩小并悬留约半秒才消失
                            // （设置页没有页内返回按钮，只能系统返回，所以只在设置页→主页暴露）。
                            // 这里显式对齐普通 pop 的淡入淡出，去掉缩小动画。
                            predictivePopEnterTransition = { fadeIn(tween(180)) },
                            predictivePopExitTransition = { fadeOut(tween(140)) },
                        ) {
                            composable("home") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    HomeScreen(container, navController, homeRefreshEvents)
                                }
                            }
                            composable("browse") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    TagBrowseScreen(container, navController)
                                }
                            }
                            composable("search") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    SearchScreen(container, navController)
                                }
                            }
                            composable("favorites") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    FavoritesScreen(container, navController)
                                }
                            }
                            composable("downloads") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    DownloadsScreen(container, navController)
                                }
                            }
                            composable("settings") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    SettingsScreen(container, navController)
                                }
                            }
                            composable("login") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    LoginScreen(container, navController)
                                }
                            }
                            composable("history") {
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    HistoryScreen(container, navController)
                                }
                            }
                            composable("detail/{id}") { entry ->
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                                    DetailScreen(container, id, navController)
                                }
                            }
                            composable("reader/{id}?page={page}") { entry ->
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                                    val page = entry.arguments?.getString("page")?.toIntOrNull() ?: 1
                                    ReaderScreen(container, id, page, navController)
                                }
                            }
                            composable("tag/{type}/{id}?name={name}") { entry ->
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    val type = entry.arguments?.getString("type").orEmpty()
                                    val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                                    val name = entry.arguments?.getString("name").orEmpty()
                                    TagScreen(container, type, id, name, navController)
                                }
                            }
                        }

                        // 悬浮胶囊导航栏：叠在内容之上，仅 5 个一级 Tab 路由显示。
                        // 路由订阅收在底栏内部，导航时只重组底栏而不是整个 MangaRoot/NavHost。
                        MangaFloatingNavBar(
                            navController = navController,
                            tabs = tabs,
                            onSelect = onTabSelect,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MangaFloatingNavBar(
    navController: NavHostController,
    tabs: List<MangaTab>,
    onSelect: (MangaTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    AnimatedVisibility(
        visible = route.isTabRoute(),
        enter = slideInVertically(MangaMotion.defaultSpatialOffset) { it / 2 } +
            fadeIn(MangaMotion.fastEffects),
        exit = slideOutVertically(MangaMotion.fastEffectsOffset) { it / 2 } +
            fadeOut(MangaMotion.fastEffects),
        modifier = modifier,
    ) {
        FloatingNavigationBar(
            tabs = tabs,
            currentRoute = route,
            onSelect = onSelect,
        )
    }
}
