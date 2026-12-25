package com.panamatrip.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navOptions
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.durationLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.RecorderStatus
import com.panamatrip.app.features.destinationdetail.ui.DestinationDetailRoute
import com.panamatrip.app.features.directory.ui.DirectoryRoute
import com.panamatrip.app.features.explore.ui.ExploreRoute
import com.panamatrip.app.features.explore.ui.PostDetailRoute
import com.panamatrip.app.features.guides.ui.GuidesRoute
import com.panamatrip.app.features.postcomposer.ui.PostComposerRoute
import com.panamatrip.app.features.profile.ui.ProfileRoute
import com.panamatrip.app.features.routeplan.ui.RoutePlanRoute
import com.panamatrip.app.features.saved.ui.SavedRoute
import com.panamatrip.app.features.search.ui.SearchRoute
import com.panamatrip.app.features.settings.ui.SettingsRoute
import com.panamatrip.app.features.trackrecorder.service.RecorderSession
import com.panamatrip.app.features.trackrecorder.ui.TrackRecorderRoute
import com.panamatrip.app.features.update.ui.UpdateGateState
import com.panamatrip.app.features.update.ui.UpdateGateOverlay
import com.panamatrip.app.features.update.ui.UpdateViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

object Routes {
    const val EXPLORE = "explore"
    const val SAVED = "saved"
    const val GUIDES = "guides"
    const val SEARCH = "search"
    const val DIRECTORY = "directory"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val ROUTE = "route?destinationId={destinationId}"
    const val ROUTE_BASE = "route"
    const val DESTINATION_DETAIL = "destination/{destinationId}"
    const val POST_DETAIL = "post/{postId}"
    const val ARG_POST_ID = "postId"
    const val TRACK_RECORDER = "recorder?destinationId={destinationId}"
    const val TRACK_RECORDER_BASE = "recorder"
    const val POST_COMPOSER = "composer"
    const val ARG_TRACK_ID = "trackId"
    const val POST_COMPOSER_PATTERN = "composer?trackId={trackId}"

    /** Solo IDs viajan en la navegación; el material se resuelve en el VM. */
    fun postComposer(trackId: String? = null): String =
        if (trackId.isNullOrBlank()) {
            POST_COMPOSER
        } else {
            "$POST_COMPOSER?$ARG_TRACK_ID=${android.net.Uri.encode(trackId)}"
        }

    const val ARG_DESTINATION_ID = "destinationId"

    fun destination(destinationId: String): String = "destination/$destinationId"

    fun post(postId: String): String = "post/$postId"

    fun route(destinationId: String): String = "$ROUTE_BASE?$ARG_DESTINATION_ID=$destinationId"

    fun trackRecorder(destinationId: String? = null): String = destinationId
        ?.let { "$TRACK_RECORDER_BASE?$ARG_DESTINATION_ID=$it" }
        ?: TRACK_RECORDER_BASE
}

private data class BottomTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

/** Destinos principales de la barra: exactamente Inicio, Buscar, Guardado y Perfil. */
private val bottomTabs = listOf(
    BottomTab(Routes.EXPLORE, R.string.nav_explore, Icons.Rounded.Home),
    BottomTab(Routes.SEARCH, R.string.nav_search, Icons.Rounded.Search),
    BottomTab(Routes.SAVED, R.string.nav_saved, Icons.Rounded.Bookmark),
    BottomTab(Routes.PROFILE, R.string.nav_profile, Icons.Rounded.Person),
)

@Composable
fun PanamaTripApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = currentRoute != null && isTopLevelRoute(currentRoute)
    val snackbarHostState = remember { SnackbarHostState() }

    // La verificación de updates corre una vez por apertura de app; el estado
    // vive en DataStore para compartirlo con Configuración.
    val updateViewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.factory(container))
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val updateGateVisible = updateState is UpdateGateState.Visible &&
        (updateState as UpdateGateState.Visible).showGate

    // Sesión GPS global: sigue activa en segundo plano al cambiar entre pestañas.
    val recorderSession by container.trackRecorderController.session.collectAsStateWithLifecycle()
    val activeRecording = recorderSession as? RecorderSession.Active
    val isInRecorder = currentRoute?.startsWith(Routes.TRACK_RECORDER_BASE) == true
    val reducedMotion = LocalReducedMotion.current
    val useNavigationRail = LocalConfiguration.current.screenWidthDp >= EXPANDED_NAV_WIDTH_DP

    Box(modifier = Modifier.fillMaxSize()) {
        // Desenfoque nativo solo sobre el contenido subyacente (API 31+);
        // en API 26–30 el blur es no-op y el scrim del modal hace el trabajo.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(if (updateGateVisible) Modifier.blur(BACKGROUND_BLUR) else Modifier),
        ) {
            if (isTopLevel && useNavigationRail) {
                PanamaNavigationRail(
                    currentRoute = currentRoute,
                    onNavigate = { route -> navController.navigateToTab(route) },
                )
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (activeRecording != null && !isInRecorder) {
                            ActiveRecordingBanner(
                                session = activeRecording,
                                onOpenRecorder = {
                                    navController.navigate(Routes.trackRecorder(activeRecording.destinationId)) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.cardPadding, vertical = 6.dp)
                                    .then(
                                        if (!isTopLevel || useNavigationRail) {
                                            Modifier.windowInsetsPadding(
                                                WindowInsets.safeDrawing.only(
                                                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                                ),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                        }
                        if (isTopLevel && !useNavigationRail) {
                            PanamaBottomBar(
                                currentRoute = currentRoute,
                                onNavigate = { route -> navController.navigateToTab(route) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.EXPLORE,
                        modifier = Modifier.padding(innerPadding),
                        enterTransition = {
                            if (reducedMotion) {
                                EnterTransition.None
                            } else {
                                slideInHorizontally(
                                    animationSpec = PanamaMotion.spatial<IntOffset>(),
                                    initialOffsetX = { it / 10 },
                                ) + fadeIn(animationSpec = tween(FADE_MILLIS))
                            }
                        },
                        exitTransition = {
                            if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                fadeOut(animationSpec = tween(FADE_EXIT_MILLIS))
                            }
                        },
                        popEnterTransition = {
                            if (reducedMotion) {
                                EnterTransition.None
                            } else {
                                fadeIn(animationSpec = tween(FADE_MILLIS))
                            }
                        },
                        popExitTransition = {
                            if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                slideOutHorizontally(
                                    animationSpec = PanamaMotion.spatial<IntOffset>(),
                                    targetOffsetX = { it / 10 },
                                ) + fadeOut(animationSpec = tween(FADE_EXIT_MILLIS))
                            }
                        },
                    ) {
                        composable(
                            route = Routes.EXPLORE,
                            enterTransition = { TabEnter },
                            exitTransition = { TabExit },
                            popEnterTransition = { TabEnter },
                            popExitTransition = { TabExit },
                        ) {
                            ExploreRoute(
                                container = container,
                                onOpenDestination = { id -> navController.navigate(Routes.destination(id)) },
                                onOpenPost = { id -> navController.navigate(Routes.post(id)) },
                                onPlanRoute = { id -> navController.navigateToRoute(id) },
                                onOpenRecorder = { navController.navigate(Routes.trackRecorder()) },
                                onNewPost = { navController.navigate(Routes.POST_COMPOSER) },
                                onOpenSearch = { navController.navigateToTab(Routes.SEARCH) },
                            )
                        }
                        composable(
                            route = Routes.SEARCH,
                            enterTransition = { TabEnter },
                            exitTransition = { TabExit },
                            popEnterTransition = { TabEnter },
                            popExitTransition = { TabExit },
                        ) {
                            SearchRoute(
                                container = container,
                                onOpenDestination = { id -> navController.navigate(Routes.destination(id)) },
                                onOpenPost = { id -> navController.navigate(Routes.post(id)) },
                            )
                        }
                        composable(
                            route = Routes.DESTINATION_DETAIL,
                            arguments = listOf(
                                navArgument(Routes.ARG_DESTINATION_ID) { type = NavType.StringType },
                            ),
                        ) {
                            DestinationDetailRoute(
                                container = container,
                                onBack = { navController.popBackStack() },
                                onPlanRoute = { id -> navController.navigateToRoute(id) },
                                onOpenGuides = { navController.navigate(Routes.GUIDES) },
                            )
                        }
                        composable(
                            route = Routes.POST_DETAIL,
                            arguments = listOf(
                                navArgument(Routes.ARG_POST_ID) { type = NavType.StringType },
                            ),
                        ) {
                            PostDetailRoute(
                                container = container,
                                postId = it.arguments?.getString(Routes.ARG_POST_ID).orEmpty(),
                                onBack = { navController.popBackStack() },
                                onOpenDestination = { id -> navController.navigate(Routes.destination(id)) },
                                onPlanRoute = { id -> navController.navigateToRoute(id) },
                            )
                        }
                        composable(
                            route = Routes.ROUTE,
                            arguments = listOf(
                                navArgument(Routes.ARG_DESTINATION_ID) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) {
                            RoutePlanRoute(
                                container = container,
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navController.navigateToTab(Routes.EXPLORE)
                                    }
                                },
                                onExplore = { navController.navigateToTab(Routes.EXPLORE) },
                                onOpenRecorder = { destinationId ->
                                    navController.navigate(Routes.trackRecorder(destinationId))
                                },
                            )
                        }
                        composable(
                            route = Routes.SAVED,
                            enterTransition = { TabEnter },
                            exitTransition = { TabExit },
                            popEnterTransition = { TabEnter },
                            popExitTransition = { TabExit },
                        ) {
                            SavedRoute(
                                container = container,
                                onOpenDestination = { id -> navController.navigate(Routes.destination(id)) },
                                onExplore = { navController.navigateToTab(Routes.EXPLORE) },
                            )
                        }
                        composable(Routes.GUIDES) {
                            GuidesRoute(
                                container = container,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(Routes.DIRECTORY) {
                            DirectoryRoute(
                                container = container,
                                onBack = { navController.popBackStack() },
                                onOpenDestination = { id -> navController.navigate(Routes.destination(id)) },
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsRoute(
                                container = container,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(
                            route = Routes.PROFILE,
                            enterTransition = { TabEnter },
                            exitTransition = { TabExit },
                            popEnterTransition = { TabEnter },
                            popExitTransition = { TabExit },
                        ) {
                            ProfileRoute(
                                container = container,
                                onOpenDestination = { id -> navController.navigate(Routes.destination(id)) },
                                onExplore = { navController.navigateToTab(Routes.EXPLORE) },
                                onOpenGuides = { navController.navigate(Routes.GUIDES) },
                                onOpenDirectory = { navController.navigate(Routes.DIRECTORY) },
                                onOpenSaved = { navController.navigate(Routes.SAVED) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            )
                        }
                        composable(
                            route = Routes.TRACK_RECORDER,
                            arguments = listOf(
                                navArgument(Routes.ARG_DESTINATION_ID) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) {
                            TrackRecorderRoute(
                                container = container,
                                onBack = { navController.popBackStack() },
                                onTrackSaved = { trackId ->
                                    navController.navigate(Routes.postComposer(trackId))
                                },
                            )
                        }
                        composable(
                            route = Routes.POST_COMPOSER_PATTERN,
                            arguments = listOf(
                                navArgument(Routes.ARG_TRACK_ID) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) { entry ->
                            PostComposerRoute(
                                container = container,
                                initialTrackId = entry.arguments?.getString(Routes.ARG_TRACK_ID),
                                onBack = { navController.popBackStack() },
                                onPublished = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }

        if (updateGateVisible) {
            UpdateGateOverlay(
                state = updateState,
                onDismiss = updateViewModel::dismissUpdate,
            )
        }
    }
}

/**
 * Barra viva persistente mientras se graba un track y el usuario navega
 * por otras pestañas: muestra cronómetro, distancia y abre el grabador en un toque.
 */
@Composable
private fun ActiveRecordingBanner(
    session: RecorderSession.Active,
    onOpenRecorder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    val recording = session.status == RecorderStatus.RECORDING
    ThemeAwareCard(
        onClick = {
            haptics.segment()
            onOpenRecorder()
        },
        modifier = modifier,
        baseColor = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (recording) Icons.Rounded.FiberManualRecord else Icons.Rounded.Pause,
                contentDescription = null,
                tint = if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (recording) R.string.recorder_banner_active else R.string.recorder_banner_paused,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${durationLabel(session.snapshot.activeDurationMillis)} · ${distanceLabel(session.snapshot.distanceMeters)}",
                    style = MetricType.Small,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }
            Text(
                text = stringResource(R.string.recorder_banner_return),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/** Riel lateral adaptativo (tablets / horizontal >= 600dp) con los mismos 4 destinos. */
@Composable
private fun PanamaNavigationRail(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Start,
                ),
            ),
    ) {
        bottomTabs.forEach { tab ->
            val selected = currentRoute == tab.route
            val label = stringResource(tab.labelRes)
            NavigationRailItem(
                selected = selected,
                onClick = {
                    haptics.segment()
                    onNavigate(tab.route)
                },
                icon = {
                    Icon(imageVector = tab.icon, contentDescription = null)
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

/**
 * Barra inferior estilo «05 Pill Highlight»: detrás del ícono activo respira
 * una cápsula destacada (secondaryContainer) con etiqueta limpia debajo.
 * Superficies sólidas, sin transparencias.
 */
@Composable
private fun PanamaBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                    ),
                )
                .padding(horizontal = Dimens.tightGap, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            bottomTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                BottomPillItem(
                    selected = selected,
                    label = stringResource(tab.labelRes),
                    icon = tab.icon,
                    onClick = {
                        haptics.segment()
                        onNavigate(tab.route)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BottomPillItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val pillColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = PanamaMotion.spatial(reducedMotion),
        label = "bottomPillColor",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = PanamaMotion.spatial(reducedMotion),
        label = "bottomPillIconTint",
    )
    val pillScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.92f,
        animationSpec = PanamaMotion.bouncy(reducedMotion),
        label = "bottomPillScale",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minimumTouchTarget, minHeight = Dimens.minimumTouchTarget)
            .clip(RoundedCornerShape(Dimens.cardCorner))
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = pillScale
                    scaleY = pillScale
                }
                .background(color = pillColor, shape = RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.padding(2.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(
        route = route,
        navOptions = navOptions {
            popUpTo(graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            // La pestaña Mi Ruta nunca restaura argumentos de una visita vieja:
            // al entrar desde la barra se muestra la ruta activa, no un detalle.
            restoreState = route != Routes.ROUTE_BASE
        },
    )
}

/**
 * «Planificar ruta» entra a Mi Ruta como raíz de pestaña: limpia detalles
 * descartados hasta el inicio del grafo y no arrastra argumentos previos.
 */
private fun NavHostController.navigateToRoute(destinationId: String) {
    navigate(Routes.route(destinationId)) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = false
    }
}

private fun isTopLevelRoute(route: String): Boolean =
    route == Routes.EXPLORE ||
        route == Routes.SEARCH ||
        route == Routes.SAVED ||
        route == Routes.PROFILE

private const val FADE_MILLIS = 180
private const val FADE_EXIT_MILLIS = 120

// Microinteracción de pestañas (ui-moments «Leaf Tabs»): el cambio entre
// Inicio, Mi Ruta, Buscar y Perfil escala y desvanece con muelle suave;
// el slide lateral queda reservado a la pila de detalle (destinos, posts).
private val TabEnter: EnterTransition = scaleIn(
    animationSpec = PanamaMotion.spatial(),
    initialScale = TAB_SCALE,
) + fadeIn(animationSpec = tween(FADE_MILLIS))

private val TabExit: ExitTransition = scaleOut(
    animationSpec = PanamaMotion.spatial(),
    targetScale = TAB_SCALE,
) + fadeOut(animationSpec = tween(FADE_EXIT_MILLIS))

private const val TAB_SCALE = 0.96f

/** Desenfoque del contenedor de fondo tras el modal: única excepción permitida. */
private val BACKGROUND_BLUR = 16.dp
private const val EXPANDED_NAV_WIDTH_DP = 600
