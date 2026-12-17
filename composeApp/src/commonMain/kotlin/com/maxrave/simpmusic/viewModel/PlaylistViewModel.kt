@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.oblivion.nocturne.viewModel

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewModelScope
import com.oblivion.nocturne.common.Config
import com.oblivion.nocturne.domain.data.entities.DownloadState.STATE_DOWNLOADED
import com.oblivion.nocturne.domain.data.entities.DownloadState.STATE_DOWNLOADING
import com.oblivion.nocturne.domain.data.entities.PlaylistEntity
import com.oblivion.nocturne.domain.data.model.browse.album.Track
import com.oblivion.nocturne.domain.data.model.browse.playlist.Author
import com.oblivion.nocturne.domain.data.model.browse.playlist.PlaylistBrowse
import com.oblivion.nocturne.domain.data.model.browse.playlist.PlaylistState
import com.oblivion.nocturne.domain.extension.now
import com.oblivion.nocturne.domain.mediaservice.handler.DownloadHandler
import com.oblivion.nocturne.domain.mediaservice.handler.PlaylistType
import com.oblivion.nocturne.domain.mediaservice.handler.QueueData
import com.oblivion.nocturne.domain.repository.LocalPlaylistRepository
import com.oblivion.nocturne.domain.repository.PlaylistRepository
import com.oblivion.nocturne.domain.repository.SongRepository
import com.oblivion.nocturne.domain.utils.Resource
import com.oblivion.nocturne.domain.utils.LocalResource
import com.oblivion.nocturne.domain.utils.collectLatestResource
import com.oblivion.nocturne.domain.utils.isRadioPlaylistId
import com.oblivion.nocturne.domain.utils.toListVideoId
import com.oblivion.nocturne.domain.utils.toPlaylistEntity
import com.oblivion.nocturne.domain.utils.toSongEntity
import com.oblivion.nocturne.domain.utils.toTrack
import com.oblivion.nocturne.logger.Logger
import com.oblivion.nocturne.viewModel.PlaylistUIState.Error
import com.oblivion.nocturne.viewModel.PlaylistUIState.Loading
import com.oblivion.nocturne.viewModel.PlaylistUIState.Success
import com.oblivion.nocturne.viewModel.base.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.singleOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.component.inject
import oblivionnocturne.composeapp.generated.resources.Res
import oblivionnocturne.composeapp.generated.resources.auto_created_by_youtube_music
import oblivionnocturne.composeapp.generated.resources.downloading
import oblivionnocturne.composeapp.generated.resources.error
import oblivionnocturne.composeapp.generated.resources.playlist
import oblivionnocturne.composeapp.generated.resources.playlist_is_empty
import oblivionnocturne.composeapp.generated.resources.radio
import oblivionnocturne.composeapp.generated.resources.radio_not_available
import oblivionnocturne.composeapp.generated.resources.shuffle
import oblivionnocturne.composeapp.generated.resources.shuffle_not_available
import oblivionnocturne.composeapp.generated.resources.synced
import oblivionnocturne.composeapp.generated.resources.syncing
import oblivionnocturne.composeapp.generated.resources.view_count

class PlaylistViewModel(
    private val songRepository: SongRepository,
    private val localPlaylistRepository: LocalPlaylistRepository,
    private val playlistRepository: PlaylistRepository,
) : BaseViewModel() {
    val downloadUtils: DownloadHandler by inject<DownloadHandler>()
    private var _uiState = MutableStateFlow<PlaylistUIState>(Loading)
    val uiState: StateFlow<PlaylistUIState> = _uiState

    private var _listColors = MutableStateFlow<List<Color>>(emptyList())
    val listColors: StateFlow<List<Color>> = _listColors

    private var _continuation = MutableStateFlow<String?>(null)
    val continuation: StateFlow<String?> = _continuation

    private var _playlistEntity: MutableStateFlow<PlaylistEntity?> = MutableStateFlow(null)
    var playlistEntity: StateFlow<PlaylistEntity?> = _playlistEntity

    val downloadState = _playlistEntity.map { it?.downloadState ?: 0 }.stateIn(viewModelScope, WhileSubscribed(1000), 0)
    val liked = _playlistEntity.map { it?.liked == true }.stateIn(viewModelScope, WhileSubscribed(1000), false)

    private var _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks
    private val savedOrderByPlaylist = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

    private fun applySavedOrder(playlistId: String, rawTracks: List<Track>): List<Track> {
        val cleanId = playlistId.removePrefix("VL")
        val savedIds = savedOrderByPlaylist[cleanId] ?: savedOrderByPlaylist[playlistId] ?: return rawTracks
        if (savedIds.isEmpty() || rawTracks.isEmpty()) return rawTracks
        val byId = rawTracks.associateBy { it.videoId }
        val ordered = savedIds.mapNotNull { byId[it] }
        val remaining = rawTracks.filter { it.videoId !in savedIds.toSet() }
        return if (ordered.isNotEmpty()) ordered + remaining else rawTracks
    }

    private var _tracksListState = MutableStateFlow<ListState>(ListState.IDLE)
    val tracksListState: StateFlow<ListState> = _tracksListState

    private var collectDownloadedJob: Job? = null
    private var _downloadedList = MutableStateFlow<List<String>>(emptyList())
    val downloadedList: StateFlow<List<String>> = _downloadedList

    private var playlistEntityJob: Job? = null
    private var newUpdateJob: Job? = null
    private var checkDownloadedPlaylist: Job? = null

    init {
        viewModelScope.launch {
            val listTrackStringJob =
                launch(Dispatchers.IO) {
                    downloadState
                        .collectLatest { state ->
                            newUpdateJob?.cancel()
                            val id = playlistEntity.value?.id ?: return@collectLatest
                            if (state == STATE_DOWNLOADING || state == STATE_DOWNLOADED) {
                                getFullTracks { tracks ->
                                    newUpdateJob =
                                        launch {
                                            val listSongs = songRepository.getSongsByListVideoId(tracks.toListVideoId()).firstOrNull() ?: emptyList()
                                            if (state == STATE_DOWNLOADED && listSongs.isNotEmpty()) {
                                                listSongs.filter { it.downloadState != STATE_DOWNLOADED }.let { notDownloaded ->
                                                    if (notDownloaded.isNotEmpty()) {
                                                        downloadTracks(notDownloaded.map { it.videoId })
                                                        updatePlaylistDownloadState(id, STATE_DOWNLOADING)
                                                    } else {
                                                        updatePlaylistDownloadState(id, STATE_DOWNLOADED)
                                                    }
                                                }
                                            }
                                            downloadUtils.downloads.collectLatest { downloads ->
                                                var count = 0
                                                tracks.forEachIndexed { index, track ->
                                                    val trackDownloadState = downloads[track.videoId]?.first?.state
                                                    val videoDownloadState =
                                                        downloads[track.videoId]?.second?.state ?: DownloadHandler.State.STATE_COMPLETED
                                                    if (trackDownloadState == DownloadHandler.State.STATE_DOWNLOADING ||
                                                        videoDownloadState == DownloadHandler.State.STATE_DOWNLOADING
                                                    ) {
                                                        updatePlaylistDownloadState(id, STATE_DOWNLOADING)
                                                    } else if (trackDownloadState == DownloadHandler.State.STATE_COMPLETED &&
                                                        videoDownloadState == DownloadHandler.State.STATE_COMPLETED
                                                    ) {
                                                        count++
                                                    }
                                                    if (count == tracks.size) {
                                                        updatePlaylistDownloadState(id, STATE_DOWNLOADED)
                                                    }
                                                }
                                            }
                                        }
                                }
                            }
                        }
                }
            listTrackStringJob.join()
        }
    }

    private fun updatePlaylistDownloadState(
        id: String,
        state: Int,
    ) {
        viewModelScope.launch {
            playlistRepository.updatePlaylistDownloadState(id, state)
            delay(500)
            _playlistEntity.update {
                it?.copy(downloadState = state)
            }
        }
    }

    private fun downloadTracks(listJob: List<String>) {
        viewModelScope.launch {
            listJob.forEach { videoId ->
                songRepository.getSongById(videoId).singleOrNull()?.let { song ->
                    if (song.downloadState != STATE_DOWNLOADED) {
                        downloadUtils.downloadTrack(videoId, song.title, song.thumbnails ?: "")
                    }
                }
            }
        }
    }

    private fun resetData() {
        _uiState.value = Loading
        _playlistEntity.value = null
        _downloadedList.value = emptyList()
        _listColors.value = emptyList()
        checkDownloadedPlaylist?.cancel()
        checkDownloadedPlaylist = null
    }

    private var currentPlaylistId: String = ""

    fun getData(id: String) {
        currentPlaylistId = id
        resetData()
        viewModelScope.launch {
            // Check radio
            if (id.isRadioPlaylistId()) {
                playlistRepository
                    .getRadio(
                        id,
                        radioString = getString(Res.string.radio),
                        defaultDescription = getString(Res.string.auto_created_by_youtube_music),
                        viewString = getString(Res.string.view_count),
                    ).collect { res ->
                        val data = res.data
                        when (res) {
                            is Resource.Success if (data != null) -> {
                                Logger.d(tag, "Radio data: $data")
                                _uiState.value =
                                    Success(
                                        data =
                                            PlaylistState(
                                                id = data.first.id,
                                                title = data.first.title,
                                                isRadio = true,
                                                author = data.first.author,
                                                thumbnail =
                                                    data.first.thumbnails
                                                        .lastOrNull()
                                                        ?.url,
                                                description = data.first.description,
                                                trackCount = data.first.trackCount,
                                                year = data.first.year,
                                                privacy = com.oblivion.nocturne.data.parser.normalizePlaylistVisibility(data.first.privacy, default = "PUBLIC"),
                                            ),
                                    )
                                _tracks.value = applySavedOrder(currentPlaylistId.ifBlank { data.first.id }, data.first.tracks)
                                _continuation.value = data.second
                                if (data.second.isNullOrEmpty()) _tracksListState.value = ListState.PAGINATION_EXHAUST
                                playlistRepository.insertRadioPlaylist(data.first.toPlaylistEntity())
                            }

                            else -> {
                                _uiState.value = Error(res.message ?: "Empty response")
                            }
                        }
                    }
            } else {
                // This is an online playlist
                playlistRepository
                    .getPlaylistData(id, getString(Res.string.view_count))
                    .collect { res ->
                        val data = res.data
                        when (res) {
                            is Resource.Success if (data != null) -> {
                                Logger.d(tag, "Playlist data: $data")
                                log("Playlist endpoint: ${data.first.shuffleEndpoint}")
                                val initialPrivacy =
                                    com.oblivion.nocturne.data.parser.normalizePlaylistVisibility(
                                        data.first.privacy,
                                        default = "PUBLIC",
                                    )
                                _uiState.value =
                                    Success(
                                        data =
                                            PlaylistState(
                                                id = data.first.id,
                                                title = data.first.title,
                                                isRadio = false,
                                                author = data.first.author,
                                                thumbnail =
                                                    data.first.thumbnails
                                                        .lastOrNull()
                                                        ?.url,
                                                description = data.first.description,
                                                trackCount = data.first.trackCount,
                                                year = data.first.year,
                                                shuffleEndpoint = data.first.shuffleEndpoint,
                                                radioEndpoint = data.first.radioEndpoint,
                                                privacy = data.first.privacy,
                                            ),
                                    )
                                _tracks.value = applySavedOrder(currentPlaylistId.ifBlank { data.first.id }, data.first.tracks)
                                _continuation.value = data.second
                                if (data.second.isNullOrEmpty()) _tracksListState.value = ListState.PAGINATION_EXHAUST
                                getPlaylistEntity(id = data.first.id, playlistBrowse = data.first)
                            }

                            else -> {
                                getPlaylistEntity(id)
                            }
                        }
                    }
            }
        }
    }

    fun getContinuationTrack(
        playlistId: String,
        continuation: String?,
    ) {
        if (_tracksListState.value == ListState.PAGINATING || _tracksListState.value == ListState.PAGINATION_EXHAUST) {
            return
        }
        viewModelScope.launch {
            if (continuation.isNullOrEmpty()) {
                _tracksListState.value = ListState.PAGINATION_EXHAUST
                return@launch
            } else {
                _tracksListState.value = ListState.PAGINATING
                songRepository
                    .getContinueTrack(
                        playlistId,
                        continuation,
                        fromPlaylist = true,
                    ).collectLatest { res ->
                        res.first?.forEach { track ->
                            songRepository
                                .insertSong(
                                    track
                                        .toSongEntity()
                                        .copy(
                                            inLibrary = Config.REMOVED_SONG_DATE_TIME,
                                        ),
                                ).singleOrNull()
                                ?.let {
                                    log("Insert song: $it")
                                }
                        }
                        _tracks.update { currentList ->
                            val existingIds = currentList.mapTo(hashSetOf()) { it.videoId }
                            val incomingUnique = (res.first ?: emptyList()).filter { existingIds.add(it.videoId) }
                            currentList + incomingUnique
                        }
                        if (res.second.isNullOrEmpty()) {
                            _continuation.value = null
                            _tracksListState.value = ListState.PAGINATION_EXHAUST
                        } else {
                            _continuation.value = res.second
                            _tracksListState.value = ListState.IDLE
                        }
                    }
            }
        }
    }

    private fun getPlaylistEntity(
        id: String,
        playlistBrowse: PlaylistBrowse? = null,
    ) {
        playlistEntityJob?.cancel()
        playlistEntityJob =
            viewModelScope.launch {
                val playlistEntity = playlistRepository.getPlaylist(id).firstOrNull()
                if (playlistBrowse != null) {
                    if (playlistEntity == null) {
                        playlistRepository.insertAndReplacePlaylist(
                            playlistBrowse.toPlaylistEntity(),
                        )
                        delay(500)
                        playlistRepository.getPlaylist(id).collectLatest { playlist ->
                            _playlistEntity.value = playlist
                            playlistRepository.updatePlaylistInLibrary(
                                playlistId = id,
                                inLibrary = now(),
                            )
                        }
                    } else {
                        _playlistEntity.value = playlistEntity
                        playlistRepository.updatePlaylistInLibrary(
                            playlistId = id,
                            inLibrary = now(),
                        )
                    }
                    playlistBrowse.tracks.forEach { tracks ->
                        songRepository
                            .insertSong(
                                tracks.toSongEntity().copy(
                                    inLibrary = Config.REMOVED_SONG_DATE_TIME,
                                ),
                            ).firstOrNull()
                            ?.let {
                                log("Insert song: $it")
                            }
                    }
                } else if (playlistEntity != null) {
                    _playlistEntity.value = playlistEntity
                    playlistRepository.updatePlaylistInLibrary(
                        playlistId = id,
                        inLibrary = now(),
                    )
                    _uiState.value =
                        Success(
                            data =
                                PlaylistState(
                                    id = playlistEntity.id,
                                    title = playlistEntity.title,
                                    isRadio = false,
                                    author =
                                        Author(
                                            id = "",
                                            name = playlistEntity.author ?: "",
                                        ),
                                    thumbnail = playlistEntity.thumbnails,
                                    description = playlistEntity.description,
                                    trackCount = playlistEntity.trackCount,
                                    year = playlistEntity.year ?: now().year.toString(),
                                ),
                        )
                    _tracksListState.value = ListState.LOADING
                    playlistEntity.tracks?.let {
                        songRepository
                            .getSongsByListVideoId(it)
                            .singleOrNull()
                            ?.let { song ->
                                _tracks.value = song.map { it.toTrack() }
                            }
                    }
                    _tracksListState.value = ListState.PAGINATION_EXHAUST
                    if (playlistEntity.downloadState != STATE_DOWNLOADED) {
                        checkDownloadedPlaylist =
                            launch {
                                val listSong =
                                    songRepository
                                        .getSongsByListVideoId(
                                            playlistEntity.tracks ?: emptyList(),
                                        ).firstOrNull()
                                Logger.d(tag, "List song: $listSong")
                                if (!listSong.isNullOrEmpty() && listSong.size == playlistEntity.tracks?.size &&
                                    listSong.all {
                                        it.downloadState == STATE_DOWNLOADED
                                    }
                                ) {
                                    updatePlaylistDownloadState(playlistEntity.id, STATE_DOWNLOADED)
                                }
                            }
                    }
                } else {
                    _uiState.value = Error("Empty response")
                }
            }
    }

    fun setBrush(listColors: List<Color>) {
        _listColors.value = listColors
    }

    fun updatePlaylistLiked(
        liked: Boolean,
        id: String,
    ) {
        viewModelScope.launch {
            val tempLiked = if (liked) 1 else 0
            playlistRepository.updatePlaylistLiked(id, tempLiked)
            _playlistEntity.update {
                it?.copy(
                    liked = tempLiked == 1,
                )
            }
            getFullTracks { }
        }
    }

    fun onUIEvent(event: PlaylistUIEvent) {
        val data = uiState.value.data ?: return
        when (event) {
            is PlaylistUIEvent.ItemClick -> {
                val videoId = event.videoId
                val loadedList = tracks.value
                val clickedSong = loadedList.first { it.videoId == videoId }
                val index = loadedList.indexOf(clickedSong)
                setQueueData(
                    QueueData.Data(
                        listTracks = loadedList.toCollection(arrayListOf<Track>()),
                        firstPlayedTrack = clickedSong,
                        playlistId = data.id,
                        playlistName = "${
                            getString(
                                Res.string.playlist,
                            )
                        } \"${data.title}\"",
                        playlistType = PlaylistType.PLAYLIST,
                        continuation = continuation.value,
                    ),
                )
                loadMediaItem(
                    clickedSong,
                    Config.PLAYLIST_CLICK,
                    index,
                )
            }

            PlaylistUIEvent.PlayAll -> {
                val loadedList = tracks.value
                if (loadedList.isEmpty()) {
                    makeToast(
                        getString(Res.string.playlist_is_empty),
                    )
                    return
                }
                val clickedSong = loadedList.first()
                setQueueData(
                    QueueData.Data(
                        listTracks = loadedList.toCollection(arrayListOf<Track>()),
                        firstPlayedTrack = clickedSong,
                        playlistId = data.id,
                        playlistName = "${
                            getString(
                                Res.string.playlist,
                            )
                        } \"${data.title}\"",
                        playlistType = PlaylistType.PLAYLIST,
                        continuation = continuation.value,
                    ),
                )
                loadMediaItem(
                    clickedSong,
                    Config.PLAYLIST_CLICK,
                    0,
                )
            }

            PlaylistUIEvent.Shuffle -> {
                val shuffleEndpoint = data.shuffleEndpoint
                if (shuffleEndpoint == null) {
                    makeToast(
                        getString(Res.string.shuffle_not_available),
                    )
                    return
                } else {
                    viewModelScope.launch {
                        songRepository.getRadioFromEndpoint(shuffleEndpoint).collectLatest { res ->
                            val result = res.data
                            when (res) {
                                is Resource.Success if (result != null) -> {
                                    Logger.d(tag, "Shuffle data: ${result.first.size}")
                                    setQueueData(
                                        QueueData.Data(
                                            listTracks = result.first.toCollection(arrayListOf<Track>()),
                                            firstPlayedTrack = result.first.firstOrNull() ?: return@collectLatest,
                                            playlistId = shuffleEndpoint.playlistId,
                                            playlistName = "\"${data.title}\" ${getString(Res.string.shuffle)}",
                                            playlistType = PlaylistType.RADIO,
                                            continuation = result.second,
                                        ),
                                    )
                                    loadMediaItem(
                                        result.first.firstOrNull() ?: return@collectLatest,
                                        Config.RADIO_CLICK,
                                        0,
                                    )
                                }

                                else -> {
                                    makeToast(
                                        res.message ?: getString(Res.string.error),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PlaylistUIEvent.StartRadio -> {
                val radioEndpoint = data.radioEndpoint
                if (radioEndpoint == null) {
                    makeToast(
                        getString(Res.string.radio_not_available),
                    )
                    return
                } else {
                    viewModelScope.launch {
                        songRepository.getRadioFromEndpoint(radioEndpoint).collectLatest { res ->
                            val result = res.data
                            when (res) {
                                is Resource.Success if (result != null) -> {
                                    Logger.d(tag, "Radio data: ${result.first.size}")
                                    setQueueData(
                                        QueueData.Data(
                                            listTracks = result.first.toCollection(arrayListOf<Track>()),
                                            firstPlayedTrack = result.first.firstOrNull() ?: return@collectLatest,
                                            playlistId = radioEndpoint.playlistId,
                                            playlistName = "\"${data.title}\" ${getString(Res.string.radio)}",
                                            playlistType = PlaylistType.RADIO,
                                            continuation = result.second,
                                        ),
                                    )
                                    loadMediaItem(
                                        result.first.firstOrNull() ?: return@collectLatest,
                                        Config.RADIO_CLICK,
                                        0,
                                    )
                                }

                                else -> {
                                    makeToast(
                                        res.message ?: getString(Res.string.error),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PlaylistUIEvent.Download -> {
                downloadFullPlaylist()
            }

            PlaylistUIEvent.Favorite -> {
                updatePlaylistLiked(!liked.value, data.id)
            }
        }
    }

    fun getFullTracks(callback: (List<Track>) -> Unit) {
        viewModelScope.launch {
            if (tracksListState.value == ListState.PAGINATION_EXHAUST) {
                _playlistEntity.value
                    ?.copy(
                        tracks = tracks.value.toListVideoId(),
                        trackCount = tracks.value.size,
                    )?.let {
                        playlistRepository.insertAndReplacePlaylist(it)
                    }
                callback(tracks.value)
            } else {
                val id = uiState.value.data?.id ?: return@launch
                tracksListState.collectLatest { state ->
                    if (state == ListState.PAGINATION_EXHAUST) {
                        _playlistEntity.value
                            ?.copy(
                                tracks = tracks.value.toListVideoId(),
                                trackCount = tracks.value.size,
                            )?.let {
                                playlistRepository.insertAndReplacePlaylist(it)
                            }
                        callback(tracks.value)
                    } else if (state != ListState.PAGINATING) {
                        getContinuationTrack(id, continuation.value)
                    }
                }
            }
        }
    }

    fun saveToLocal(tracks: List<Track>) {
        viewModelScope.launch {
            val data = uiState.value.data ?: return@launch
            localPlaylistRepository
                .syncYouTubePlaylistToLocalPlaylist(
                    data,
                    tracks,
                    getString(Res.string.synced),
                    getString(Res.string.error),
                ).collectLatestResource(
                    onSuccess = {
                        makeToast(it)
                    },
                    onLoading = {
                        makeToast(getString(Res.string.syncing))
                    },
                    onError = {
                        makeToast(it)
                    },
                )
        }
    }

    fun downloadFullPlaylist() {
        viewModelScope.launch {
            val id = playlistEntity.value?.id ?: return@launch
            makeToast(getString(Res.string.downloading))
            updatePlaylistDownloadState(id, STATE_DOWNLOADING)
            getFullTracks { tracks ->
                tracks.forEach {
                    viewModelScope.launch {
                        downloadUtils.downloadTrack(it.videoId, it.title, it.thumbnails?.lastOrNull()?.url ?: "")
                    }
                }
            }
        }
    }

    fun removeTrack(track: Track) {
        _tracks.update { current ->
            val idx = current.indexOfFirst { it.videoId == track.videoId && it.title == track.title }
                .takeIf { it >= 0 } ?: current.indexOf(track)
            if (idx >= 0) {
                current.toMutableList().apply { removeAt(idx) }
            } else {
                current
            }
        }
        val playlistId = currentPlaylistId
        if (playlistId.isBlank() || track.videoId.isBlank()) return
        viewModelScope.launch {
            val allLocal = localPlaylistRepository.getAllLocalPlaylists().firstOrNull().orEmpty()
            val normalizedTarget = playlistId.removePrefix("VL")
            val matchedLocal = allLocal.firstOrNull { lp ->
                lp.id.toString() == playlistId ||
                    lp.youtubePlaylistId?.removePrefix("VL") == normalizedTarget
            }
            if (matchedLocal != null) {
                localPlaylistRepository
                    .removeTrackFromLocalPlaylist(
                        id = matchedLocal.id,
                        song = track.toSongEntity(),
                        successMessage = "Successfully removed",
                        updatedYtMessage = "Successfully removed",
                        errorMessage = getString(Res.string.error),
                    ).collect { res ->
                        when (res) {
                            is LocalResource.Success -> makeToast("Successfully removed")
                            is LocalResource.Error -> makeToast(res.message ?: getString(Res.string.error))
                            is LocalResource.Loading -> Unit
                        }
                    }
            } else {
                localPlaylistRepository
                    .removeTrackFromYouTubePlaylist(
                        youtubePlaylistId = normalizedTarget,
                        videoId = track.videoId,
                        updatedYtMessage = "Successfully removed",
                        errorMessage = getString(Res.string.error),
                    ).collect { res ->
                        when (res) {
                            is LocalResource.Success -> makeToast("Successfully removed")
                            is LocalResource.Error -> makeToast(res.message ?: getString(Res.string.error))
                            is LocalResource.Loading -> Unit
                        }
                    }
            }
        }
    }

    fun updatePlaylistTitle(
        title: String,
        id: String,
    ) {
        val currentPrivacy = com.oblivion.nocturne.data.parser.normalizePlaylistVisibility((_uiState.value as? Success)?.data?.privacy, default = "PUBLIC")
        val currentDesc = (_uiState.value as? Success)?.data?.description.orEmpty()
        updatePlaylistDetails(
            id = id,
            title = title,
            description = currentDesc,
            visibility = currentPrivacy,
        )
    }

    fun updatePlaylistDetails(
        id: String,
        title: String,
        description: String = "",
        visibility: String = "PRIVATE",
    ) {
        viewModelScope.launch {
            playlistRepository
                .updateYourYouTubePlaylistDetails(
                    playlistId = id,
                    newTitle = title,
                    newDescription = description,
                    newVisibility = visibility,
                ).collect {
                    when (it) {
                        is Resource.Success -> {
                            getData(id)
                            makeToast(it.data ?: "Save successful")
                        }

                        is Resource.Error -> {
                            makeToast(it.message ?: getString(Res.string.error))
                        }
                    }
                }
        }
    }

    fun reorderTracks(newTracks: List<Track>) {
        _tracks.value = newTracks
        val playlistId = currentPlaylistId
        if (playlistId.isBlank() || newTracks.isEmpty()) return
        viewModelScope.launch {
            localPlaylistRepository
                .reorderPlaylistTracks(
                    playlistId = playlistId,
                    newTracks = newTracks,
                ).collect { res ->
                    when (res) {
                        is LocalResource.Success -> {
                            makeToast(res.data ?: "Playlist reordered & synced with YouTube Music")
                        }

                        is LocalResource.Error -> {
                            makeToast(res.message ?: getString(Res.string.error))
                        }

                        is LocalResource.Loading -> Unit
                    }
                }
        }
    }

    fun reorderPlaylistTracks(
        playlistId: String,
        reorderedTracks: List<Track>,
        onComplete: (Boolean) -> Unit,
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val current = _tracks.value
                val orderedIds = reorderedTracks.map { it.videoId }.filter { it.isNotBlank() }
                val updated =
                    if (orderedIds.isNotEmpty() && current.isNotEmpty()) {
                        val mapById = current.associateBy { it.videoId }
                        orderedIds.mapNotNull { mapById[it] } +
                            current.filter { it.videoId !in orderedIds }
                    } else {
                        reorderedTracks
                    }

                val targetId = playlistId.ifBlank { currentPlaylistId }.removePrefix("VL")
                if (targetId.isNotBlank() && orderedIds.isNotEmpty()) {
                    savedOrderByPlaylist[targetId] = orderedIds
                    if (currentPlaylistId.isNotBlank()) {
                        savedOrderByPlaylist[currentPlaylistId] = orderedIds
                    }
                }

                if (updated.isNotEmpty()) {
                    _tracks.value = updated
                }

                if (targetId.isNotBlank() && current.size >= 2 && updated.size >= 2) {
                    val beforeIds = current.map { it.videoId }
                    val afterIds = updated.map { it.videoId }
                    val movedId =
                        beforeIds.firstOrNull { id ->
                            beforeIds.indexOf(id) != afterIds.indexOf(id)
                        }
                    if (movedId != null) {
                        val fromIdx = beforeIds.indexOf(movedId)
                        val toIdx = afterIds.indexOf(movedId)
                        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                            val allLocal = localPlaylistRepository.getAllLocalPlaylists().firstOrNull().orEmpty()
                            val matchedLocal = allLocal.firstOrNull { lp ->
                                lp.id.toString() == playlistId ||
                                    lp.id.toString() == currentPlaylistId ||
                                    lp.youtubePlaylistId?.removePrefix("VL") == targetId
                            }
                            if (matchedLocal != null) {
                                localPlaylistRepository
                                    .moveItemInSyncedPlaylist(
                                        playlistId = matchedLocal.id,
                                        fromIndex = fromIdx,
                                        toIndex = toIdx,
                                    ).collect { res ->
                                        when (res) {
                                            is LocalResource.Error ->
                                                Logger.w(tag, "reorderPlaylistTracks sync warning: ${res.message}")
                                            is LocalResource.Success,
                                            is LocalResource.Loading,
                                            -> Unit
                                        }
                                    }
                            }
                        }
                    }
                }

                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(true)
                }
            } catch (e: Exception) {
                Logger.e(tag, "reorderPlaylistTracks failed: ${e.message}")
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(false)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        collectDownloadedJob?.cancel()
        playlistEntityJob?.cancel()
    }
}

sealed class PlaylistUIState(
    val data: PlaylistState? = null,
    val message: String? = null,
) {
    data object Loading : PlaylistUIState()

    class Success(
        data: PlaylistState,
    ) : PlaylistUIState(
            data = data,
        )

    class Error(
        message: String? = null,
    ) : PlaylistUIState(
            message = message,
        )
}

sealed class PlaylistUIEvent {
    data object PlayAll : PlaylistUIEvent()

    data object Shuffle : PlaylistUIEvent()

    data object StartRadio : PlaylistUIEvent()

    data class ItemClick(
        val videoId: String,
    ) : PlaylistUIEvent()

    data object Favorite : PlaylistUIEvent()

    data object Download : PlaylistUIEvent()
}

enum class ListState {
    IDLE,
    LOADING,
    PAGINATING,
    ERROR,
    PAGINATION_EXHAUST,
}