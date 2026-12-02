package com.panamatrip.app.features.profile.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.intents.EmergencyIntents
import com.panamatrip.app.core.intents.launchFirstAvailable
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.passport.PassportBadge
import com.panamatrip.app.domain.passport.PassportCatalog
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.OdometerTier
import com.panamatrip.app.domain.profile.UserGender
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ProfileRoute(
    container: com.panamatrip.app.di.AppContainer,
    onOpenDestination: (String) -> Unit,
    onExplore: () -> Unit,
    onOpenGuides: () -> Unit,
) {
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editState by viewModel.editState.collectAsStateWithLifecycle()
    val snackbarHost = com.panamatrip.app.core.ui.LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? -> uri?.let(viewModel::setAvatar) }
    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? -> uri?.let(viewModel::setBanner) }

    ProfileScreen(
        state = state,
        onSelectTab = viewModel::selectTab,
        onToggleLike = viewModel::toggleLike,
        onOpenDestination = onOpenDestination,
        onSetPreferredVehicle = viewModel::setPreferredVehicle,
        onSetPreferredFuel = viewModel::setPreferredFuelType,
        onSetCashAlerts = viewModel::setCashAlerts,
        onWipeAllData = viewModel::wipeAllData,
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
        onOpenGuides = onOpenGuides,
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
        savedContent = {
            com.panamatrip.app.features.saved.ui.SavedRoute(
                container = container,
                onOpenDestination = onOpenDestination,
                onExplore = onExplore,
                showHeader = false,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onSelectTab: (ProfileTab) -> Unit,
    onToggleLike: (CommunityPost) -> Unit,
    onOpenDestination: (String) -> Unit,
    onSetPreferredVehicle: (VehicleType) -> Unit,
    onSetPreferredFuel: (FuelType) -> Unit,
    onSetCashAlerts: (Boolean) -> Unit,
    onWipeAllData: () -> Unit,
    onBadgesReviewed: () -> Unit,
    onSocialHint: () -> Unit,
    onRetry: () -> Unit,
    onPickAvatar: () -> Unit,
    onPickBanner: () -> Unit,
    onOpenGuides: () -> Unit,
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
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showOdometer by rememberSaveable { mutableStateOf(false) }
    var showBadges by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showEditProfile by rememberSaveable { mutableStateOf(false) }
    var showEmergencyCard by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberPanamaHaptics()
    val content = state as? ProfileUiState.Content

    // Desenfoque nativo solo en el fondo, detrás del modal sólido. En API
    // 26–30 el modificador es no-op y queda el scrim oscuro del bottom sheet.
    val anyModal = showSettings || showOdometer || showBadges || showDeleteConfirm ||
        showEditProfile || showEmergencyCard
    val backgroundModifier = if (anyModal) {
        modifier.fillMaxSize().blur(BACKGROUND_BLUR)
    } else {
        modifier.fillMaxSize()
    }

    Column(modifier = backgroundModifier) {
        ProfileHeader(
            content = content,
            onOpenSettings = { showSettings = true },
            onPickBanner = onPickBanner,
        )

        when (state) {
            ProfileUiState.Loading -> ScreenLoading()
            is ProfileUiState.Error -> ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = onRetry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            is ProfileUiState.Content -> {
                IdentityBlock(
                    content = state,
                    onEditProfile = {
                        haptics.toggle(on = true)
                        showEditProfile = true
                    },
                    onSocialHint = onSocialHint,
                )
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
                    modifier = Modifier.padding(
                        start = Dimens.cardPadding,
                        end = Dimens.cardPadding,
                        top = Dimens.itemGap,
                    ),
                )
                EcosystemBar(
                    shares = state.ecosystems,
                    onClick = {
                        haptics.segment()
                        onExplore()
                    },
                    modifier = Modifier.padding(
                        start = Dimens.cardPadding,
                        end = Dimens.cardPadding,
                        top = Dimens.itemGap,
                    ),
                )
                ProfileTabs(
                    selected = state.tab,
                    onSelect = { tab ->
                        haptics.segment()
                        onSelectTab(tab)
                    },
                )
                AnimatedContent(
                    targetState = state.tab,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        (
                            fadeIn(animationSpec = tween(FADE_MILLIS)) +
                                slideInHorizontally(
                                    animationSpec = PanamaMotion.spatial<IntOffset>(),
                                    initialOffsetX = { it / 12 },
                                )
                            ).togetherWith(fadeOut(animationSpec = tween(FADE_EXIT_MILLIS)))
                    },
                    label = "profile-tabs",
                ) { tab ->
                    when (tab) {
                        ProfileTab.POSTS -> PostList(
                            posts = state.posts,
                            emptyTitle = stringResource(R.string.profile_posts_empty_title),
                            emptyBody = stringResource(R.string.profile_posts_empty_body),
                            onToggleLike = onToggleLike,
                            onOpenDestination = onOpenDestination,
                        )
                        ProfileTab.LIKES -> PostList(
                            posts = state.likes,
                            emptyTitle = stringResource(R.string.profile_likes_empty_title),
                            emptyBody = stringResource(R.string.profile_likes_empty_body),
                            onToggleLike = onToggleLike,
                            onOpenDestination = onOpenDestination,
                        )
                        ProfileTab.ROUTES -> RouteList(routes = state.routes)
                        ProfileTab.SAVED -> savedContent()
                    }
                }
            }
        }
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
    if (showSettings && state is ProfileUiState.Content) {
        SettingsSheet(
            preferredVehicle = state.preferredVehicle,
            preferredFuel = state.preferredFuelType,
            cashAlertsEnabled = state.cashAlertsEnabled,
            onSetPreferredVehicle = onSetPreferredVehicle,
            onSetPreferredFuel = onSetPreferredFuel,
            onSetCashAlerts = onSetCashAlerts,
            onOpenGuides = {
                showSettings = false
                onOpenGuides()
            },
            onOpenEmergency = {
                showSettings = false
                showEmergencyCard = true
            },
            onDeleteAccount = {
                showSettings = false
                showDeleteConfirm = true
            },
            onDismiss = { showSettings = false },
        )
    }
    if (showEditProfile) {
        ProfileEditSheet(
            state = editState,
            avatarPath = content?.avatarPath,
            onDismiss = { showEditProfile = false },
            onSavedConsumed = onSavedConsumed,
            onPickAvatar = onPickAvatar,
            onEditName = onEditName,
            onEditHandle = onEditHandle,
            onEditBio = onEditBio,
            onEditGender = onEditGender,
            onEditHeight = onEditHeight,
            onEditWeight = onEditWeight,
            onEditBloodType = onEditBloodType,
            onSave = onSaveIdentity,
        )
    }
    if (showEmergencyCard && state is ProfileUiState.Content) {
        val context = LocalContext.current
        EmergencyCardSheet(
            userName = state.userName,
            emergency = state.emergency,
            onCall911 = { context.launchFirstAvailable(EmergencyIntents.dial911()) },
            onDismiss = { showEmergencyCard = false },
            onEdit = {
                showEmergencyCard = false
                showEditProfile = true
            },
        )
    }
    if (showDeleteConfirm) {
        DeleteAllDataDialog(
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                haptics.confirm()
                onWipeAllData()
            },
        )
    }
}

/**
 * Banner superior a sangre con degradado oscuro sutil: botón «+» a la
 * izquierda, @handle centrado y menú ☰ arriba a la derecha.
 */
@Composable
private fun ProfileHeader(
    content: ProfileUiState.Content?,
    onOpenSettings: () -> Unit,
    onPickBanner: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BANNER_HEIGHT),
    ) {
        TonalImage(
            imageUrl = content?.bannerPath,
            contentDescription = stringResource(R.string.profile_banner_description),
            seed = "profile-banner",
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onPickBanner),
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
        IconButton(
            onClick = onPickBanner,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = Dimens.tightGap),
        ) {
            Icon(
                imageVector = PanamaIcons.Plus,
                contentDescription = stringResource(R.string.profile_edit_banner),
                tint = Color.White,
            )
        }
        Text(
            // userHandle ya se persiste con una sola @: nunca se duplica.
            text = content?.userHandle?.takeIf { it.isNotBlank() && it != "@" }
                ?: stringResource(R.string.profile_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp),
        )
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = Dimens.tightGap),
        ) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = stringResource(R.string.profile_menu),
                tint = Color.White,
            )
        }
    }
}

/** Bloque de identidad estilo Instagram: avatar, nombre, métricas y bio. */
@Composable
private fun IdentityBlock(
    content: ProfileUiState.Content,
    onEditProfile: () -> Unit,
    onSocialHint: () -> Unit,
) {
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
                        .clip(CircleShape),
                )
                FilledIconButton(
                    onClick = onEditProfile,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.profile_edit_identity),
                        modifier = Modifier.size(18.dp),
                    )
                }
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
                if (content.guestMode) {
                    TonalTag(
                        text = stringResource(R.string.profile_guest_badge),
                        tone = Tone.Neutral,
                    )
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = Dimens.cardPadding,
                end = Dimens.cardPadding,
                bottom = Dimens.sectionGap,
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            item(key = "vitrina_header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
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
                    }
                }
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
                    cells = PassportBadge.entries.map { it.toVitrinaCell(earnedById) },
                    selectedBadgeId = selectedBadgeId,
                    onSelect = { id ->
                        haptics.toggle(on = selectedBadgeId != id)
                        selectedBadgeId = if (selectedBadgeId == id) null else id
                    },
                )
            }
            item(key = "vitrina_criteria") {
                AnimatedVisibility(visible = selectedBadgeId != null, enter = fadeIn()) {
                    val criteria = selectedBadgeId?.let { badgeCriteria(it) } ?: ""
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(Dimens.cardCorner),
                    ) {
                        Text(
                            text = criteria,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(Dimens.cardPadding),
                        )
                    }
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.innerCorner))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Arte oficial enmarcado en la geometría; el resto queda en Pixel puro.
        val artwork = cell.artworkRes?.let { rememberArtworkBitmap(it).value }
        Box {
            PixelMedal(
                geometry = cell.geometry,
                unlocked = cell.count > 0,
                artwork = artwork,
                modifier = Modifier.size(MEDAL_SIZE),
            )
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
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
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

/** Medalla Pixel con arte oficial enmarcado y borde en relieve; gris si pendiente. */
@Composable
private fun PixelMedal(
    geometry: PixelMedalGeometry,
    unlocked: Boolean,
    artwork: ImageBitmap? = null,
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
        // Arte oficial recortado por la geometría: apagado si sigue pendiente.
        if (artwork != null && artwork.width > 0 && artwork.height > 0) {
            clipPath(path) {
                val scale = min(size.width / artwork.width, size.height / artwork.height) *
                    MEDAL_ARTWORK_BLEED
                val dstWidth = artwork.width * scale
                val dstHeight = artwork.height * scale
                drawImage(
                    image = artwork,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(artwork.width, artwork.height),
                    dstOffset = IntOffset(
                        ((size.width - dstWidth) / 2f).toInt(),
                        ((size.height - dstHeight) / 2f).toInt(),
                    ),
                    dstSize = IntSize(dstWidth.toInt(), dstHeight.toInt()),
                    alpha = if (unlocked) 1f else MEDAL_LOCKED_ARTWORK_ALPHA,
                )
            }
        }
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

/** Barra de afinidad por ecosistema; tocarla lleva al explorador. */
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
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
private const val MEDAL_ARTWORK_BLEED = 1.12f
private const val MEDAL_LOCKED_ARTWORK_ALPHA = 0.35f
private val BACKGROUND_BLUR = 16.dp
private val BANNER_HEIGHT = 176.dp
private val MEDAL_SIZE = 72.dp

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

@Composable
private fun ProfileTabs(
    selected: ProfileTab,
    onSelect: (ProfileTab) -> Unit,
) {
    ScrollableTabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.primary,
        edgePadding = Dimens.cardPadding,
        divider = {},
    ) {
        ProfileTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    Text(
                        text = tab.label(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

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
    onToggleLike: (CommunityPost) -> Unit,
    onOpenDestination: (String) -> Unit,
) {
    if (posts.isEmpty()) {
        EmptyState(title = emptyTitle, body = emptyBody)
        return
    }
    LazyColumn(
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
                onOpen = { onOpenDestination(post.destination.id) },
                onToggleLike = { onToggleLike(post) },
            )
        }
    }
}

@Composable
private fun ProfilePostRow(
    post: CommunityPost,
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
            IconButton(onClick = onToggleLike) {
                Icon(
                    imageVector = if (post.isLiked) PanamaIcons.Heart else PanamaIcons.HeartOutline,
                    contentDescription = stringResource(R.string.action_like),
                    tint = if (post.isLiked) {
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
private fun RouteList(routes: List<ProfileRouteUi>) {
    if (routes.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.profile_routes_empty_title),
            body = stringResource(R.string.profile_routes_empty_body),
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = Dimens.cardPadding,
            end = Dimens.cardPadding,
            top = Dimens.itemGap,
            bottom = Dimens.sectionGap,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        items(routes, key = { it.id }) { route ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(Dimens.innerCorner),
            ) {
                Column(modifier = Modifier.padding(Dimens.cardPadding)) {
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
            }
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

/** Confirmación doble con texto ELIMINAR: borrado total de fábrica. */
@Composable
private fun DeleteAllDataDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var confirmation by rememberSaveable { mutableStateOf("") }
    val enabled = confirmation.trim().equals(CONFIRM_WORD, ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text(stringResource(R.string.settings_delete_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                Text(
                    text = stringResource(R.string.settings_delete_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = { Text(stringResource(R.string.settings_delete_confirm_type_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(R.string.settings_delete_confirm_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_delete_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    preferredVehicle: VehicleType?,
    preferredFuel: FuelType?,
    cashAlertsEnabled: Boolean,
    onSetPreferredVehicle: (VehicleType) -> Unit,
    onSetPreferredFuel: (FuelType) -> Unit,
    onSetCashAlerts: (Boolean) -> Unit,
    onOpenGuides: () -> Unit,
    onOpenEmergency: () -> Unit,
    onDeleteAccount: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showLegal by rememberSaveable { mutableStateOf<String?>(null) }
    val haptics = rememberPanamaHaptics()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    bottom = Dimens.sectionGap,
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_vehicle_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_vehicle_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val options = VehicleType.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, vehicle ->
                    SegmentedButton(
                        selected = preferredVehicle == vehicle,
                        onClick = {
                            haptics.segment()
                            onSetPreferredVehicle(vehicle)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        label = { Text(vehicle.displayName()) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_fuel_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val fuels = FuelType.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                fuels.forEachIndexed { index, fuel ->
                    SegmentedButton(
                        selected = preferredFuel == fuel,
                        onClick = {
                            haptics.segment()
                            onSetPreferredFuel(fuel)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, fuels.size),
                        label = { Text(fuel.shortLabel()) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(Dimens.tightGap))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_cash_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_cash_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.itemGap))
                Switch(
                    checked = cashAlertsEnabled,
                    onCheckedChange = { enabled ->
                        haptics.toggle(enabled)
                        onSetCashAlerts(enabled)
                    },
                )
            }
            Text(
                text = stringResource(R.string.settings_services_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            // Directorio completo siempre disponible, aunque el destino
            // activo no tenga guías asociados.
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
            Text(
                text = stringResource(R.string.settings_privacy_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedButton(
                onClick = { showLegal = LEGAL_PRIVACY },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_privacy_policy))
            }
            OutlinedButton(
                onClick = { showLegal = LEGAL_TERMS },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_terms_of_use))
            }
            OutlinedButton(
                onClick = { showLegal = LEGAL_LICENSES },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_open_licenses))
            }
            Button(
                onClick = onDeleteAccount,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_delete_account))
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(Dimens.innerCorner),
            ) {
                Column(modifier = Modifier.padding(Dimens.itemGap)) {
                    Text(
                        text = stringResource(R.string.settings_offline_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_offline_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    when (showLegal) {
        LEGAL_PRIVACY -> LegalTextDialog(
            titleRes = R.string.legal_privacy_title,
            bodyRes = R.string.legal_privacy_body,
            onDismiss = { showLegal = null },
        )

        LEGAL_TERMS -> LegalTextDialog(
            titleRes = R.string.legal_terms_title,
            bodyRes = R.string.legal_terms_body,
            onDismiss = { showLegal = null },
        )

        LEGAL_LICENSES -> LegalTextDialog(
            titleRes = R.string.legal_licenses_title,
            bodyRes = R.string.legal_licenses_body,
            onDismiss = { showLegal = null },
        )
    }
}

/** Vista offline del texto legal: sin red, siempre disponible. */
@Composable
private fun LegalTextDialog(
    titleRes: Int,
    bodyRes: Int,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        title = { Text(stringResource(titleRes)) },
        text = {
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
    )
}

private const val LEGAL_PRIVACY = "privacy"
private const val LEGAL_TERMS = "terms"
private const val LEGAL_LICENSES = "licenses"
private const val CONFIRM_WORD = "ELIMINAR"
