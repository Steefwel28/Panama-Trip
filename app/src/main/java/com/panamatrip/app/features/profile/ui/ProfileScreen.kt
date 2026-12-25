package com.panamatrip.app.features.profile.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmergencyCardSheet
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.FullscreenImageDialog
import com.panamatrip.app.core.designsystem.component.OverlayTag
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.component.rememberArtworkBitmap
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.dateLabel
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.shortLabel
import com.panamatrip.app.core.designsystem.labels.speedLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.LocalResolvedTheme
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.intents.EmergencyIntents
import com.panamatrip.app.core.intents.launchFirstAvailable
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.PostMediaType
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.repository.ExportFormat
import com.panamatrip.app.features.saved.ui.CreateCollectionDialogPublic
import com.panamatrip.app.features.saved.ui.SavedUiState
import com.panamatrip.app.features.saved.ui.SavedViewModel
import com.panamatrip.app.features.saved.ui.TrackDetailSheet
import com.panamatrip.app.features.saved.ui.TrackExportSheet
import com.panamatrip.app.features.saved.ui.rememberTrackShareLauncher
import com.panamatrip.app.features.saved.ui.savedTabItems
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.passport.PassportBadge
import com.panamatrip.app.domain.passport.PassportCatalog
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.OdometerTier
import com.panamatrip.app.domain.profile.UserGender
import com.panamatrip.app.domain.profile.HeightUnit
import com.panamatrip.app.domain.profile.WeightUnit
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProfileRoute(
    container: com.panamatrip.app.di.AppContainer,
    onOpenDestination: (String) -> Unit,
    onExplore: () -> Unit,
    onOpenGuides: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.factory(container))
    val savedViewModel: SavedViewModel = viewModel(factory = SavedViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedState by savedViewModel.state.collectAsStateWithLifecycle()
    val editState by viewModel.editState.collectAsStateWithLifecycle()
    val cropRequest by viewModel.cropRequest.collectAsStateWithLifecycle()
    val snackbarHost = com.panamatrip.app.core.ui.LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareTrack = rememberTrackShareLauncher()
    var openedTrack by remember { mutableStateOf<RecordedTrack?>(null) }
    var exportTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateCollection by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(savedViewModel) {
        savedViewModel.notices.collect { notice ->
            snackbarHost.showSnackbar(context.getString(notice.noticeTextRes()))
        }
    }

    val runExport: (String, ExportFormat) -> Unit = { trackId, format ->
        scope.launch {
            savedViewModel.exportTrack(trackId, format)
                .onSuccess { file ->
                    shareTrack(file, format)
                    snackbarHost.showSnackbar(context.getString(R.string.saved_export_success))
                }
                .onFailure {
                    snackbarHost.showSnackbar(context.getString(R.string.saved_export_error))
                }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? -> uri?.let(viewModel::beginAvatarCrop) }
    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? -> uri?.let(viewModel::beginBannerCrop) }

    ProfileScreen(
        state = state,
        onSelectTab = viewModel::selectTab,
        onToggleLike = viewModel::toggleLike,
        onOpenDestination = onOpenDestination,
        onBadgesReviewed = viewModel::onBadgesReviewed,
        onSocialHint = {
            scope.launch {
                snackbarHost.showSnackbar(context.getString(R.string.profile_cloud_coming_soon))
            }
        },
        onRetry = viewModel::retry,
        onPickAvatar = {
            avatarPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onPickBanner = {
            bannerPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onSelectHeightUnit = viewModel::selectHeightUnit,
        onSelectWeightUnit = viewModel::selectWeightUnit,
        onOpenGuides = onOpenGuides,
        onOpenDirectory = onOpenDirectory,
        onOpenSaved = onOpenSaved,
        onOpenSettings = onOpenSettings,
        editState = editState,
        onEditName = viewModel::updateEditName,
        onEditHandle = viewModel::updateEditHandle,
        onEditBio = viewModel::updateEditBio,
        onEditGender = viewModel::updateEditGender,
        onEditHeight = viewModel::updateEditHeightInput,
        onEditWeight = viewModel::updateEditWeightInput,
        onEditBloodType = viewModel::updateEditBloodType,
        onSaveIdentity = viewModel::saveIdentity,
        onSavedConsumed = viewModel::consumeEditSaved,
        onExplore = onExplore,
        savedContent = {},
        savedState = savedState,
        onSelectSavedCollection = savedViewModel::selectCollection,
        onRequestNewCollection = { showCreateCollection = true },
        onUnsavePost = savedViewModel::unsave,
        onRetrySaved = savedViewModel::retry,
        onOpenTrack = { track -> openedTrack = track },
        onExportTrack = { trackId -> exportTrackId = trackId },
    )

    // Detalle de pista grabada con mapa real y métricas bento.
    openedTrack?.let { track ->
        val pointsFlow = remember(track.id) {
            container.trackRepository.observeTrackPoints(track.id)
        }
        TrackDetailSheet(
            track = track,
            pointsFlow = pointsFlow,
            healthConnectRepository = container.healthConnectRepository,
            onExport = { id ->
                openedTrack = null
                exportTrackId = id
            },
            onDismiss = { openedTrack = null },
        )
    }

    if (exportTrackId != null) {
        TrackExportSheet(
            onDismiss = { exportTrackId = null },
            onExport = { format ->
                val trackId = exportTrackId
                exportTrackId = null
                if (trackId != null) runExport(trackId, format)
            },
        )
    }

    if (showCreateCollection) {
        CreateCollectionDialogPublic(
            onDismiss = { showCreateCollection = false },
            onConfirm = { name ->
                savedViewModel.createCollection(name)
                showCreateCollection = false
            },
        )
    }

    // Encuadre a pantalla completa tras elegir avatar o fondo.
    cropRequest?.let { request ->
        ImageCropSheet(
            request = request,
            decoder = { uri -> container.imageCropper.decodePreview(uri) },
            onConfirm = viewModel::confirmCrop,
            onCancel = viewModel::cancelCrop,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onSelectTab: (ProfileTab) -> Unit,
    onToggleLike: (CommunityPost) -> Unit,
    onOpenDestination: (String) -> Unit,
    onBadgesReviewed: () -> Unit,
    onSocialHint: () -> Unit,
    onRetry: () -> Unit,
    onPickAvatar: () -> Unit,
    onPickBanner: () -> Unit,
    onSelectHeightUnit: (HeightUnit) -> Unit,
    onSelectWeightUnit: (WeightUnit) -> Unit,
    onOpenGuides: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenSettings: () -> Unit,
    onExplore: () -> Unit,
    editState: ProfileEditUiState,
    onEditName: (String) -> Unit,
    onEditHandle: (String) -> Unit,
    onEditBio: (String) -> Unit,
    onEditGender: (UserGender) -> Unit,
    onEditHeight: (String) -> Unit,
    onEditWeight: (String) -> Unit,
    onEditBloodType: (BloodType?) -> Unit,
    onSaveIdentity: () -> Unit,
    onSavedConsumed: () -> Unit,
    savedContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    savedState: SavedUiState? = null,
    onSelectSavedCollection: (String?) -> Unit = {},
    onRequestNewCollection: () -> Unit = {},
    onUnsavePost: (CommunityPost, String) -> Unit = { _, _ -> },
    onRetrySaved: () -> Unit = {},
    onOpenTrack: (RecordedTrack) -> Unit = {},
    onExportTrack: (String) -> Unit = {},
) {
    var showMenu by rememberSaveable { mutableStateOf(false) }
    var showOdometer by rememberSaveable { mutableStateOf(false) }
    var showBadges by rememberSaveable { mutableStateOf(false) }
    var showEditProfile by rememberSaveable { mutableStateOf(false) }
    var showEmergencyCard by rememberSaveable { mutableStateOf(false) }
    var showAffinity by rememberSaveable { mutableStateOf(false) }
    var fullscreenPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var fullscreenPhotoIsBanner by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberPanamaHaptics()
    val content = state as? ProfileUiState.Content

    // Desenfoque nativo solo en el fondo, detrás del modal sólido. En API
    // 26–30 el modificador es no-op y queda el scrim oscuro del bottom sheet.
    val anyModal = showMenu || showOdometer || showBadges ||
        showEditProfile || showEmergencyCard || showAffinity
    val backgroundModifier = if (anyModal) {
        modifier.fillMaxSize().blur(BACKGROUND_BLUR)
    } else {
        modifier.fillMaxSize()
    }

    when (state) {
        ProfileUiState.Loading -> Column(modifier = backgroundModifier) {
            ProfileHeader(
                content = content,
                onOpenMenu = { showMenu = true },
                onOpenBanner = {},
            )
            ScreenLoading()
        }
        is ProfileUiState.Error -> Column(modifier = backgroundModifier) {
            ProfileHeader(
                content = content,
                onOpenMenu = { showMenu = true },
                onOpenBanner = {},
            )
            ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = onRetry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
        }
        is ProfileUiState.Content -> {
            val listState = rememberLazyListState()
            val tabsItemIndex = if (state.ecosystems.isNotEmpty()) 4 else 3
            val tabsPinned by remember(tabsItemIndex) {
                derivedStateOf { listState.firstVisibleItemIndex >= tabsItemIndex }
            }

            // Scroll vertical unificado estilo Instagram: el banner sangra hasta el
            // borde físico superior y, al pasar las pestañas, una barra fija con
            // safeDrawing (statusBars) evita pisar reloj/notificaciones sin saltos.
            Box(modifier = backgroundModifier) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = Dimens.sectionGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    item(key = "profile-header") {
                        ProfileHeader(
                            content = state,
                            onOpenMenu = { showMenu = true },
                            onOpenBanner = {
                                val banner = state.bannerPath?.takeIf { it.isNotBlank() }
                                if (banner != null) {
                                    haptics.segment()
                                    fullscreenPhotoIsBanner = true
                                    fullscreenPhotoPath = banner
                                }
                            },
                        )
                    }
                    item(key = "profile-identity") {
                        IdentityBlock(
                            content = state,
                            onEditProfile = {
                                haptics.toggle(on = true)
                                showEditProfile = true
                            },
                            onSocialHint = onSocialHint,
                            onOpenAvatar = {
                                val avatar = state.avatarPath?.takeIf { it.isNotBlank() }
                                if (avatar != null) {
                                    haptics.segment()
                                    fullscreenPhotoIsBanner = false
                                    fullscreenPhotoPath = avatar
                                }
                            },
                        )
                    }
                    item(key = "profile-capsules") {
                        ExpeditionCapsules(
                            content = state,
                            onOpenOdometer = {
                                haptics.confirm()
                                showOdometer = true
                            },
                            onOpenBadges = {
                                haptics.confirm()
                                showBadges = true
                            },
                            modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                        )
                    }
                    if (state.ecosystems.isNotEmpty()) {
                        item(key = "profile-affinity") {
                            EcosystemBar(
                                shares = state.ecosystems,
                                onClick = {
                                    haptics.segment()
                                    showAffinity = true
                                },
                                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                            )
                        }
                    }
                    item(key = "profile-tabs") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ProfileTabs(
                                selected = state.tab,
                                onSelect = { tab ->
                                    haptics.segment()
                                    onSelectTab(tab)
                                },
                            )
                        }
                    }
                    when (state.tab) {
                        ProfileTab.POSTS -> {
                            if (state.posts.isEmpty()) {
                                item(key = "posts-empty") {
                                    EmptyState(
                                        title = stringResource(R.string.profile_posts_empty_title),
                                        body = stringResource(R.string.profile_posts_empty_body),
                                    )
                                }
                            } else {
                                items(state.posts, key = { "post-${it.id}" }) { post ->
                                    Box(modifier = Modifier.padding(horizontal = Dimens.cardPadding)) {
                                        ProfilePostRow(
                                            post = post,
                                            likesEnabled = !state.guestMode,
                                            onOpen = { onOpenDestination(post.destination.id) },
                                            onToggleLike = { onToggleLike(post) },
                                        )
                                    }
                                }
                            }
                        }
                        ProfileTab.LIKES -> {
                            if (state.likes.isEmpty()) {
                                item(key = "likes-empty") {
                                    EmptyState(
                                        title = stringResource(R.string.profile_likes_empty_title),
                                        body = stringResource(R.string.profile_likes_empty_body),
                                    )
                                }
                            } else {
                                items(state.likes, key = { "like-${it.id}" }) { post ->
                                    Box(modifier = Modifier.padding(horizontal = Dimens.cardPadding)) {
                                        ProfilePostRow(
                                            post = post,
                                            likesEnabled = !state.guestMode,
                                            onOpen = { onOpenDestination(post.destination.id) },
                                            onToggleLike = { onToggleLike(post) },
                                        )
                                    }
                                }
                            }
                        }
                        ProfileTab.ROUTES -> {
                            if (state.routes.isEmpty()) {
                                item(key = "routes-empty") {
                                    EmptyState(
                                        title = stringResource(R.string.profile_routes_empty_title),
                                        body = stringResource(R.string.profile_routes_empty_body),
                                    )
                                }
                            } else {
                                items(state.routes, key = { "route-${it.id}" }) { route ->
                                    val track = state.completedTracks.firstOrNull { it.id == route.id }
                                    Box(modifier = Modifier.padding(horizontal = Dimens.cardPadding)) {
                                        ProfileRouteRow(
                                            route = route,
                                            onClick = {
                                                if (track != null) {
                                                    haptics.segment()
                                                    onOpenTrack(track)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        ProfileTab.SAVED -> {
                            if (savedState != null) {
                                savedTabItems(
                                    state = savedState,
                                    showNewCollectionButton = true,
                                    onRequestNewCollection = onRequestNewCollection,
                                    onSelectCollection = onSelectSavedCollection,
                                    onUnsave = onUnsavePost,
                                    onRetry = onRetrySaved,
                                    onOpenDestination = onOpenDestination,
                                    onExplore = onExplore,
                                    onExportTrack = onExportTrack,
                                    onOpenTrack = onOpenTrack,
                                )
                            } else {
                                item(key = "saved-fallback") {
                                    savedContent()
                                }
                            }
                        }
                    }
                }

                // Barra fija de pestañas respetando safeDrawing (statusBars) al hacer scroll.
                if (tabsPinned) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                                ),
                            ),
                        ) {
                            ProfileTabs(
                                selected = state.tab,
                                onSelect = { tab ->
                                    haptics.segment()
                                    onSelectTab(tab)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAffinity && state is ProfileUiState.Content) {
        AffinityDetailSheet(
            shares = state.ecosystems,
            onDismiss = { showAffinity = false },
        )
    }

    fullscreenPhotoPath?.let { path ->
        FullscreenImageDialog(
            imagePath = path,
            contentDescription = stringResource(
                if (fullscreenPhotoIsBanner) {
                    R.string.profile_banner_description
                } else {
                    R.string.profile_avatar_description
                },
            ),
            onDismiss = { fullscreenPhotoPath = null },
        )
    }

    if (showOdometer && state is ProfileUiState.Content) {
        OdometerSheet(
            content = state,
            onDismiss = { showOdometer = false },
        )
    }
    if (showBadges && state is ProfileUiState.Content) {
        BadgesVitrinaSheet(
            content = state,
            onDismiss = {
                showBadges = false
                onBadgesReviewed()
            },
        )
    }
    if (showMenu) {
        MenuSheet(
            onEditProfile = {
                showMenu = false
                haptics.toggle(on = true)
                showEditProfile = true
            },
            onOpenDirectory = {
                showMenu = false
                onOpenDirectory()
            },
            onOpenGuides = {
                showMenu = false
                onOpenGuides()
            },
            onOpenSaved = {
                showMenu = false
                onOpenSaved()
            },
            onOpenEmergency = {
                showMenu = false
                showEmergencyCard = true
            },
            onOpenSettings = {
                showMenu = false
                onOpenSettings()
            },
            onDismiss = { showMenu = false },
        )
    }
    if (showEditProfile) {
        ProfileEditSheet(
            state = editState,
            avatarPath = content?.avatarPath,
            onDismiss = { showEditProfile = false },
            onSavedConsumed = onSavedConsumed,
            onPickAvatar = onPickAvatar,
            onPickBanner = onPickBanner,
            onEditName = onEditName,
            onEditHandle = onEditHandle,
            onEditBio = onEditBio,
            onEditGender = onEditGender,
            onEditHeight = onEditHeight,
            onSelectHeightUnit = onSelectHeightUnit,
            onEditWeight = onEditWeight,
            onSelectWeightUnit = onSelectWeightUnit,
            onEditBloodType = onEditBloodType,
            onSave = onSaveIdentity,
        )
    }
    if (showEmergencyCard && state is ProfileUiState.Content) {
        val context = LocalContext.current
        EmergencyCardSheet(
            userName = state.userName,
            emergency = state.emergency,
            heightUnit = state.heightUnit,
            weightUnit = state.weightUnit,
            onCall911 = { context.launchFirstAvailable(EmergencyIntents.dial911()) },
            onDismiss = { showEmergencyCard = false },
            onEdit = {
                showEmergencyCard = false
                showEditProfile = true
            },
        )
    }
}

/**
 * Banner superior a sangre con degradado oscuro sutil. Sin lápices ni
 * gestos escondidos: cambiar el fondo vive en «Editar perfil» y el menú ☰
 * es la única acción de esta cabecera.
 */
@Composable
private fun ProfileHeader(
    content: ProfileUiState.Content?,
    onOpenMenu: () -> Unit,
    onOpenBanner: () -> Unit,
) {
    val hasBanner = !content?.bannerPath.isNullOrBlank()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BANNER_HEIGHT)
            .then(if (hasBanner) Modifier.clickable(onClick = onOpenBanner) else Modifier),
    ) {
        TonalImage(
            imageUrl = content?.bannerPath,
            contentDescription = stringResource(R.string.profile_banner_description),
            seed = "profile-banner",
            modifier = Modifier.fillMaxSize(),
        )
        // Degradado sólido hacia la superficie: sin tarjetas translúcidas.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = 0.28f),
                            0.5f to Color.Transparent,
                            1f to MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        ),
                    ),
                ),
        )
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = Dimens.tightGap, end = Dimens.tightGap),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = CircleShape,
        ) {
            IconButton(onClick = onOpenMenu) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.profile_menu),
                )
            }
        }
    }
}

/**
 * Bloque de identidad estilo Instagram: avatar, nombre, @handle debajo a la
 * izquierda y bio. Sin lápiz sobre la foto: la edición de foto y fondo vive
 * en «Editar perfil». En modo invitado, una cápsula clara con la opción de
 * iniciar sesión o gestionar la cuenta local.
 */
@Composable
private fun IdentityBlock(
    content: ProfileUiState.Content,
    onEditProfile: () -> Unit,
    onSocialHint: () -> Unit,
    onOpenAvatar: () -> Unit,
) {
    val hasAvatar = !content.avatarPath.isNullOrBlank()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.cardPadding)
            .padding(top = Dimens.tightGap),
        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                TonalImage(
                    imageUrl = content.avatarPath,
                    contentDescription = stringResource(R.string.profile_avatar_description),
                    seed = "profile-avatar",
                    corner = 48.dp,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .then(if (hasAvatar) Modifier.clickable(onClick = onOpenAvatar) else Modifier),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Text(
                    text = content.userName.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Black,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // @handle pegado al nombre, fuera del banner.
                val handle = content.userHandle.takeIf { it.isNotBlank() && it != "@" }
                if (handle != null) {
                    Text(
                        text = handle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Métricas reales: Publicaciones cuenta los posts del usuario;
                // seguidores/seguidos son 0 real hasta que exista nube.
                Row(modifier = Modifier.fillMaxWidth()) {
                    ProfileStatColumn(
                        value = content.posts.size.toString(),
                        label = stringResource(R.string.profile_stats_posts),
                        onClick = null,
                        modifier = Modifier.weight(1f),
                    )
                    ProfileStatColumn(
                        value = "0",
                        label = stringResource(R.string.profile_stats_followers),
                        onClick = onSocialHint,
                        modifier = Modifier.weight(1f),
                    )
                    ProfileStatColumn(
                        value = "0",
                        label = stringResource(R.string.profile_stats_following),
                        onClick = onSocialHint,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (content.guestMode) {
            // Estado de invitado visible y con salida clara: el mismo editor
            // sirve para crear la cuenta local o gestionarla más tarde.
            ThemeAwareCard(
                baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(Dimens.cardCorner),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        TonalTag(
                            text = stringResource(R.string.profile_guest_badge),
                            tone = Tone.Neutral,
                        )
                        Text(
                            text = stringResource(R.string.profile_guest_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Button(onClick = onEditProfile, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.profile_guest_manage_account))
                    }
                }
            }
        }
        if (content.userBio.isNotBlank()) {
            Text(
                text = content.userBio,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProfileStatColumn(
    value: String,
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val clickable = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }
    Column(
        modifier = modifier.then(clickable),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Dos cápsulas compactas de expedición: odómetro y vitrina de insignias. */
@Composable
private fun ExpeditionCapsules(
    content: ProfileUiState.Content,
    onOpenOdometer: () -> Unit,
    onOpenBadges: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        CapsuleCard(
            title = stringResource(R.string.profile_capsule_odometer),
            headline = String.format(
                Locale.US,
                "%.1f %s",
                content.odometerMeters / METERS_PER_KILOMETER,
                stringResource(R.string.profile_stat_kilometer_unit),
            ),
            footnote = stringResource(content.odometerTier.labelRes()),
            onClick = onOpenOdometer,
            modifier = Modifier.weight(1f),
        )
        CapsuleCard(
            title = stringResource(R.string.profile_capsule_badges),
            headline = content.badges.size.toString(),
            footnote = stringResource(
                R.string.profile_passport_progress,
                content.passport.unlockedRegions,
                content.passport.totalRegions,
            ),
            onClick = onOpenBadges,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CapsuleCard(
    title: String,
    headline: String,
    footnote: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ThemeAwareCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = footnote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Odómetro animado: solo distancia válida a pie de tracks completados. */
@Composable
private fun OdometerCard(
    content: ProfileUiState.Content,
    modifier: Modifier = Modifier,
) {
    val animatedKm by animateFloatAsState(
        targetValue = content.odometerMeters / METERS_PER_KILOMETER,
        animationSpec = tween(durationMillis = 900),
        label = "odometer",
    )
    ThemeAwareCard(
        modifier = modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.profile_odometer_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = String.format(Locale.US, "%.1f", animatedKm),
                    style = MetricType.Large,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.profile_stat_kilometers),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                )
            }
            Text(
                text = stringResource(content.odometerTier.labelRes()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (content.metersToNextTier > 0) {
                    stringResource(
                        R.string.profile_odometer_next_tier,
                        distanceLabel(content.metersToNextTier),
                    )
                } else {
                    stringResource(R.string.profile_odometer_top_tier)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Geometrías Pixel de las medallas de la vitrina. */
private enum class PixelMedalGeometry { TILTED_PILL, SQUIRCLE, ARCH, CLOVER, SCALLOPED_SEAL }

private fun PassportBadge.medalGeometry(): PixelMedalGeometry = when (this) {
    PassportBadge.FIRST_STEP -> PixelMedalGeometry.TILTED_PILL
    PassportBadge.A_PURO_PULMON -> PixelMedalGeometry.CLOVER
    PassportBadge.CAZADOR_DE_AMANECERES -> PixelMedalGeometry.SCALLOPED_SEAL
    PassportBadge.DOS_OCEANOS -> PixelMedalGeometry.ARCH
    PassportBadge.A_PRUEBA_DE_BAJAREQUE -> PixelMedalGeometry.SQUIRCLE
}

private fun com.panamatrip.app.domain.passport.PassportRegion.medalGeometry(): PixelMedalGeometry =
    if (isComarca) PixelMedalGeometry.ARCH else PixelMedalGeometry.SQUIRCLE

/**
 * Vitrina unificada de insignias Pixel con conteo acumulado (xN): 10 provincias
 * + 6 comarcas y los retos de expedición, sin el concepto de Pasaporte.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BadgesVitrinaSheet(
    content: ProfileUiState.Content,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberPanamaHaptics()
    var selectedBadgeId by rememberSaveable { mutableStateOf<String?>(null) }

    val earnedById = content.badges.associateBy { it.badgeId }
    val recent = content.badges.take(RECENT_LIMIT)
    val badgeCells = PassportBadge.entries.map { it.toVitrinaCell(earnedById) }
    val projectCells = badgeCells.filter { it.featured }
    val achievementCells = badgeCells.filterNot { it.featured }

    // Aparición elástica de la vitrina + saludo táctil, con el patrón de la pantalla.
    val vitrinaScale = remember { Animatable(VITRINA_START_SCALE) }
    LaunchedEffect(Unit) {
        haptics.toggle(on = true)
        vitrinaScale.animateTo(1f, PanamaMotion.bouncy())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        val allCells = (projectCells + achievementCells +
            PassportCatalog.provinces.map { it.toVitrinaCell(earnedById) } +
            PassportCatalog.comarcas.map { it.toVitrinaCell(earnedById) }).associateBy { it.id }
        val selectedCell = selectedBadgeId?.let { allCells[it] }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = vitrinaScale.value
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            // Encabezado + tarjeta de descripción siempre visible arriba al tocar cualquier insignia.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Text(
                    text = stringResource(R.string.profile_capsule_badges),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.profile_passport_progress,
                        content.passport.unlockedRegions,
                        content.passport.totalRegions,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (selectedCell != null) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(Dimens.cardCorner),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.itemGap),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (selectedCell != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = selectedCell.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                TonalTag(
                                    text = if (selectedCell.count > 0) {
                                        stringResource(R.string.profile_badge_count_format, selectedCell.count)
                                    } else {
                                        stringResource(R.string.profile_badge_pending)
                                    },
                                    tone = if (selectedCell.count > 0) Tone.Primary else Tone.Neutral,
                                )
                            }
                            Text(
                                text = badgeCriteria(selectedCell.id),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.profile_badges_tap_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    top = Dimens.itemGap,
                    bottom = Dimens.sectionGap,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                // Las 3 insignias del proyecto (PNG propio) abren la vitrina en grande.
                item(key = "vitrina_project_grid") {
                    MedalGrid(
                        cells = projectCells,
                        selectedBadgeId = selectedBadgeId,
                        onSelect = { id ->
                            haptics.toggle(on = selectedBadgeId != id)
                            selectedBadgeId = if (selectedBadgeId == id) null else id
                        },
                    )
                }
                if (recent.isNotEmpty()) {
                    item(key = "vitrina_recent_title") {
                        VitrinaSectionTitle(text = stringResource(R.string.profile_badges_section_recent))
                    }
                    item(key = "vitrina_recent_grid") {
                        MedalGrid(
                            cells = recent.map { it.toVitrinaCell() },
                            selectedBadgeId = selectedBadgeId,
                            onSelect = { id ->
                                haptics.toggle(on = selectedBadgeId != id)
                                selectedBadgeId = if (selectedBadgeId == id) null else id
                            },
                        )
                    }
                }
                item(key = "vitrina_regions_title") {
                    VitrinaSectionTitle(text = stringResource(R.string.profile_badges_section_regions))
                }
                item(key = "vitrina_provinces_grid") {
                    MedalGrid(
                        cells = PassportCatalog.provinces.map { it.toVitrinaCell(earnedById) },
                        selectedBadgeId = selectedBadgeId,
                        onSelect = { id ->
                            haptics.toggle(on = selectedBadgeId != id)
                            selectedBadgeId = if (selectedBadgeId == id) null else id
                        },
                    )
                }
                item(key = "vitrina_comarcas_grid") {
                    MedalGrid(
                        cells = PassportCatalog.comarcas.map { it.toVitrinaCell(earnedById) },
                        selectedBadgeId = selectedBadgeId,
                        onSelect = { id ->
                            haptics.toggle(on = selectedBadgeId != id)
                            selectedBadgeId = if (selectedBadgeId == id) null else id
                        },
                    )
                }
                item(key = "vitrina_expedition_title") {
                    VitrinaSectionTitle(text = stringResource(R.string.profile_badges_section_expedition))
                }
                item(key = "vitrina_expedition_grid") {
                    MedalGrid(
                        cells = achievementCells,
                        selectedBadgeId = selectedBadgeId,
                        onSelect = { id ->
                            haptics.toggle(on = selectedBadgeId != id)
                            selectedBadgeId = if (selectedBadgeId == id) null else id
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun VitrinaSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(top = Dimens.itemGap),
    )
}

/** Celda de la vitrina: nombre, conteo xN, fecha, novedad y arte oficial. */
private data class MedalCell(
    val id: String,
    val name: String,
    val geometry: PixelMedalGeometry,
    val count: Int,
    val lastEarnedEpochMillis: Long?,
    val isNew: Boolean,
    /** Arte oficial de la insignia (puente, águila o volcán); nulo = geometría pura. */
    val artworkRes: Int? = null,
    /** Insignia del proyecto con arte PNG: se presenta completa y destacada. */
    val featured: Boolean = false,
)

/** Insignias principales con arte propio; el resto usa la geometría Pixel. */
private fun PassportBadge.artworkRes(): Int? = when (this) {
    // El ave nacional abre la colección.
    PassportBadge.FIRST_STEP -> R.drawable.badge_aguila_harpia
    // El puente que une los dos litorales.
    PassportBadge.DOS_OCEANOS -> R.drawable.badge_puente_americas
    // La cumbre dorada de la meta de 1 000 km.
    PassportBadge.A_PURO_PULMON -> R.drawable.badge_volcan_baru
    else -> null
}

@Composable
private fun BadgeAchievement.toVitrinaCell(): MedalCell {
    val region = PassportCatalog.all.firstOrNull { it.code == badgeId }
    val badge = PassportBadge.entries.firstOrNull { it.name == badgeId }
    return MedalCell(
        id = badgeId,
        name = region?.name ?: badge?.let { stringResForBadge(it) } ?: badgeId,
        geometry = region?.medalGeometry() ?: badge?.medalGeometry() ?: PixelMedalGeometry.SQUIRCLE,
        count = count,
        lastEarnedEpochMillis = if (count > 0) lastEarnedEpochMillis else null,
        isNew = isNew,
        artworkRes = badge?.artworkRes(),
        featured = badge?.artworkRes() != null,
    )
}

private fun com.panamatrip.app.domain.passport.PassportRegion.toVitrinaCell(
    earnedById: Map<String, BadgeAchievement>,
): MedalCell {
    val earned = earnedById[code]
    return MedalCell(
        id = code,
        name = name,
        geometry = medalGeometry(),
        count = earned?.count ?: 0,
        lastEarnedEpochMillis = earned?.takeIf { (it.count) > 0 }?.lastEarnedEpochMillis,
        isNew = earned?.isNew == true,
    )
}

@Composable
private fun PassportBadge.toVitrinaCell(
    earnedById: Map<String, BadgeAchievement>,
): MedalCell {
    val earned = earnedById[name]
    return MedalCell(
        id = name,
        name = stringResForBadge(this),
        geometry = medalGeometry(),
        count = earned?.count ?: 0,
        lastEarnedEpochMillis = earned?.takeIf { (it.count) > 0 }?.lastEarnedEpochMillis,
        isNew = earned?.isNew == true,
        artworkRes = artworkRes(),
        featured = artworkRes() != null,
    )
}

@Composable
private fun stringResForBadge(badge: PassportBadge): String = stringResource(badge.labelRes())

/** Cuadrícula de 3 columnas de medallas. */
@Composable
private fun MedalGrid(
    cells: List<MedalCell>,
    selectedBadgeId: String?,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        cells.chunked(VITRINA_COLUMNS).forEach { rowCells ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                rowCells.forEach { cell ->
                    MedalCellView(
                        cell = cell,
                        selected = cell.id == selectedBadgeId,
                        onClick = { onSelect(cell.id) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Celdas fantasma para mantener la cuadrícula alineada.
                repeat(VITRINA_COLUMNS - rowCells.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MedalCellView(
    cell: MedalCell,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.Transparent
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.innerCorner))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Contenedor cuadrado: la insignia nunca se deforma ni se recorta.
        val medalSize = if (cell.featured) MEDAL_FEATURED_SIZE else MEDAL_SIZE
        Box(
            modifier = Modifier
                .size(medalSize)
                .aspectRatio(1f),
        ) {
            // Arte oficial (PNG): se dibuja completo con Fit sobre superficie sólida;
            // las medallas de logros conservan la geometría Pixel. Celda pequeña:
            // submuestreo agresivo para no gastar memoria en insignias diminutas.
            val artwork = cell.artworkRes?.let { rememberArtworkBitmap(it, targetSizePx = 192).value }
            if (artwork != null) {
                val backing = if (cell.count > 0) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(backing, RoundedCornerShape(medalSize * 0.28f)),
                )
                Image(
                    bitmap = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    alpha = if (cell.count > 0) 1f else MEDAL_LOCKED_ARTWORK_ALPHA,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PixelMedal(
                    geometry = cell.geometry,
                    unlocked = cell.count > 0,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (cell.isNew && cell.count > 0) {
                OverlayTag(
                    text = stringResource(R.string.profile_badge_new),
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
        Text(
            text = cell.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (cell.count > 0) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
        Text(
            text = badgeCriteria(cell.id),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
        )
        if (cell.count > 0) {
            Text(
                text = stringResource(
                    R.string.profile_badge_last_captured,
                    cell.lastEarnedEpochMillis?.let { dateLabel(it) }
                        ?: stringResource(R.string.profile_badge_pending),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TonalTag(
                text = stringResource(R.string.profile_badge_count_format, cell.count),
                tone = Tone.Primary,
            )
        } else {
            Text(
                text = stringResource(R.string.profile_badge_pending),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

/** Medalla Pixel pura (fill + relieve + borde); gris y plana si está pendiente. */
@Composable
private fun PixelMedal(
    geometry: PixelMedalGeometry,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val fill = if (unlocked) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val relief = if (unlocked) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = when (geometry) {
            PixelMedalGeometry.TILTED_PILL -> Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(Offset(w * 0.14f, h * 0.3f), Size(w * 0.72f, h * 0.4f)),
                        CornerRadius(h * 0.2f, h * 0.2f),
                    ),
                )
            }

            PixelMedalGeometry.SQUIRCLE -> Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(Offset(w * 0.12f, h * 0.12f), Size(w * 0.76f, h * 0.76f)),
                        CornerRadius(w * 0.24f, h * 0.24f),
                    ),
                )
            }

            PixelMedalGeometry.ARCH -> Path().apply {
                addArc(Rect(Offset(w * 0.12f, h * 0.12f), Size(w * 0.76f, h * 1.4f)), 180f, 180f)
                close()
            }

            PixelMedalGeometry.CLOVER -> Path().apply {
                val radius = size.minDimension * 0.26f
                addOval(Rect(center = Offset(w * 0.34f, h * 0.34f), radius = radius))
                addOval(Rect(center = Offset(w * 0.66f, h * 0.34f), radius = radius))
                addOval(Rect(center = Offset(w * 0.34f, h * 0.66f), radius = radius))
                addOval(Rect(center = Offset(w * 0.66f, h * 0.66f), radius = radius))
            }

            PixelMedalGeometry.SCALLOPED_SEAL -> Path().apply {
                val middle = Offset(w / 2f, h / 2f)
                addOval(Rect(center = middle, radius = size.minDimension * 0.3f))
                repeat(8) { index ->
                    val angle = Math.toRadians((index * 45).toDouble())
                    val cx = middle.x + (Math.cos(angle) * w * 0.24f).toFloat()
                    val cy = middle.y + (Math.sin(angle) * h * 0.24f).toFloat()
                    addOval(Rect(center = Offset(cx, cy), radius = size.minDimension * 0.12f))
                }
            }
        }
        drawPath(path, fill)
        // Borde en relieve: trazo interior claro más contorno sólido.
        drawPath(path, relief.copy(alpha = 0.35f), style = Stroke(width = MEDAL_RELIEF_STROKE))
        drawPath(path, relief, style = Stroke(width = MEDAL_BORDER_STROKE))
    }
}

/** Criterio o ruta de captura de la insignia seleccionada. */
@Composable
private fun badgeCriteria(badgeId: String): String {
    PassportCatalog.all.firstOrNull { it.code == badgeId }?.let { region ->
        return stringResource(R.string.profile_badge_region_criteria, region.name)
    }
    return when (PassportBadge.entries.firstOrNull { it.name == badgeId }) {
        PassportBadge.FIRST_STEP -> stringResource(R.string.profile_badge_criteria_first_step)
        PassportBadge.A_PURO_PULMON -> stringResource(R.string.profile_badge_criteria_gold)
        PassportBadge.CAZADOR_DE_AMANECERES -> stringResource(R.string.profile_badge_criteria_dawn)
        PassportBadge.DOS_OCEANOS -> stringResource(R.string.profile_badge_criteria_oceans)
        PassportBadge.A_PRUEBA_DE_BAJAREQUE -> stringResource(R.string.profile_badge_criteria_rain)
        null -> ""
    }
}

/** Hoja informativa de «Tu afinidad»: explica los porcentajes sin salir de Perfil. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AffinityDetailSheet(
    shares: List<EcosystemShareUi>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.primaryContainer,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.profile_ecosystem_eyebrow),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.profile_affinity_sheet_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            shares.forEachIndexed { index, share ->
                val percent = (share.share * 100f).roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = share.ecosystem.displayName(),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$percent%",
                            style = MetricType.Small,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(share.share.coerceIn(0.04f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(colors[index % colors.size]),
                        )
                    }
                }
            }
        }
    }
}

/** Barra de afinidad por ecosistema; tocarla abre su desglose dentro de Perfil. */
@Composable
private fun EcosystemBar(
    shares: List<EcosystemShareUi>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (shares.isEmpty()) return
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.primaryContainer,
    )
    ThemeAwareCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.profile_ecosystem_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
            ) {
                shares.forEachIndexed { index, share ->
                    Box(
                        modifier = Modifier
                            .weight(share.share.coerceAtLeast(MIN_ECOSYSTEM_SHARE))
                            .fillMaxHeight()
                            .background(colors[index % colors.size]),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                shares.forEach { share ->
                    Text(
                        text = stringResource(
                            R.string.profile_ecosystem_share,
                            share.ecosystem.displayName(),
                            (share.share * 100f).roundToInt(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val FADE_MILLIS = 180
private const val FADE_EXIT_MILLIS = 90
private const val MIN_ECOSYSTEM_SHARE = 0.04f
private const val METERS_PER_KILOMETER = 1_000.0f
private const val VITRINA_COLUMNS = 3
private const val RECENT_LIMIT = 6
private const val MEDAL_BORDER_STROKE = 6f
private const val MEDAL_RELIEF_STROKE = 14f
private const val MEDAL_LOCKED_ARTWORK_ALPHA = 0.35f
private const val VITRINA_START_SCALE = 0.94f
private val BACKGROUND_BLUR = 16.dp
private val BANNER_HEIGHT = 176.dp
private val MEDAL_SIZE = 72.dp
private val MEDAL_FEATURED_SIZE = 96.dp

private fun OdometerTier.labelRes(): Int = when (this) {
    OdometerTier.PRIMER_PASO -> R.string.profile_tier_first_step
    OdometerTier.TROCHA_DE_BARRIO -> R.string.profile_tier_neighborhood
    OdometerTier.SENDERO_DE_SEMANA -> R.string.profile_tier_weekend
    OdometerTier.GUIA_DE_TROCHA -> R.string.profile_tier_guide
    OdometerTier.VETERANO_DEL_ISTMO -> R.string.profile_tier_veteran
    OdometerTier.A_PURO_PULMON -> R.string.profile_tier_gold
}

private fun PassportBadge.labelRes(): Int = when (this) {
    PassportBadge.FIRST_STEP -> R.string.profile_badge_first_step
    PassportBadge.A_PURO_PULMON -> R.string.profile_badge_gold
    PassportBadge.CAZADOR_DE_AMANECERES -> R.string.profile_badge_dawn
    PassportBadge.DOS_OCEANOS -> R.string.profile_badge_oceans
    PassportBadge.A_PRUEBA_DE_BAJAREQUE -> R.string.profile_badge_rain
}

/**
 * Fila de pestañas del perfil sin recortes laterales:
 * - En pantallas estándar (>= 340 dp y escala tipográfica <= 1.15x) distribuye las 4
 *   pestañas completas a ancho total sin recortar palabras ni sombras táctiles.
 * - En pantallas muy estrechas o tipografía ampliada de accesibilidad activa scroll
 *   horizontal limpio (sin velos laterales que tapen texto).
 * - Targets táctiles >= 48 dp, contraste WCAG AA y aislamiento OLED puro (#000000)
 *   plano frente a Neomorphism y Skeuomorphism.
 */
@Composable
private fun ProfileTabs(
    selected: ProfileTab,
    onSelect: (ProfileTab) -> Unit,
) {
    val isOled = LocalResolvedTheme.current.isOled
    val reducedMotion = LocalReducedMotion.current
    val fontScale = LocalDensity.current.fontScale
    val scrollState = rememberScrollState()
    val tabShape = RoundedCornerShape(Dimens.innerCorner)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val fitsWithoutScroll = maxWidth >= PROFILE_TABS_FIT_MIN_WIDTH && fontScale <= PROFILE_TABS_MAX_FIT_FONT_SCALE

        LaunchedEffect(selected, fitsWithoutScroll) {
            if (!fitsWithoutScroll) {
                val target = when (selected) {
                    ProfileTab.entries.first() -> 0
                    ProfileTab.entries.last() -> scrollState.maxValue
                    else -> return@LaunchedEffect
                }
                if (reducedMotion) {
                    scrollState.scrollTo(target)
                } else {
                    scrollState.animateScrollTo(target)
                }
            }
        }

        val rowModifier = if (fitsWithoutScroll) {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = Dimens.cardPadding, vertical = 10.dp)
        }

        Row(
            modifier = rowModifier,
            horizontalArrangement = if (fitsWithoutScroll) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.spacedBy(Dimens.tightGap)
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val tabLabel = tab.label()
                val horizontalPad = if (fitsWithoutScroll) 10.dp else 14.dp
                ProfileTabPill(
                    label = tabLabel,
                    selected = isSelected,
                    isOled = isOled,
                    shape = tabShape,
                    horizontalPadding = horizontalPad,
                    onClick = { onSelect(tab) },
                )
            }
        }
    }
}

@Composable
private fun ProfileTabPill(
    label: String,
    selected: Boolean,
    isOled: Boolean,
    shape: RoundedCornerShape,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val labelStyle = MaterialTheme.typography.labelMedium.copy(
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
    )
    if (selected) {
        if (isOled) {
            // OLED puro (#000000): píldora sólida y plana de alto contraste AA sin sombras.
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = Dimens.minimumTouchTarget,
                        minHeight = Dimens.minimumTouchTarget,
                    )
                    .clip(shape)
                    .selectable(
                        selected = true,
                        role = Role.Tab,
                        onClick = onClick,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = Dimens.minimumTouchTarget)
                        .padding(horizontal = horizontalPadding, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = labelStyle,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        } else {
            // Neomorphism / Skeuomorphism: sin clip previo para que las sombras no se recorten.
            ThemeAwareCard(
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = Dimens.minimumTouchTarget,
                        minHeight = Dimens.minimumTouchTarget,
                    ),
                shape = shape,
                baseColor = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = Dimens.minimumTouchTarget,
                            minHeight = Dimens.minimumTouchTarget,
                        )
                        .selectable(
                            selected = true,
                            role = Role.Tab,
                            onClick = onClick,
                        )
                        .padding(horizontal = horizontalPadding, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = labelStyle,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .defaultMinSize(
                    minWidth = Dimens.minimumTouchTarget,
                    minHeight = Dimens.minimumTouchTarget,
                )
                .clip(shape)
                .selectable(
                    selected = false,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .padding(horizontal = horizontalPadding, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = labelStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private val PROFILE_TABS_FIT_MIN_WIDTH = 340.dp
private const val PROFILE_TABS_MAX_FIT_FONT_SCALE = 1.15f

@Composable
private fun ProfileTab.label(): String = stringResource(
    when (this) {
        ProfileTab.POSTS -> R.string.profile_tab_posts
        ProfileTab.ROUTES -> R.string.profile_tab_routes
        ProfileTab.SAVED -> R.string.profile_tab_saved
        ProfileTab.LIKES -> R.string.profile_tab_likes
    },
)

@Composable
private fun PostList(
    posts: List<CommunityPost>,
    emptyTitle: String,
    emptyBody: String,
    likesEnabled: Boolean,
    onToggleLike: (CommunityPost) -> Unit,
    onOpenDestination: (String) -> Unit,
) {
    if (posts.isEmpty()) {
        EmptyState(title = emptyTitle, body = emptyBody)
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = Dimens.cardPadding,
            end = Dimens.cardPadding,
            top = Dimens.itemGap,
            bottom = Dimens.sectionGap,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        items(posts, key = { it.id }) { post ->
            ProfilePostRow(
                post = post,
                likesEnabled = likesEnabled,
                onOpen = { onOpenDestination(post.destination.id) },
                onToggleLike = { onToggleLike(post) },
            )
        }
    }
}

@Composable
private fun ProfilePostRow(
    post: CommunityPost,
    likesEnabled: Boolean,
    onOpen: () -> Unit,
    onToggleLike: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            // Miniatura de la publicación: la primera foto del carrusel (o su
            // portada legacy); los videos se ven con el sello de play.
            val cover = post.media.firstOrNull()
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(Dimens.innerCorner)),
                contentAlignment = Alignment.Center,
            ) {
                if (cover?.type == PostMediaType.VIDEO) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = PanamaIcons.Play,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                } else {
                    TonalImage(
                        imageUrl = cover?.uri ?: post.imageUrl,
                        contentDescription = null,
                        seed = post.id,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.destination.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.profile_likes_count, post.likeCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onToggleLike,
                enabled = likesEnabled,
            ) {
                Icon(
                    imageVector = if (post.isLiked) PanamaIcons.Heart else PanamaIcons.HeartOutline,
                    contentDescription = stringResource(R.string.action_like),
                    tint = if (post.isLiked && likesEnabled) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Icon(
                imageVector = PanamaIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(Dimens.iconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProfileRouteRow(
    route: ProfileRouteUi,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = route.name.ifBlank {
                        stringResource(R.string.profile_route_free)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.profile_route_meta,
                        distanceLabel(route.distanceMeters),
                        dateLabel(route.finishedAtEpochMillis),
                    ),
                    style = MetricType.Small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                    Text(
                        text = elevationLabel(route.elevationGainMeters),
                        style = MetricType.Small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = speedLabel(route.averageSpeedKmh),
                        style = MetricType.Small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = PanamaIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(Dimens.iconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Odómetro a papel completo dentro de su modal sólido. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OdometerSheet(
    content: ProfileUiState.Content,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        OdometerCard(
            content = content,
            modifier = Modifier.padding(bottom = Dimens.sectionGap),
        )
    }
}

/**
 * Menú ☰ del Perfil: atajos a los directorios y servicios. Configuración es
 * un ítem más que abre su propia pantalla (tema, ruta, privacidad, updates).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuSheet(
    onEditProfile: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenGuides: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenEmergency: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberPanamaHaptics()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    bottom = Dimens.sectionGap,
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.profile_menu),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedButton(
                onClick = onEditProfile,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.profile_edit_title))
            }
            OutlinedButton(
                onClick = onOpenDirectory,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.directory_title))
            }
            OutlinedButton(
                onClick = onOpenGuides,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = PanamaIcons.Verified,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_guides_directory))
            }
            OutlinedButton(
                onClick = onOpenSaved,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.menu_saved))
            }
            OutlinedButton(
                onClick = onOpenEmergency,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Emergency,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.emergency_card_title))
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_title))
            }
        }
    }
}

