package com.oblivion.nocturne.ui.screen.other

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.toBitmap
import com.kyant.backdrop.highlight.Highlight
import com.kmpalette.rememberPaletteState
import com.oblivion.nocturne.extension.barBlurStyle
import com.oblivion.nocturne.ui.component.DownloadingIndicator
import com.oblivion.nocturne.domain.data.entities.DownloadState
import com.oblivion.nocturne.domain.data.model.browse.album.Track
import com.oblivion.nocturne.domain.utils.toSongEntity
import com.oblivion.nocturne.logger.Logger
import com.oblivion.nocturne.ui.component.SearchBarExit
import com.oblivion.nocturne.ui.component.SearchBarEnter
import com.oblivion.nocturne.ui.component.rememberHolderPainter
import com.maxrave.simpmusic.expect.ui.layerBackdrop
import com.maxrave.simpmusic.expect.ui.rememberBackdrop
import com.maxrave.simpmusic.expect.ui.toImageBitmap
import com.oblivion.nocturne.extension.artworkScrimBrush
import com.oblivion.nocturne.extension.getColorFromPalette
import com.oblivion.nocturne.extension.getScreenSizeInfo
import com.oblivion.nocturne.extension.getStringBlocking
import com.oblivion.nocturne.extension.rememberPaletteColor
import com.oblivion.nocturne.ui.component.AddToPlaylistModalBottomSheet
import com.oblivion.nocturne.ui.component.CenterLoadingBox
import com.oblivion.nocturne.ui.component.DescriptionView
import com.oblivion.nocturne.ui.component.EndOfPage
import com.oblivion.nocturne.ui.component.HeartCheckBox
import com.oblivion.nocturne.ui.component.LiquidGlassIconButton
import com.oblivion.nocturne.ui.component.LoadingDialog
import com.oblivion.nocturne.ui.component.NowPlayingBottomSheet
import com.oblivion.nocturne.ui.component.PlaylistBottomSheet
import com.oblivion.nocturne.ui.component.RippleIconButton
import com.oblivion.nocturne.ui.component.SongFullWidthItems
import com.oblivion.nocturne.ui.component.liquidGlass
import com.oblivion.nocturne.ui.component.selection.SelectedSongsBottomSheet
import com.oblivion.nocturne.ui.component.selection.SongSelectionTopAppBar
import com.oblivion.nocturne.ui.component.selection.rememberSongSelectionState
import com.oblivion.nocturne.ui.icon.ArrowBackIosNew
import com.oblivion.nocturne.ui.icon.Close
import com.oblivion.nocturne.ui.icon.DownloadForOffline
import com.oblivion.nocturne.ui.icon.MoreVert
import com.oblivion.nocturne.ui.icon.Pause
import com.oblivion.nocturne.ui.icon.PlayArrow
import com.oblivion.nocturne.ui.icon.Search
import com.oblivion.nocturne.ui.icon.Shuffle
import com.oblivion.nocturne.ui.icon.SimpIcons
import com.oblivion.nocturne.ui.navigation.destination.list.ArtistDestination
import com.oblivion.nocturne.ui.theme.LocalIsDarkTheme
import com.oblivion.nocturne.ui.theme.seed
import com.oblivion.nocturne.ui.theme.typo
import com.oblivion.nocturne.viewModel.ListState
import com.oblivion.nocturne.viewModel.PlaylistUIEvent
import com.oblivion.nocturne.viewModel.PlaylistUIState
import com.oblivion.nocturne.viewModel.PlaylistViewModel
import com.oblivion.nocturne.viewModel.SharedViewModel
import com.oblivion.nocturne.viewModel.SongSelectionViewModel
import com.oblivion.nocturne.viewModel.UIEvent
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import oblivionnocturne.composeapp.generated.resources.Res
import oblivionnocturne.composeapp.generated.resources.album_length
import oblivionnocturne.composeapp.generated.resources.baseline_downloaded
import oblivionnocturne.composeapp.generated.resources.downloaded
import oblivionnocturne.composeapp.generated.resources.downloading
import oblivionnocturne.composeapp.generated.resources.error
import oblivionnocturne.composeapp.generated.resources.no_description
import oblivionnocturne.composeapp.generated.resources.playlist
import oblivionnocturne.composeapp.generated.resources.radio
import oblivionnocturne.composeapp.generated.resources.search
import oblivionnocturne.composeapp.generated.resources.unlimited

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    viewModel: PlaylistViewModel = koinViewModel(),
    sharedViewModel: SharedViewModel = koinInject(),
    playlistId: String,
    isYourYouTubePlaylist: Boolean,
    navController: NavController,
) {
    // Home shelves navigate with the browseEndpoint id, which is "VL" + the playlist id
    // (HomeParser reads title.runs[0].navigationEndpoint.browseEndpoint.browseId). Every radio
    // prefix check and the watch endpoint expect the bare id, so normalise once on the way in
    // rather than stripping "VL" again at each consumer.
    val id = playlistId.removePrefix("VL")
    val tag = "PlaylistScreen"

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val continuation by viewModel.continuation.collectAsStateWithLifecycle()
    val listColors by viewModel.listColors.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val liked by viewModel.liked.collectAsStateWithLifecycle()
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val tracksListState by viewModel.tracksListState.collectAsStateWithLifecycle()

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var searchBarHeightPx by remember { mutableStateOf(0) }

    val lazyState = rememberLazyListState()
    val context = LocalContext.current
    val firstItemVisible by remember {
        derivedStateOf {
            lazyState.firstVisibleItemIndex == 0
        }
    }
    var shouldHideTopBar by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val selectionState = rememberSongSelectionState()
    val selectionViewModel: SongSelectionViewModel = koinViewModel()
    var showSelectionSheet by rememberSaveable { mutableStateOf(false) }
    var showSelectionAddToPlaylist by rememberSaveable { mutableStateOf(false) }

    val filteredTrack by remember {
        derivedStateOf {
            if (query.isEmpty() || !showSearchBar) {
                tracks
            } else {
                tracks.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.artists?.joinToString(", ")?.contains(query, ignoreCase = true) == true
                }
            }
        }
    }

    LaunchedEffect(uiState) {
        Logger.d(tag, "uiState hash: ${uiState.hashCode()}")
        Logger.d(tag, "uiState data: ${uiState.data}")
    }

    LaunchedEffect(showSearchBar) {
        if (showSearchBar) {
            viewModel.getFullTracks {}
            lazyState.animateScrollToItem(0)
        }
    }

    val shouldStartPaginate =
        remember {
            derivedStateOf {
                tracksListState != ListState.PAGINATION_EXHAUST &&
                    (
                        lazyState.layoutInfo.visibleItemsInfo
                            .lastOrNull()
                            ?.index ?: -9
                    ) >= (lazyState.layoutInfo.totalItemsCount - 6)
            }
        }

    LaunchedEffect(key1 = shouldStartPaginate.value) {
        Logger.d(tag, "shouldStartPaginate: ${shouldStartPaginate.value}")
        Logger.d(tag, "tracksListState: $tracksListState")
        Logger.d(tag, "Continuation: $continuation")
        if (shouldStartPaginate.value && tracksListState == ListState.IDLE) {
            viewModel.getContinuationTrack(
                id,
                continuation,
            )
        }
    }

    val queueData by sharedViewModel.getQueueDataState().collectAsStateWithLifecycle()
    val playingPlaylistId by remember {
        derivedStateOf {
            queueData?.data?.playlistId
        }
    }

    val playingTrack by sharedViewModel.nowPlayingState
        .mapLatest {
            it?.songEntity
        }.collectAsState(initial = null)
    val isPlaying by sharedViewModel.controllerState.map { it.isPlaying }.collectAsState(initial = false)

    var currentItem by remember {
        mutableStateOf<Track?>(null)
    }

    var itemBottomSheetShow by remember {
        mutableStateOf(false)
    }
    var playlistBottomSheetShow by remember {
        mutableStateOf(false)
    }
    var isReorderMode by remember {
        mutableStateOf(false)
    }
    var isSyncingOrder by remember {
        mutableStateOf(false)
    }
    var reorderTracks by remember {
        mutableStateOf<List<Track>>(emptyList())
    }
    var initialReorderTracks by remember {
        mutableStateOf<List<Track>>(emptyList())
    }
    var draggedFromIndex by remember {
        mutableStateOf<Int?>(null)
    }
    var dragTargetIndex by remember {
        mutableStateOf<Int?>(null)
    }
    var dragOffsetY by remember {
        mutableStateOf(0f)
    }
    var dragStartAnchorY by remember {
        mutableStateOf<Float?>(null)
    }
    var dragStartScrollOffsetPx by remember {
        mutableStateOf(0f)
    }
    var dragCurrentScrollOffsetPx by remember {
        mutableStateOf(0f)
    }
    val rowHeightsPx = remember { mutableMapOf<Int, Float>() }
    LaunchedEffect(isReorderMode, tracks) {
        if (isReorderMode && tracks.isNotEmpty() && draggedFromIndex == null) {
            if (reorderTracks.isEmpty() || reorderTracks.map { it.videoId } != tracks.map { it.videoId }) {
                reorderTracks = tracks
                initialReorderTracks = tracks
            }
        }
    }
    LaunchedEffect(isReorderMode, draggedFromIndex) {
        if (!isReorderMode || draggedFromIndex == null) return@LaunchedEffect
        while (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == true) {
            val viewportHeight = lazyState.layoutInfo.viewportSize.height.toFloat()
            if (viewportHeight > 0f) {
                val edgeZone = (viewportHeight * 0.20f).coerceAtLeast(96f)
                val anchor = dragStartAnchorY ?: (viewportHeight * 0.5f)
                val currentFingerY = (anchor + dragOffsetY).coerceIn(0f, viewportHeight)
                val scrollSpeedPx =
                    when {
                        currentFingerY < edgeZone -> {
                            val intensity = ((edgeZone - currentFingerY) / edgeZone).coerceIn(0f, 1f)
                            -((intensity * intensity) * 44f + 8f)
                        }
                        currentFingerY > (viewportHeight - edgeZone) -> {
                            val intensity = ((currentFingerY - (viewportHeight - edgeZone)) / edgeZone).coerceIn(0f, 1f)
                            ((intensity * intensity) * 44f + 8f)
                        }
                        else -> 0f
                    }
                if (kotlin.math.abs(scrollSpeedPx) > 0.5f) {
                    val consumed = lazyState.scrollBy(scrollSpeedPx)
                    dragCurrentScrollOffsetPx += consumed
                    val avgRowHeight =
                        if (rowHeightsPx.isNotEmpty()) rowHeightsPx.values.average().toFloat()
                        else 180f
                    val startIdx = draggedFromIndex ?: break
                    val totalVisualDeltaY = dragOffsetY + (dragCurrentScrollOffsetPx - dragStartScrollOffsetPx)
                    val rowDelta = kotlin.math.round(totalVisualDeltaY / avgRowHeight).toInt()
                    dragTargetIndex =
                        (startIdx + rowDelta).coerceIn(
                            0,
                            (reorderTracks.size - 1).coerceAtLeast(0),
                        )
                }
            }
            kotlinx.coroutines.delay(16L)
        }
    }


    val onPlaylistItemClick: (videoId: String) -> Unit = { videoId ->
        viewModel.onUIEvent(
            PlaylistUIEvent.ItemClick(
                videoId = videoId,
            ),
        )
    }
    val onItemMoreClick: (videoId: String) -> Unit = { videoId ->
        currentItem = tracks.firstOrNull { it.videoId == videoId }
        if (currentItem != null) {
            itemBottomSheetShow = true
        }
    }
    val onPlaylistMoreClick: () -> Unit = {
        playlistBottomSheetShow = true
    }

    LaunchedEffect(key1 = id) {
        if (id != uiState.data?.id) {
            Logger.w(tag, "new id: $id")
            viewModel.getData(id)
        }
    }
    LaunchedEffect(key1 = firstItemVisible) {
        shouldHideTopBar = !firstItemVisible
    }
    val paletteState = rememberPaletteState()
    val hazeState =
        rememberHazeState()
    var bitmap by remember {
        mutableStateOf<ImageBitmap?>(null)
    }
    // Track which thumbnail URL we've already extracted a palette from.
    // Prevents palette flash when LazyColumn recycles the header item on scroll —
    // AsyncImage re-mount fires onSuccess again, but we skip the regenerate.
    var paletteGeneratedFor by remember {
        mutableStateOf<String?>(null)
    }
    val currentThumbnail = (uiState as? PlaylistUIState.Success)?.data?.thumbnail

    LaunchedEffect(bitmap) {
        val bm = bitmap
        if (bm != null && currentThumbnail != null && paletteGeneratedFor != currentThumbnail) {
            paletteState.generate(bm)
            paletteGeneratedFor = currentThumbnail
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { paletteState.palette }
            .distinctUntilChanged()
            .collectLatest {
                viewModel.setBrush(listOf(it.getColorFromPalette(), Color.Black))
            }
    }

    // Apple Music-inspired immersive treatment. Which header is used depends on the window's
    // aspect ratio alone, not on the platform: a portrait window (a phone held upright, or a
    // narrow desktop window) gets the edge-to-edge artwork header, a landscape one gets the
    // side-by-side header. Everything else on the page — the palette background, the row
    // dividers, the blurred top bar — is shared by both.
    val screenInfo = getScreenSizeInfo()
    val isPortrait = screenInfo.wDP < screenInfo.hDP
    val dominantColor = listColors.firstOrNull() ?: Color.Black
    // Apple Music-style page background from the artwork's dominant tone, held and faded (see UIExt.rememberPaletteColor).
    val mutedPaletteBg = rememberPaletteColor(paletteState.palette)

    // Loading dialog
    val showLoadingDialog by viewModel.showLoadingDialog.collectAsStateWithLifecycle()
    if (showLoadingDialog.first) {
        LoadingDialog(
            true,
            showLoadingDialog.second,
        )
    }
//    Box {
    Crossfade(
        targetState = uiState,
    ) { state ->
        Logger.w(tag, "State hash: ${state.hashCode()}")
        when (state) {
            is PlaylistUIState.Success -> {
                val data = state.data
                Logger.d(tag, "data: $data")
                if (data == null) return@Crossfade
                val hazeState =
                    rememberHazeState()
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(mutedPaletteBg)
                            .hazeSource(hazeState),
                    state = lazyState,
                ) {
                    if (!showSearchBar) {
                        item(contentType = "header") {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight()
                                        .background(Color.Transparent)
                                        .animateItem(),
                            ) {
                                Column(
                                    Modifier
                                        .background(Color.Transparent),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.Start,
                                    ) {
                                        if (isPortrait) {
                                            // Apple Music-style: edge-to-edge artwork + liquid glass buttons.
                                            // Glass buttons MUST be siblings of the backdrop source (not children)
                                            // to avoid render feedback loop / RuntimeShader crash.
                                            val artworkBackdrop = rememberBackdrop(Color.Black)
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .height((screenInfo.hDP / 2).dp),
                                            ) {
                                                // Inner Box — backdrop SOURCE (artwork + overlays only, NO glass)
                                                Box(modifier = Modifier.fillMaxSize().layerBackdrop(artworkBackdrop)) {
                                                    AsyncImage(
                                                        model =
                                                            ImageRequest
                                                                .Builder(LocalPlatformContext.current)
                                                                .data(data.thumbnail)
                                                                .diskCachePolicy(CachePolicy.ENABLED)
                                                                .memoryCachePolicy(CachePolicy.ENABLED)
                                                                .diskCacheKey(data.thumbnail)
                                                                .memoryCacheKey(data.thumbnail)
                                                                .crossfade(550)
                                                                .build(),
                                                        placeholder = rememberHolderPainter(),
                                                        error = rememberHolderPainter(),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        onSuccess = {
                                                            bitmap = it.result.image.toImageBitmap()
                                                        },
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                    // Scrim spans 70% of the artwork (not a fixed 200dp): the
                                                    // shorter the ramp, the steeper the alpha, and a steep ramp
                                                    // is what makes the fade read as an edge. See
                                                    // artworkScrimBrush for the curve itself.
                                                    Box(
                                                        modifier =
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .height((screenInfo.hDP * 0.35f).dp)
                                                                .align(Alignment.BottomCenter)
                                                                .background(artworkScrimBrush(mutedPaletteBg)),
                                                    )
                                                    Column(
                                                        modifier =
                                                            Modifier
                                                                .align(Alignment.BottomCenter)
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 20.dp)
                                                                .padding(bottom = 16.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                    ) {
                                                        Text(
                                                            text = data.title,
                                                            style = typo().titleLarge,
                                                            color = Color.White,
                                                            maxLines = 2,
                                                            textAlign = TextAlign.Center,
                                                        )
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        CompositionLocalProvider(
                                                            LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
                                                        ) {
                                                            TextButton(
                                                                modifier =
                                                                    Modifier
                                                                        .wrapContentHeight()
                                                                        .defaultMinSize(minHeight = 1.dp, minWidth = 1.dp),
                                                                contentPadding = PaddingValues(vertical = 1.dp),
                                                                onClick = {
                                                                    if (data.author.id.isNotEmpty()) {
                                                                        navController.navigate(
                                                                            ArtistDestination(
                                                                                data.author.id,
                                                                            ),
                                                                        )
                                                                    }
                                                                },
                                                            ) {
                                                                Text(
                                                                    text = data.author.name,
                                                                    style = typo().titleSmall,
                                                                    color = Color.White,
                                                                    textAlign = TextAlign.Center,
                                                                )
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Text(
                                                            text = buildString {
                                                                append(
                                                                    if (data.isRadio) {
                                                                        stringResource(Res.string.radio)
                                                                    } else {
                                                                        stringResource(Res.string.playlist)
                                                                    },
                                                                )
                                                                val visibilityLabel = com.oblivion.nocturne.data.parser.normalizePlaylistVisibility(data.privacy, default = "PUBLIC")
                                                                    .lowercase()
                                                                    .replaceFirstChar { it.uppercase() }
                                                                append(" • ")
                                                                append(visibilityLabel)
                                                            },
                                                            style = typo().bodyMedium,
                                                            color = Color(0xC4FFFFFF),
                                                            textAlign = TextAlign.Center,
                                                        )
                                                    }
                                                }
                                                // Back + Heart + Search button overlays on artwork top — liquid glass
                                                Row(
                                                    modifier =
                                                        Modifier
                                                            .align(Alignment.TopCenter)
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                                            .windowInsetsPadding(WindowInsets.statusBars),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    LiquidGlassIconButton(
                                                        backdrop = artworkBackdrop,
                                                        imageVector = SimpIcons.ArrowBackIosNew,
                                                        modifier =
                                                            Modifier
                                                                .size(48.dp),
                                                    ) {
                                                        navController.navigateUp()
                                                    }
                                                    Spacer(Modifier.weight(1f))
                                                    Row(
                                                        modifier =
                                                            Modifier
                                                                .height(48.dp)
                                                                .liquidGlass(artworkBackdrop, RoundedCornerShape(24.dp)),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        if (!data.isRadio) {
                                                            Box(
                                                                modifier = Modifier.size(48.dp),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                HeartCheckBox(
                                                                    size = 28,
                                                                    checked = liked,
                                                                    onStateChange = {
                                                                        viewModel.onUIEvent(PlaylistUIEvent.Favorite)
                                                                    },
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                showSearchBar = !showSearchBar
                                                            },
                                                        ) {
                                                            Icon(SimpIcons.Search, null, tint = Color.White)
                                                        }
                                                        IconButton(
                                                            onClick = onPlaylistMoreClick,
                                                        ) {
                                                            Icon(
                                                                imageVector = SimpIcons.MoreVert,
                                                                contentDescription = "More",
                                                                tint = Color.White,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            // Apple Music desktop header: back and the overlay actions on
                                            // their own top row, then a square artwork with the text column
                                            // and the action cluster laid out beside it rather than under it.
                                            // Built exactly like the portrait branch, which renders correctly on both
                                            // platforms: the backdrop SOURCE is the content column — artwork included,
                                            // so the recorded layer holds something to refract — and the glass buttons
                                            // are SIBLINGS placed with align(), never children of the source (that
                                            // nesting is the render-feedback loop that kills the RuntimeShader).
                                            val headerBackdrop = rememberBackdrop(mutedPaletteBg)
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                Column(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .layerBackdrop(headerBackdrop)
                                                            .windowInsetsPadding(WindowInsets.statusBars)
                                                            .padding(horizontal = 32.dp, vertical = 16.dp),
                                                ) {
                                                    // Reserves the strip the sibling glass buttons are drawn over.
                                                    Spacer(modifier = Modifier.height(48.dp))
                                                    Spacer(modifier = Modifier.height(16.dp))
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                                                        verticalAlignment = Alignment.Top,
                                                    ) {
                                                        AsyncImage(
                                                            model =
                                                                ImageRequest
                                                                    .Builder(LocalPlatformContext.current)
                                                                    .data(data.thumbnail)
                                                                    .diskCachePolicy(CachePolicy.ENABLED)
                                                                    .memoryCachePolicy(CachePolicy.ENABLED)
                                                                    .diskCacheKey(data.thumbnail)
                                                                    .memoryCacheKey(data.thumbnail)
                                                                    .crossfade(550)
                                                                    .build(),
                                                            placeholder = rememberHolderPainter(),
                                                            error = rememberHolderPainter(),
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            onSuccess = {
                                                                bitmap = it.result.image.toImageBitmap()
                                                            },
                                                            modifier =
                                                                Modifier
                                                                    .size(280.dp)
                                                                    .clip(RoundedCornerShape(8.dp)),
                                                        )
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                        ) {
                                                            Text(
                                                                text = data.title,
                                                                style = typo().headlineSmall,
                                                                color = Color.White,
                                                                maxLines = 2,
                                                            )
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            Text(
                                                                text = data.author.name,
                                                                style = typo().titleMedium,
                                                                // The app accent, standing in for the brand red
                                                                // Apple uses on this line.
                                                                color = seed,
                                                                modifier =
                                                                    Modifier.clickable {
                                                                        if (data.author.id.isNotEmpty()) {
                                                                            navController.navigate(
                                                                                ArtistDestination(
                                                                                    data.author.id,
                                                                                ),
                                                                            )
                                                                        }
                                                                    },
                                                            )
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                            Text(
                                                                text = buildString {
                                                                append(
                                                                    if (data.isRadio) {
                                                                        stringResource(Res.string.radio)
                                                                    } else {
                                                                        stringResource(Res.string.playlist)
                                                                    },
                                                                )
                                                                val visibilityLabel = com.oblivion.nocturne.data.parser.normalizePlaylistVisibility(data.privacy, default = "PUBLIC")
                                                                    .lowercase()
                                                                    .replaceFirstChar { it.uppercase() }
                                                                append(" • ")
                                                                append(visibilityLabel)
                                                            },
                                                                style = typo().labelMedium,
                                                                color = Color(0xC4FFFFFF),
                                                            )
                                                            Spacer(modifier = Modifier.height(20.dp))
                                                            // Apple Music-style action row:
                                                            // [Shuffle][Play pill][Download/More] (cluster centered, all 48dp matching size)
                                                            val isThisPlaying = isPlaying && playingPlaylistId == data.id
                                                            Row(
                                                                modifier =
                                                                    Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(vertical = 8.dp),
                                                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                if (!data.isRadio) {
                                                                    Box(
                                                                        modifier =
                                                                            Modifier
                                                                                .size(48.dp)
                                                                                .clip(CircleShape)
                                                                                .background(Color.White.copy(alpha = 0.12f))
                                                                                .clickable {
                                                                                    viewModel.onUIEvent(PlaylistUIEvent.Shuffle)
                                                                                },
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = SimpIcons.Shuffle,
                                                                            contentDescription = "Shuffle",
                                                                            tint = Color.White,
                                                                            modifier = Modifier.size(22.dp),
                                                                        )
                                                                    }
                                                                }
                                                                Box(
                                                                    modifier =
                                                                        Modifier
                                                                            .height(48.dp)
                                                                            .widthIn(min = 110.dp)
                                                                            .clip(CircleShape)
                                                                            .background(Color.White)
                                                                            .clickable {
                                                                                if (isThisPlaying) {
                                                                                    sharedViewModel.onUIEvent(UIEvent.PlayPause)
                                                                                } else {
                                                                                    viewModel.onUIEvent(PlaylistUIEvent.PlayAll)
                                                                                }
                                                                            }.padding(horizontal = 20.dp),
                                                                    contentAlignment = Alignment.Center,
                                                                ) {
                                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                                        Icon(
                                                                            imageVector =
                                                                                if (isThisPlaying) SimpIcons.Pause else SimpIcons.PlayArrow,
                                                                            contentDescription = null,
                                                                            tint = Color.Black,
                                                                            modifier = Modifier.size(22.dp),
                                                                        )
                                                                        Spacer(modifier = Modifier.width(4.dp))
                                                                        Text(
                                                                            text = if (isThisPlaying) "Pause" else "Play",
                                                                            color = Color.Black,
                                                                            style = typo().labelLarge,
                                                                        )
                                                                    }
                                                                }
                                                                if (!data.isRadio) {
                                                                    Box(
                                                                        modifier =
                                                                            Modifier
                                                                                .size(48.dp)
                                                                                .clip(CircleShape)
                                                                                .background(Color.White.copy(alpha = 0.12f)),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        Crossfade(targetState = downloadState) { state ->
                                                                            when (state) {
                                                                                DownloadState.STATE_DOWNLOADED -> {
                                                                                    Box(
                                                                                        modifier =
                                                                                            Modifier
                                                                                                .fillMaxSize()
                                                                                                .clickable {
                                                                                                    viewModel.makeToast(
                                                                                                        getStringBlocking(Res.string.downloaded),
                                                                                                    )
                                                                                                },
                                                                                        contentAlignment = Alignment.Center,
                                                                                    ) {
                                                                                        Icon(
                                                                                            painter = painterResource(Res.drawable.baseline_downloaded),
                                                                                            tint = Color(0xFF00A0CB),
                                                                                            contentDescription = "",
                                                                                            modifier = Modifier.size(22.dp),
                                                                                        )
                                                                                    }
                                                                                }

                                                                                DownloadState.STATE_DOWNLOADING -> {
                                                                                    Box(
                                                                                        modifier =
                                                                                            Modifier
                                                                                                .fillMaxSize()
                                                                                                .clickable {
                                                                                                    viewModel.makeToast(
                                                                                                        getStringBlocking(Res.string.downloading),
                                                                                                    )
                                                                                                },
                                                                                        contentAlignment = Alignment.Center,
                                                                                    ) {
                                                                                        DownloadingIndicator(
                                                                                            modifier = Modifier.size(28.dp),
                                                                                        )
                                                                                    }
                                                                                }

                                                                                else -> {
                                                                                    Box(
                                                                                        modifier =
                                                                                            Modifier
                                                                                                .fillMaxSize()
                                                                                                .clickable {
                                                                                                    Logger.w(
                                                                                                        "PlaylistScreen",
                                                                                                        "downloadState: $downloadState",
                                                                                                    )
                                                                                                    viewModel.onUIEvent(PlaylistUIEvent.Download)
                                                                                                },
                                                                                        contentAlignment = Alignment.Center,
                                                                                    ) {
                                                                                        Icon(
                                                                                            imageVector = SimpIcons.DownloadForOffline,
                                                                                            tint = Color.White,
                                                                                            contentDescription = "Download",
                                                                                            modifier = Modifier.size(22.dp),
                                                                                        )
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                // Glass overlays — siblings of the source, over the strip the column reserved.
                                                Box(Modifier.padding(start = 12.dp)) {
                                                    LiquidGlassIconButton(
                                                        backdrop = headerBackdrop,
                                                        imageVector = SimpIcons.ArrowBackIosNew,
                                                        shape = RoundedCornerShape(24.dp),
                                                        // Same directional style as the like/⋯ pill, a touch thicker. The default
                                                        // width of 0.5.dp becomes a ~2px stroke (HighlightModifier: ceil(width.toPx()) * 2),
                                                        // which reads along the pill's long edge but vanishes around a 48dp circle. 1.dp
                                                        // is the smallest step up that stays visible without looking like a border.
                                                        highlight = Highlight(width = 1.dp),
                                                        modifier =
                                                            Modifier
                                                                .align(Alignment.TopStart)
                                                                .padding(12.dp)
                                                                .windowInsetsPadding(WindowInsets.statusBars)
                                                                .size(48.dp),
                                                    ) {
                                                        navController.navigateUp()
                                                    }
                                                }
                                                Row(
                                                    modifier =
                                                        Modifier
                                                            .align(Alignment.TopEnd)
                                                            .windowInsetsPadding(WindowInsets.statusBars)
                                                            .padding(end = 32.dp, top = 16.dp)
                                                            .height(48.dp)
                                                            .liquidGlass(headerBackdrop, RoundedCornerShape(24.dp)),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    if (!data.isRadio) {
                                                        Box(
                                                            modifier = Modifier.size(48.dp),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            HeartCheckBox(
                                                                size = 28,
                                                                checked = liked,
                                                                onStateChange = {
                                                                    viewModel.onUIEvent(PlaylistUIEvent.Favorite)
                                                                },
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            showSearchBar = !showSearchBar
                                                        },
                                                    ) {
                                                        Icon(SimpIcons.Search, null, tint = Color.White)
                                                    }
                                                    IconButton(
                                                        onClick = onPlaylistMoreClick,
                                                    ) {
                                                        Icon(
                                                            imageVector = SimpIcons.MoreVert,
                                                            contentDescription = "More",
                                                            tint = Color.White,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .wrapContentHeight(),
                                        ) {
                                            Column(Modifier.padding(horizontal = 32.dp)) {
                                                if (isPortrait) {
                                                    // Apple Music-style action row:
                                                    // [Shuffle][Play pill][Download/More] (cluster centered, all 48dp matching size)
                                                    val isThisPlaying = isPlaying && playingPlaylistId == data.id
                                                    Row(
                                                        modifier =
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        if (!data.isRadio) {
                                                            Box(
                                                                modifier =
                                                                    Modifier
                                                                        .size(48.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White.copy(alpha = 0.12f))
                                                                        .clickable {
                                                                            viewModel.onUIEvent(PlaylistUIEvent.Shuffle)
                                                                        },
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                Icon(
                                                                    imageVector = SimpIcons.Shuffle,
                                                                    contentDescription = "Shuffle",
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(22.dp),
                                                                )
                                                            }
                                                        }
                                                        Box(
                                                            modifier =
                                                                Modifier
                                                                    .height(48.dp)
                                                                    .widthIn(min = 110.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color.White)
                                                                    .clickable {
                                                                        if (isThisPlaying) {
                                                                            sharedViewModel.onUIEvent(UIEvent.PlayPause)
                                                                        } else {
                                                                            viewModel.onUIEvent(PlaylistUIEvent.PlayAll)
                                                                        }
                                                                    }.padding(horizontal = 20.dp),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Icon(
                                                                    imageVector =
                                                                        if (isThisPlaying) SimpIcons.Pause else SimpIcons.PlayArrow,
                                                                    contentDescription = null,
                                                                    tint = Color.Black,
                                                                    modifier = Modifier.size(22.dp),
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(
                                                                    text = if (isThisPlaying) "Pause" else "Play",
                                                                    color = Color.Black,
                                                                    style = typo().labelLarge,
                                                                )
                                                            }
                                                        }
                                                        if (!data.isRadio) {
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Box(
                                                                modifier =
                                                                    Modifier
                                                                        .size(48.dp)
                                                                        .clip(CircleShape)
                                                                        .background(
                                                                            if (isReorderMode) Color(0xFFF3C669)
                                                                            else Color.White.copy(alpha = 0.12f),
                                                                        )
                                                                        .clickable {
                                                                            if (isReorderMode) {
                                                                                reorderTracks = initialReorderTracks
                                                                                isReorderMode = false
                                                                                isSyncingOrder = false
                                                                                draggedFromIndex = null
                                                                                dragTargetIndex = null
                                                                                dragOffsetY = 0f
                                                                            } else {
                                                                                val snapshot = tracks.toList()
                                                                                initialReorderTracks = snapshot
                                                                                reorderTracks = snapshot
                                                                                isReorderMode = true
                                                                            }
                                                                        },
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                val handleColor = if (isReorderMode) Color.Black else Color.White
                                                                androidx.compose.foundation.Canvas(
                                                                    modifier = Modifier.size(20.dp),
                                                                ) {
                                                                    val stroke = 2.4.dp.toPx()
                                                                    val h = size.height
                                                                    val w = size.width
                                                                    listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                                                                        val y = h * frac
                                                                        drawLine(
                                                                            color = handleColor,
                                                                            start = androidx.compose.ui.geometry.Offset(w * 0.15f, y),
                                                                            end = androidx.compose.ui.geometry.Offset(w * 0.85f, y),
                                                                            strokeWidth = stroke,
                                                                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                        }
                                                        if (!data.isRadio) {
                                                            Box(
                                                                modifier =
                                                                    Modifier
                                                                        .size(48.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White.copy(alpha = 0.12f)),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                Crossfade(targetState = downloadState) { state ->
                                                                    when (state) {
                                                                        DownloadState.STATE_DOWNLOADED -> {
                                                                            Box(
                                                                                modifier =
                                                                                    Modifier
                                                                                        .fillMaxSize()
                                                                                        .clickable {
                                                                                            viewModel.makeToast(
                                                                                                getStringBlocking(Res.string.downloaded),
                                                                                            )
                                                                                        },
                                                                                contentAlignment = Alignment.Center,
                                                                            ) {
                                                                                Icon(
                                                                                    painter = painterResource(Res.drawable.baseline_downloaded),
                                                                                    tint = Color(0xFF00A0CB),
                                                                                    contentDescription = "",
                                                                                    modifier = Modifier.size(22.dp),
                                                                                )
                                                                            }
                                                                        }

                                                                        DownloadState.STATE_DOWNLOADING -> {
                                                                            Box(
                                                                                modifier =
                                                                                    Modifier
                                                                                        .fillMaxSize()
                                                                                        .clickable {
                                                                                            viewModel.makeToast(
                                                                                                getStringBlocking(Res.string.downloading),
                                                                                            )
                                                                                        },
                                                                                contentAlignment = Alignment.Center,
                                                                            ) {
                                                                                DownloadingIndicator(
                                                                                    modifier = Modifier.size(28.dp),
                                                                                )
                                                                            }
                                                                        }

                                                                        else -> {
                                                                            Box(
                                                                                modifier =
                                                                                    Modifier
                                                                                        .fillMaxSize()
                                                                                        .clickable {
                                                                                            Logger.w(
                                                                                                "PlaylistScreen",
                                                                                                "downloadState: $downloadState",
                                                                                            )
                                                                                            viewModel.onUIEvent(PlaylistUIEvent.Download)
                                                                                        },
                                                                                contentAlignment = Alignment.Center,
                                                                            ) {
                                                                                Icon(
                                                                                    imageVector = SimpIcons.DownloadForOffline,
                                                                                    tint = Color.White,
                                                                                    contentDescription = "Download",
                                                                                    modifier = Modifier.size(22.dp),
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                val uriHandler = LocalUriHandler.current
                                                DescriptionView(
                                                    modifier =
                                                        Modifier
                                                            .padding(
                                                                top = 8.dp,
                                                            ),
                                                    text =
                                                        state.data.description.let {
                                                            if (!it.isNullOrEmpty()) {
                                                                it
                                                            } else {
                                                                stringResource(Res.string.no_description)
                                                            }
                                                        },
                                                    limitLine = 3,
                                                    onTimeClicked = {},
                                                    onURLClicked = { url ->
                                                        uriHandler.openUri(url)
                                                    },
                                                )
                                                Text(
                                                    text =
                                                        if (data.isRadio) {
                                                            stringResource(Res.string.unlimited)
                                                        } else {
                                                            stringResource(
                                                                Res.string.album_length,
                                                                (data.trackCount).toString(),
                                                                "",
                                                            )
                                                        },
                                                    color = Color.White,
                                                    style = typo().bodyMedium,
                                                    modifier = Modifier.padding(vertical = 8.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            val density = LocalDensity.current
                            Spacer(
                                Modifier.height(
                                    with(density) { searchBarHeightPx.toDp() },
                                ),
                            )
                        }
                    }
                    if (isReorderMode) {
                        item(key = "reorder_mode_banner") {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF1F1A12))
                                        .border(1.dp, Color(0xFFF3C669).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TextButton(
                                    onClick = {
                                        if (!isSyncingOrder) {
                                            reorderTracks = initialReorderTracks
                                            isReorderMode = false
                                            draggedFromIndex = null
                                            dragTargetIndex = null
                                            dragOffsetY = 0f
                                        }
                                    },
                                ) {
                                    Text("Cancel", color = Color.White.copy(alpha = 0.8f), style = typo().labelLarge)
                                }
                                Text(
                                    text = if (isSyncingOrder) "Saving..." else "Hold & Drag Handle",
                                    color = Color(0xFFF3C669),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                Button(
                                    onClick = {
                                        if (!isSyncingOrder) {
                                            isSyncingOrder = true
                                            viewModel.reorderPlaylistTracks(
                                                playlistId = id,
                                                reorderedTracks = reorderTracks,
                                                onComplete = { success ->
                                                    isSyncingOrder = false
                                                    isReorderMode = false
                                                    draggedFromIndex = null
                                                    dragTargetIndex = null
                                                    dragOffsetY = 0f
                                                    Toast.makeText(
                                                        context,
                                                        if (success) "Save complete" else "Save failed",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF3C669)),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "Save",
                                        color = Color.Black,
                                        style = typo().labelMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                    val activeList = if (isReorderMode) reorderTracks else filteredTrack
                    items(count = activeList.size, key = { index ->
                        val item = activeList.getOrNull(index)
                        if (isReorderMode) {
                            (item?.videoId ?: "") + "_reorder_${item.hashCode()}"
                        } else {
                            (item?.videoId ?: "") + "item_$index"
                        }
                    }) { index ->
                        val item = activeList.getOrNull(index)
                        if (item != null) {
                            val isBeingDragged = isReorderMode && draggedFromIndex == index
                            val isDropTargetOutline =
                                isReorderMode &&
                                    dragTargetIndex == index &&
                                    draggedFromIndex != null &&
                                    draggedFromIndex != index
                            val itemModifier =
                                Modifier
                                    .then(if (!isReorderMode) Modifier.animateItem() else Modifier)
                                    .onGloballyPositioned { coords ->
                                        rowHeightsPx[index] = coords.size.height.toFloat().coerceAtLeast(1f)
                                    }
                                    .zIndex(if (isBeingDragged) 20f else 0f)
                                    .graphicsLayer {
                                        if (isBeingDragged) {
                                            val scrollCompensation = dragCurrentScrollOffsetPx - dragStartScrollOffsetPx
                                            translationY = dragOffsetY + scrollCompensation
                                            scaleX = 1.03f
                                            scaleY = 1.03f
                                            shadowElevation = 24f
                                        } else {
                                            translationY = 0f
                                            scaleX = 1f
                                            scaleY = 1f
                                            shadowElevation = 0f
                                        }
                                    }
                                    .then(
                                        if (isDropTargetOutline) {
                                            Modifier.border(
                                                width = 2.dp,
                                                color = Color(0xFFF3C669),
                                                shape = RoundedCornerShape(14.dp),
                                            )
                                        } else if (isBeingDragged) {
                                            Modifier
                                                .background(
                                                    color = Color(0xFF2B2216).copy(alpha = 0.96f),
                                                    shape = RoundedCornerShape(14.dp),
                                                )
                                                .border(
                                                    width = 1.5.dp,
                                                    color = Color(0xFFF3C669),
                                                    shape = RoundedCornerShape(14.dp),
                                                )
                                        } else {
                                            Modifier
                                        },
                                    )
                            Column(modifier = itemModifier) {
                                if (isReorderMode) {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            color = if (isDropTargetOutline || isBeingDragged) Color(0xFFF3C669) else Color.White.copy(alpha = 0.65f),
                                            style = typo().labelMedium,
                                            modifier = Modifier.width(28.dp),
                                        )
                                        AsyncImage(
                                            model =
                                                ImageRequest
                                                    .Builder(LocalPlatformContext.current)
                                                    .data(item.thumbnails?.lastOrNull()?.url)
                                                    .crossfade(true)
                                                    .build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier =
                                                Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(8.dp)),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                color = Color.White,
                                                style = typo().bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = item.artists?.joinToString { it.name }.orEmpty(),
                                                color = Color.White.copy(alpha = 0.7f),
                                                style = typo().bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isBeingDragged) Color(0xFFF3C669).copy(alpha = 0.25f)
                                                        else Color.White.copy(alpha = 0.08f),
                                                    )
                                                    .pointerInput(index, reorderTracks.size) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = {
                                                                val visibleInfo = lazyState.layoutInfo.visibleItemsInfo.find { it.index == index }
                                                                val approxScrollPx =
                                                                    lazyState.firstVisibleItemIndex * (rowHeightsPx[index] ?: 180f) +
                                                                        lazyState.firstVisibleItemScrollOffset.toFloat()
                                                                draggedFromIndex = index
                                                                dragTargetIndex = index
                                                                dragOffsetY = 0f
                                                                dragStartAnchorY = visibleInfo?.offset?.toFloat()
                                                                dragStartScrollOffsetPx = approxScrollPx
                                                                dragCurrentScrollOffsetPx = approxScrollPx
                                                            },
                                                            onDragEnd = {
                                                                val from = draggedFromIndex
                                                                val to = dragTargetIndex
                                                                if (from != null && to != null && from != to && from in reorderTracks.indices && to in reorderTracks.indices) {
                                                                    val mutable = reorderTracks.toMutableList()
                                                                    val moved = mutable.removeAt(from)
                                                                    mutable.add(to.coerceIn(0, mutable.size), moved)
                                                                    reorderTracks = mutable
                                                                }
                                                                draggedFromIndex = null
                                                                dragTargetIndex = null
                                                                dragOffsetY = 0f
                                                                dragStartAnchorY = null
                                                            },
                                                            onDragCancel = {
                                                                val from = draggedFromIndex
                                                                val to = dragTargetIndex
                                                                if (from != null && to != null && from != to && from in reorderTracks.indices && to in reorderTracks.indices) {
                                                                    val mutable = reorderTracks.toMutableList()
                                                                    val moved = mutable.removeAt(from)
                                                                    mutable.add(to.coerceIn(0, mutable.size), moved)
                                                                    reorderTracks = mutable
                                                                }
                                                                draggedFromIndex = null
                                                                dragTargetIndex = null
                                                                dragOffsetY = 0f
                                                                dragStartAnchorY = null
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                dragOffsetY += dragAmount.y
                                                                val startIdx = draggedFromIndex ?: return@detectDragGesturesAfterLongPress
                                                                val avgRowHeight =
                                                                    if (rowHeightsPx.isNotEmpty()) rowHeightsPx.values.average().toFloat()
                                                                    else 180f
                                                                val totalVisualDeltaY = dragOffsetY + (dragCurrentScrollOffsetPx - dragStartScrollOffsetPx)
                                                                val deltaSlots = kotlin.math.round(totalVisualDeltaY / avgRowHeight).toInt()
                                                                dragTargetIndex = (startIdx + deltaSlots).coerceIn(0, (reorderTracks.size - 1).coerceAtLeast(0))
                                                            },
                                                        )
                                                    },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            androidx.compose.foundation.Canvas(
                                                modifier = Modifier.size(18.dp),
                                            ) {
                                                val stroke = 2.2.dp.toPx()
                                                val h = size.height
                                                val w = size.width
                                                listOf(0.28f, 0.5f, 0.72f).forEach { frac ->
                                                    val y = h * frac
                                                    drawLine(
                                                        color = Color(0xFFF3C669),
                                                        start = androidx.compose.ui.geometry.Offset(w * 0.15f, y),
                                                        end = androidx.compose.ui.geometry.Offset(w * 0.85f, y),
                                                        strokeWidth = stroke,
                                                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (playingTrack?.videoId == item.videoId && isPlaying) {
                                        SongFullWidthItems(
                                            forceDark = true,
                                            isPlaying = true,
                                            track = item,
                                            onMoreClickListener = { onItemMoreClick(it) },
                                            onClickListener = {
                                                Logger.w("PlaylistScreen", "index: $index")
                                                onPlaylistItemClick(it)
                                            },
                                            onAddToQueue = {
                                                sharedViewModel.addListToQueue(
                                                    arrayListOf(item),
                                                )
                                            },
                                            selectionMode = selectionState.isActive,
                                            isSelected = selectionState.isSelected(item.videoId),
                                            onLongClick = { selectionState.start(it) },
                                            onSelectToggle = { selectionState.toggle(it) },
                                            modifier = Modifier,
                                        )
                                    } else {
                                        SongFullWidthItems(
                                            forceDark = true,
                                            isPlaying = false,
                                            track = item,
                                            onMoreClickListener = { onItemMoreClick(it) },
                                            onClickListener = {
                                                Logger.w("PlaylistScreen", "index: $index")
                                                onPlaylistItemClick(it)
                                            },
                                            onAddToQueue = {
                                                sharedViewModel.addListToQueue(
                                                    arrayListOf(item),
                                                )
                                            },
                                            selectionMode = selectionState.isActive,
                                            isSelected = selectionState.isSelected(item.videoId),
                                            onLongClick = { selectionState.start(it) },
                                            onSelectToggle = { selectionState.toggle(it) },
                                            modifier = Modifier,
                                        )
                                    }
                                }
                                if (index < filteredTrack.size - 1) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = Color.White.copy(alpha = 0.12f),
                                    )
                                }
                            }
                        }
                    }
                    when (tracksListState) {
                        ListState.IDLE -> {
                            // DO NOTHING
                            item {
                                EndOfPage()
                            }
                        }

                        ListState.LOADING, ListState.PAGINATING -> {
                            item {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CenterLoadingBox(
                                        modifier = Modifier.size(80.dp),
                                    )
                                }
                            }
                            item {
                                EndOfPage()
                            }
                        }

                        ListState.ERROR -> {
                            item {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(64.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(Res.string.error),
                                        style = typo().bodyMedium,
                                    )
                                }
                            }
                            item {
                                EndOfPage()
                            }
                        }

                        ListState.PAGINATION_EXHAUST -> {
                            item {
                                EndOfPage()
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSearchBar,
                    enter = SearchBarEnter,
                    exit = SearchBarExit,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { searchBarHeightPx = it.size.height }
                            .hazeBlur(HazeInput.Sources(hazeState), barBlurStyle(mutedPaletteBg, 0.55f)),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .windowInsetsPadding(WindowInsets.statusBars),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RippleIconButton(
                                imageVector = SimpIcons.ArrowBackIosNew,
                            ) {
                                navController.navigateUp()
                            }
                            SearchBar(
                                modifier =
                                    Modifier
                                        .height(50.dp)
                                        .padding(horizontal = 12.dp)
                                        .weight(1f),
                                colors =
                                    SearchBarDefaults.colors().copy(
                                        containerColor = Color.Transparent,
                                    ),
                                inputField = {
                                    CompositionLocalProvider(LocalTextStyle provides typo().bodySmall) {
                                        SearchBarDefaults.InputField(
                                            query = query,
                                            onQueryChange = { query = it },
                                            onSearch = { showSearchBar = false },
                                            expanded = showSearchBar,
                                            onExpandedChange = { showSearchBar = it },
                                            placeholder = {
                                                Text(
                                                    stringResource(Res.string.search),
                                                    style = typo().bodyMedium,
                                                )
                                            },
                                        )
                                    }
                                },
                                expanded = false,
                                onExpandedChange = {},
                                windowInsets = WindowInsets(0, 0, 0, 0),
                            ) {
                            }
                            IconButton(
                                onClick = {
                                    showSearchBar = !showSearchBar
                                },
                            ) {
                                Icon(SimpIcons.Close, null, tint = Color.White)
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = selectionState.isActive,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut() + slideOutVertically(),
                ) {
                    SongSelectionTopAppBar(
                        state = selectionState,
                        onSelectAll = {
                            selectionState.toggleSelectAll(filteredTrack.map { it.videoId })
                        },
                        onOpenActions = { showSelectionSheet = true },
                        modifier =
                            Modifier.hazeBlur(HazeInput.Sources(hazeState), barBlurStyle(mutedPaletteBg, 0.55f)),
                    )
                }
                if (showSelectionSheet) {
                    val selectedIds = selectionState.selected.toList()
                    SelectedSongsBottomSheet(
                        count = selectedIds.size,
                        onDismiss = { showSelectionSheet = false },
                        onPlayNext = {
                            selectionViewModel.playNext(selectedIds)
                            selectionState.exit()
                        },
                        onAddToQueue = {
                            selectionViewModel.addToQueue(selectedIds)
                            selectionState.exit()
                        },
                        onAddToPlaylist = { showSelectionAddToPlaylist = true },
                        onDownload = {
                            selectionViewModel.download(selectedIds)
                            selectionState.exit()
                        },
                        onAddToFavorite = {
                            selectionViewModel.addToFavorite(selectedIds)
                            selectionState.exit()
                        },
                    )
                }
                if (showSelectionAddToPlaylist) {
                    val selectedIds = selectionState.selected.toList()
                    val localPlaylists by selectionViewModel.listLocalPlaylist.collectAsStateWithLifecycle()
                    AddToPlaylistModalBottomSheet(
                        isBottomSheetVisible = true,
                        listLocalPlaylist = localPlaylists,
                        listYouTubePlaylist = emptyList(),
                        onDismiss = { showSelectionAddToPlaylist = false },
                        onClick = { playlist ->
                            selectionViewModel.addToPlaylist(playlist.id, selectedIds)
                            selectionState.exit()
                        },
                        onYTPlaylistClick = {},
                    )
                }
                if (itemBottomSheetShow && currentItem != null) {
                    val track = currentItem?.toSongEntity() ?: return@Crossfade
                    NowPlayingBottomSheet(
                        onDismiss = {
                            itemBottomSheetShow = false
                            currentItem = null
                        },
                        navController = navController,
                        song = track,
                        onDelete = {
                            currentItem?.let { item ->
                                viewModel.removeTrack(item)
                            }
                        },
                    )
                }
                if (playlistBottomSheetShow) {
                    Logger.w("PlaylistScreen", "PlaylistBottomSheet")
                    val addToQueue = {
                        viewModel.getFullTracks { track ->
                            sharedViewModel.addListToQueue(
                                track.toCollection(arrayListOf()),
                            )
                        }
                    }
                    PlaylistBottomSheet(
                        onDismiss = { playlistBottomSheetShow = false },
                        playlistId = data.id,
                        playlistName = data.title,
                        playlistDescription = data.description.orEmpty(),
                        playlistVisibility = data.privacy.ifBlank { "PRIVATE" },
                        isYourYouTubePlaylist = isYourYouTubePlaylist && !data.isRadio,
                        onSaveToLocal = {
                            viewModel.getFullTracks { track ->
                                viewModel.saveToLocal(track)
                            }
                        },
                        onEditTitle = { newTitle ->
                            viewModel.updatePlaylistTitle(newTitle, data.id)
                        },
                        onEditPlaylistDetails = { newTitle, newDescription, newVisibility ->
                            viewModel.updatePlaylistDetails(data.id, newTitle, newDescription, newVisibility)
                        },
                        onAddToQueue = if (data.isRadio) null else addToQueue,
                    )
                }
                AnimatedVisibility(
                    visible = shouldHideTopBar && !showSearchBar && !selectionState.isActive,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut() + slideOutVertically(),
                ) {
                    TopAppBar(
                        windowInsets =
                            TopAppBarDefaults.windowInsets.exclude(
                                TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Start),
                            ),
                        title = {
                            Text(
                                text = data.title,
                                style = typo().titleMedium,
                                maxLines = 1,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(
                                            align = Alignment.CenterVertically,
                                        ).basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            animationMode = MarqueeAnimationMode.Immediately,
                                        ).focusable(),
                            )
                        },
                        navigationIcon = {
                            Box(Modifier.padding(horizontal = 5.dp)) {
                                RippleIconButton(
                                    SimpIcons.ArrowBackIosNew,
                                    Modifier
                                        .size(32.dp),
                                    true,
                                ) {
                                    navController.navigateUp()
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    showSearchBar = !showSearchBar
                                },
                            ) {
                                Icon(SimpIcons.Search, null, tint = Color.White)
                            }
                        },
                        colors =
                            TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                            ),
                        modifier =
                            Modifier.hazeBlur(HazeInput.Sources(hazeState), barBlurStyle(mutedPaletteBg, 0.55f)),
                    )
                }
            }

            is PlaylistUIState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CenterLoadingBox(
                        modifier = Modifier.size(80.dp),
                    )
                }
            }

            is PlaylistUIState.Error -> {
                viewModel.makeToast("Error: ${state.message}")
                navController.navigateUp()
            }
        }
    }
}