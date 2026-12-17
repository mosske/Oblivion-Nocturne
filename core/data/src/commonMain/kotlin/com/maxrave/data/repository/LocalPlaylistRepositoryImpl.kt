@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.oblivion.nocturne.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.oblivion.nocturne.data.db.Converters
import com.oblivion.nocturne.data.db.datasource.LocalDataSource
import com.oblivion.nocturne.data.io.readLocalImageBytes
import com.oblivion.nocturne.data.extension.getFullDataFromDB
import com.oblivion.nocturne.data.mapping.toListTrack
import com.oblivion.nocturne.data.mapping.toTrack
import com.oblivion.nocturne.data.paging.LocalPlaylistPagingSource
import com.oblivion.nocturne.data.paging.LocalPlaylistTimeBasedPagingSource
import com.oblivion.nocturne.data.parser.parseSetVideoId
import com.oblivion.nocturne.domain.data.entities.DownloadState
import com.oblivion.nocturne.domain.data.entities.LocalPlaylistEntity
import com.oblivion.nocturne.domain.data.entities.LocalPlaylistEntity.YouTubeSyncState.Synced
import com.oblivion.nocturne.domain.data.entities.LocalPlaylistEntity.YouTubeSyncState.Syncing
import com.oblivion.nocturne.domain.data.entities.PairSongLocalPlaylist
import com.oblivion.nocturne.domain.data.entities.SetVideoIdEntity
import com.oblivion.nocturne.domain.data.entities.SongEntity
import com.oblivion.nocturne.domain.data.model.browse.album.Track
import com.oblivion.nocturne.domain.data.model.browse.playlist.PlaylistState
import com.oblivion.nocturne.domain.extension.now
import com.oblivion.nocturne.domain.repository.LocalPlaylistRepository
import com.oblivion.nocturne.domain.utils.FilterState
import com.oblivion.nocturne.domain.utils.LocalResource
import com.oblivion.nocturne.domain.utils.toListVideoId
import com.oblivion.nocturne.domain.utils.toSongEntity
import com.oblivion.nocturne.domain.utils.wrapDataResource
import com.oblivion.nocturne.domain.utils.wrapMessageResource
import com.oblivion.nocturne.kotlinytmusicscraper.YouTube
import com.oblivion.nocturne.kotlinytmusicscraper.extension.verifyYouTubePlaylistId
import com.oblivion.nocturne.kotlinytmusicscraper.models.MusicShelfRenderer
import com.oblivion.nocturne.kotlinytmusicscraper.models.SongItem
import com.oblivion.nocturne.kotlinytmusicscraper.models.response.SearchResponse
import com.oblivion.nocturne.kotlinytmusicscraper.pages.NextPage
import com.oblivion.nocturne.kotlinytmusicscraper.pages.SearchPage
import com.oblivion.nocturne.kotlinytmusicscraper.parser.getPlaylistContinuation
import com.oblivion.nocturne.kotlinytmusicscraper.parser.playlistContinuationContents
import com.oblivion.nocturne.logger.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime

private const val TAG = "LocalPlaylistRepositoryImpl"

internal class LocalPlaylistRepositoryImpl(
    private val localDataSource: LocalDataSource,
    private val youTube: YouTube,
) : LocalPlaylistRepository {
    override fun getLocalPlaylist(id: Long) =
        wrapDataResource {
            localDataSource.getLocalPlaylist(id)
        }

    override fun getAllLocalPlaylists(): Flow<List<LocalPlaylistEntity>> =
        flow {
            val list =
                getFullDataFromDB { limit, offset ->
                    localDataSource.getAllLocalPlaylists(limit, offset)
                }
            emit(list)
        }.flowOn(Dispatchers.IO)

    override suspend fun updateLocalPlaylistTracks(
        tracks: List<String>,
        id: Long,
    ) = withContext(Dispatchers.IO) { localDataSource.updateLocalPlaylistTracks(tracks, id) }

    override suspend fun updateLocalPlaylistDownloadState(
        downloadState: Int,
        id: Long,
    ) = withContext(Dispatchers.IO) {
        localDataSource.updateLocalPlaylistDownloadState(
            downloadState,
            id,
        )
    }

    override suspend fun updateLocalPlaylistYouTubePlaylistSyncState(
        id: Long,
        syncState: Int,
    ) = withContext(Dispatchers.IO) {
        localDataSource.updateLocalPlaylistYouTubePlaylistSyncState(id, syncState)
    }

    override fun downloadStateFlow(id: Long): Flow<Int> = localDataSource.getDownloadStateFlowOfLocalPlaylist(id)

    override fun getAllDownloadingLocalPlaylists(): Flow<List<LocalPlaylistEntity>> =
        flow {
            emit(
                getFullDataFromDB { limit, offset ->
                    localDataSource.getAllDownloadingLocalPlaylists(limit, offset)
                },
            )
        }.flowOn(Dispatchers.IO)

    override fun listTrackFlow(id: Long): Flow<List<String>> =
        localDataSource
            .getListTracksFlowOfLocalPlaylist(id)
            .map { Converters().fromString(it.firstOrNull()) ?: emptyList() }

    override fun searchTracks(
        id: Long,
        query: String,
        limit: Int,
    ): Flow<List<Pair<SongEntity, PairSongLocalPlaylist>>> =
        flow {
            val pairs = localDataSource.searchPlaylistPairSong(id, query, limit)
            if (pairs.isEmpty()) {
                emit(emptyList())
                return@flow
            }
            // Two steps, the same shape LocalPlaylistPagingSource uses: the join narrows the rows,
            // then the songs are fetched by id. Re-sorted by the pair order afterwards because the
            // id lookup returns them in whatever order the database finds them.
            val byId = localDataSource.getSongByListVideoIdFull(pairs.map { it.songId }).associateBy { it.videoId }
            emit(pairs.mapNotNull { pair -> byId[pair.songId]?.let { it to pair } })
        }.flowOn(Dispatchers.IO)

    override fun getTracksPaging(
        id: Long,
        filter: FilterState,
    ): Flow<PagingData<Pair<SongEntity, PairSongLocalPlaylist>>> {
        if (filter == FilterState.CustomOrder || filter == FilterState.Title) {
            return Pager(
                config = PagingConfig(pageSize = 100, prefetchDistance = 5),
                pagingSourceFactory = {
                    LocalPlaylistPagingSource(
                        playlistId = id,
                        filter = filter,
                        localDataSource = localDataSource,
                    )
                },
            ).flow
        } else {
            return Pager(
                config = PagingConfig(pageSize = 100, prefetchDistance = 5),
                pagingSourceFactory = {
                    LocalPlaylistTimeBasedPagingSource(
                        playlistId = id,
                        filter = filter,
                        localDataSource = localDataSource,
                    )
                },
            ).flow
        }
    }

    override suspend fun getFullPlaylistTracks(id: Long): List<SongEntity> {
        val playlist = localDataSource.getLocalPlaylist(id) ?: return emptyList()
        Logger.d(TAG, "getFullPlaylistTracks: $playlist")
        val tracks = mutableListOf<SongEntity>()
        var currentPage = 0
        while (true) {
            val pairs =
                localDataSource.getPlaylistPairSongByOffset(
                    playlistId = id,
                    filterState = FilterState.CustomOrder,
                    offset = currentPage,
                )
            if (pairs.isNullOrEmpty()) {
                break
            }
            val songs =
                localDataSource
                    .getSongByListVideoIdFull(
                        pairs.map { it.songId },
                    )
            val idValue = songs.associateBy { it.videoId }
            val sorted =
                pairs.mapNotNull {
                    idValue[it.songId]
                }
            tracks.addAll(sorted)
            currentPage++
        }
        return tracks
    }

    override suspend fun getListTrackVideoId(id: Long): List<String> {
        val playlist = localDataSource.getLocalPlaylist(id)
        return playlist?.tracks ?: emptyList()
    }

    override fun insertLocalPlaylist(
        localPlaylist: LocalPlaylistEntity,
        successMessage: String,
    ): Flow<LocalResource<String>> =
        wrapMessageResource(
            successMessage = successMessage,
        ) {
            localDataSource.insertLocalPlaylist(localPlaylist)
        }

    override fun deleteLocalPlaylist(
        id: Long,
        successMessage: String,
    ) = wrapMessageResource(
        successMessage = successMessage,
    ) {
        localDataSource.deleteLocalPlaylist(id)
    }

    override fun updateTitleLocalPlaylist(
        id: Long,
        newTitle: String,
        updatedMessage: String,
        updatedYtMessage: String,
        errorMessage: String,
    ): Flow<LocalResource<String>> =
        flow {
            emit(LocalResource.Loading<String>())
            runCatching {
                localDataSource.updateLocalPlaylistTitle(id = id, title = newTitle)
            }.onSuccess {
                emit(LocalResource.Success(updatedMessage))
                val localPlaylist = localDataSource.getLocalPlaylist(id)
                val ytId = localPlaylist?.youtubePlaylistId
                if (ytId != null) {
                    youTube
                        .editPlaylist(ytId, newTitle)
                        .onSuccess {
                            emit(LocalResource.Success("Save successful"))
                        }.onFailure {
                            emit(LocalResource.Error<String>(it.message ?: errorMessage))
                        }
                }
            }.onFailure {
                emit(LocalResource.Error<String>(it.message ?: errorMessage))
            }
        }.flowOn(Dispatchers.IO)

    override fun updatePlaylistDetailsLocalPlaylist(
        id: Long,
        newTitle: String,
        newDescription: String,
        newVisibility: String,
        updatedMessage: String,
        updatedYtMessage: String,
        errorMessage: String,
    ): Flow<LocalResource<String>> =
        flow {
            emit(LocalResource.Loading<String>())
            val normalizedVisibility = com.oblivion.nocturne.data.parser.normalizePlaylistVisibility(
                raw = newVisibility,
                default = "PRIVATE",
            )
            runCatching {
                localDataSource.updateLocalPlaylistDetails(
                    title = newTitle,
                    description = newDescription,
                    visibility = normalizedVisibility,
                    id = id,
                )
            }.onSuccess {
                val localPlaylist = localDataSource.getLocalPlaylist(id)
                val ytId = localPlaylist?.youtubePlaylistId
                if (ytId != null) {
                    youTube
                        .editPlaylist(
                            playlistId = ytId,
                            title = newTitle,
                            description = newDescription,
                            privacy = normalizedVisibility,
                        ).onSuccess {
                            emit(LocalResource.Success(updatedYtMessage))
                        }.onFailure {
                            emit(LocalResource.Error<String>(it.message ?: errorMessage))
                        }
                } else {
                    emit(LocalResource.Success(updatedMessage))
                }
            }.onFailure {
                emit(LocalResource.Error<String>(it.message ?: errorMessage))
            }
        }.flowOn(Dispatchers.IO)

    override fun updateThumbnailLocalPlaylist(
        id: Long,
        newThumbnail: String,
        successMessage: String,
    ) = flow<LocalResource<String>> {
        emit(LocalResource.Loading())
        runCatching {
            localDataSource.updateLocalPlaylistThumbnail(id = id, thumbnail = newThumbnail)
            pushCustomThumbnailToYouTube(id, newThumbnail)
        }.onSuccess { youTubeError ->
            // The image IS saved locally either way. Reporting the YouTube half as an error anyway
            // is deliberate: the user pressed this to change the cover of a synced playlist, and
            // silently keeping the old one on YouTube is the failure they need to know about.
            if (youTubeError == null) {
                emit(LocalResource.Success(successMessage))
            } else {
                emit(LocalResource.Error<String>(youTubeError))
            }
        }.onFailure {
            emit(LocalResource.Error<String>(it.message ?: "Error updating playlist thumbnail"))
        }
    }.flowOn(Dispatchers.IO)

    override fun updateDownloadState(
        id: Long,
        downloadState: Int,
        successMessage: String,
    ) = wrapMessageResource(
        successMessage = successMessage,
    ) {
        localDataSource.updateLocalPlaylistDownloadState(id = id, downloadState = downloadState)
    }

    override fun syncYouTubePlaylistToLocalPlaylist(
        playlist: PlaylistState,
        tracks: List<Track>,
        successMessage: String,
        errorMessage: String,
    ): Flow<LocalResource<String>> =
        flow<LocalResource<String>> {
            emit(LocalResource.Loading())
            val localPlaylistEntity =
                LocalPlaylistEntity(
                    title = playlist.title,
                    description = playlist.description.orEmpty(),
                    thumbnail = playlist.thumbnail,
                    youtubePlaylistId = playlist.id,
                    tracks = tracks.toListVideoId(),
                    downloadState = DownloadState.STATE_NOT_DOWNLOADED,
                    syncState = Syncing,
                )
            runBlocking { localDataSource.insertLocalPlaylist(localPlaylistEntity) }
            val localPlaylistId =
                localDataSource.getLocalPlaylistByYoutubePlaylistId(playlist.id)?.id
                    ?: throw Exception(errorMessage)
            tracks.forEachIndexed { i, track ->
                runBlocking {
                    localDataSource.insertSong(
                        track.toSongEntity(),
                    )
                    localDataSource.insertPairSongLocalPlaylist(
                        PairSongLocalPlaylist(
                            playlistId = localPlaylistId,
                            songId = track.videoId,
                            position = i,
                            inPlaylist = now(),
                        ),
                    )
                }
            }
            val ytPlaylistId = playlist.id
            val id = ytPlaylistId.verifyYouTubePlaylistId()
            youTube
                .customQuery(browseId = id, setLogin = true)
                .onSuccess { res ->
                    val listContent: ArrayList<MusicShelfRenderer.Content> = arrayListOf()
                    val data =
                        res.contents
                            ?.twoColumnBrowseResultsRenderer
                            ?.secondaryContents
                            ?.sectionListRenderer
                            ?.contents
                            ?.firstOrNull()
                            ?.musicPlaylistShelfRenderer
                            ?.contents
                    data?.let { listContent.addAll(it) }
                    // Follow the track shelf's own continuation, as the playlist screen does. The
                    // section list's token leads to a carousel of other playlists, not to the next
                    // tracks, so every track past the first page (100) was left without a setVideoId.
                    var continueParam = res.getPlaylistContinuation()
                    // A token seen twice would loop forever.
                    val seenContinuations = mutableSetOf<String>()
                    while (continueParam != null && seenContinuations.add(continueParam)) {
                        youTube
                            .customQuery(
                                "",
                                continuation = continueParam,
                                setLogin = true,
                            ).onSuccess { values ->
                                values.playlistContinuationContents()?.let { listContent.addAll(it) }
                                continueParam = values.getPlaylistContinuation()
                            }.onFailure { continueParam = null }
                    }
                    if (listContent.isEmpty()) {
                        emit(LocalResource.Error("Can't get setVideoId"))
                    }
                    val parsed = parseSetVideoId(ytPlaylistId, listContent)
                    if (parsed.isEmpty()) {
                        emit(LocalResource.Error("Can't get setVideoId"))
                    }
                    parsed.forEach { setVideoId ->
                        localDataSource.insertSetVideoId(setVideoId)
                    }
                    localDataSource.updateLocalPlaylistYouTubePlaylistSyncState(
                        localPlaylistId,
                        Synced,
                    )
                    emit(LocalResource.Success(successMessage))
                }.onFailure {
                    emit(LocalResource.Error("Can't get setVideoId"))
                }
        }.flowOn(
            Dispatchers.IO,
        )

    /**
     * Sync local playlist to YouTube playlist
     * return youtubePlaylistId
     * @param playlistId
     * @return Flow<LocalResource<String>>
     */
    override fun syncLocalPlaylistToYouTubePlaylist(
        playlistId: Long,
        successMessage: String,
        errorMessage: String,
    ) = flow<LocalResource<String>> {
        emit(LocalResource.Loading())
        val playlist = localDataSource.getLocalPlaylist(playlistId) ?: return@flow
        val res =
            youTube.createPlaylist(
                playlist.title,
                playlist.tracks,
            )
        val value = res.getOrNull()
        if (res.isSuccess && value != null) {
            val ytId = value.playlistId
            Logger.d(TAG, "syncLocalPlaylistToYouTubePlaylist: $ytId")
            youTube
                .getYouTubePlaylistFullTracksWithSetVideoId(ytId)
                .onSuccess { list ->
                    Logger.d(TAG, "syncLocalPlaylistToYouTubePlaylist: onSuccess song ${list.map { it.first.title }}")
                    Logger.d(TAG, "syncLocalPlaylistToYouTubePlaylist: onSuccess setVideoId ${list.map { it.second }}")
                    list.forEach { new ->
                        localDataSource.insertSong(new.first.toTrack().toSongEntity())
                        localDataSource.insertSetVideoId(
                            SetVideoIdEntity(
                                videoId = new.first.id,
                                setVideoId = new.second,
                                youtubePlaylistId = ytId,
                            ),
                        )
                    }
                    if (list.isEmpty()) Logger.w(TAG, "syncLocalPlaylistToYouTubePlaylist: SetVideoIds Empty list")
                    localDataSource.updateLocalPlaylistYouTubePlaylistId(playlistId, ytId)
                    localDataSource.updateLocalPlaylistYouTubePlaylistSyncState(playlistId, Synced)
                    // Carry a cover the user picked over to the new YouTube playlist. Without this
                    // the playlist arrives wearing YouTube's own four-song collage, which is what
                    // the user was trying to replace in the first place.
                    //
                    // The returned reason is deliberately dropped HERE and only logged: the sync
                    // itself has already succeeded, and reporting a cover problem as a sync error
                    // would tell the user the playlist did not sync when it did. The other caller,
                    // where changing the cover IS the whole operation, does surface it.
                    pushCustomThumbnailToYouTube(playlistId, playlist.thumbnail)
                    Logger.d(TAG, "syncLocalPlaylistToYouTubePlaylist: $ytId")
                    emit(LocalResource.Success(ytId))
                }.onFailure {
                    emit(LocalResource.Error(it.message ?: errorMessage))
                }
        } else {
            val e = res.exceptionOrNull()
            e?.printStackTrace()
            emit(LocalResource.Error(e?.message ?: errorMessage))
        }
    }

    /**
     * Mirrors a locally picked cover onto the YouTube playlist backing this local one.
     *
     * Silent on every failure. It is a best-effort extra on top of an operation the user already
     * considers done — the cover is saved locally either way, and a signed-out account or a revoked
     * file permission must not turn "cover changed" into an error.
     */
    private suspend fun pushCustomThumbnailToYouTube(
        playlistId: Long,
        thumbnail: String?,
    ): String? {
        // Returns null when there was nothing to do or the upload worked, and a reason when the
        // user should be told. Two of the three "nothing to do" cases are NOT failures: a playlist
        // that is not synced has no YouTube cover to set, and a http(s) thumbnail is one this app
        // derived from a track rather than something the user picked — pushing that back would
        // overwrite the cover with art nobody chose.
        val ytId =
            runCatching {
                localDataSource
                    .getLocalPlaylist(playlistId)
                    ?.youtubePlaylistId
                    ?.takeIf { it.isNotBlank() }
            }.getOrNull()
        if (ytId == null) {
            Logger.d(TAG, "Cover push skipped for $playlistId: playlist is not synced to YouTube")
            return null
        }
        val uri = thumbnail?.takeIf { it.isNotBlank() && !it.startsWith("http") }
        if (uri == null) {
            Logger.d(TAG, "Cover push skipped for $playlistId: not a locally picked image ($thumbnail)")
            return null
        }
        val bytes = readLocalImageBytes(uri)
        if (bytes == null) {
            Logger.w(TAG, "Cover push failed for $playlistId: could not read $uri")
            return "Could not read the selected image"
        }
        Logger.d(TAG, "Uploading cover for $playlistId -> $ytId (${bytes.size} bytes)")
        return youTube
            .setPlaylistCustomThumbnail(ytId, bytes)
            .fold(
                onSuccess = { status ->
                    Logger.d(TAG, "Cover uploaded for $ytId, status $status")
                    if (status in 200..299) null else "YouTube rejected the cover (HTTP $status)"
                },
                onFailure = {
                    Logger.e(TAG, "Cover upload failed for $ytId: ${it.message}")
                    it.message ?: "Could not update the cover on YouTube"
                },
            )
    }

    override fun unsyncLocalPlaylist(
        id: Long,
        successMessage: String,
    ) = wrapMessageResource(
        successMessage = successMessage,
    ) {
        localDataSource.unsyncLocalPlaylist(id)
    }

    override fun updateSyncState(
        id: Long,
        syncState: Int,
        successMessage: String,
    ) = wrapMessageResource(
        successMessage = successMessage,
    ) {
        localDataSource.updateLocalPlaylistYouTubePlaylistSyncState(id, syncState)
    }

    override fun updateYouTubePlaylistId(
        id: Long,
        youtubePlaylistId: String,
        successMessage: String,
    ) = wrapMessageResource(
        successMessage = successMessage,
    ) {
        localDataSource.updateLocalPlaylistYouTubePlaylistId(id, youtubePlaylistId)
    }

    override fun updateListTrackSynced(id: Long) =
        flow<Boolean> {
            val localPlaylist = localDataSource.getLocalPlaylist(id) ?: return@flow
            val tracks = localPlaylist.tracks ?: emptyList()
            val currentTracks = tracks.toMutableList()
            localPlaylist.youtubePlaylistId?.let { ytId ->
                Logger.d(TAG, "updateListTrackSynced: $ytId")
                youTube
                    .getYouTubePlaylistFullTracksWithSetVideoId(ytId)
                    .onSuccess { list ->
                        Logger.d(TAG, "updateListTrackSynced: onSuccess ${list.map { it.first.title }}")
                        val newTrack =
                            list
                                .map { it.first }
                                .toListTrack()
                                .map { it.videoId }
                                .toMutableSet()
                                .subtract(tracks.toMutableSet())
                        val newTrackList = list.filter { newTrack.contains(it.first.id) }
                        Logger.w(TAG, "updateListTrackSynced: newTrackList ${newTrackList.map { it.first.title }}")
                        newTrackList.forEach { new ->
                            localDataSource.insertSong(new.first.toTrack().toSongEntity())
                            Logger.i(TAG, "insertSong: ${new.first.toTrack().toSongEntity()}")
                            localDataSource.insertPairSongLocalPlaylist(
                                PairSongLocalPlaylist(
                                    playlistId = id,
                                    songId = new.first.id,
                                    position = currentTracks.size,
                                    inPlaylist = now(),
                                ),
                            )
                            localDataSource.insertSetVideoId(
                                SetVideoIdEntity(
                                    videoId = new.first.id,
                                    setVideoId = new.second,
                                    youtubePlaylistId = ytId,
                                ),
                            )
                            currentTracks.add(new.first.id)
                        }
                        localDataSource.updateLocalPlaylistTracks(currentTracks, id).let {
                            emit(true)
                        }
                    }.onFailure { e ->
                        Logger.e(TAG, "updateListTrackSynced: onFailure ${e.message}")
                        e.printStackTrace()
                        emit(false)
                    }
            }
            emit(false)
        }

    // Update
    override fun addTrackToLocalPlaylist(
        id: Long,
        song: SongEntity,
        successMessage: String,
        updatedYtMessage: String,
        errorMessage: String,
    ): Flow<LocalResource<String>> =
        flow {
            emit(LocalResource.Loading())
            val checkSong = localDataSource.getSong(song.videoId)
            if (checkSong == null) {
                localDataSource.insertSong(song)
            }
            val localPlaylist = localDataSource.getLocalPlaylist(id) ?: return@flow
            val nextPosition = localPlaylist.tracks?.size ?: 0
            val nextPair =
                PairSongLocalPlaylist(
                    playlistId = id,
                    songId = song.videoId,
                    position = nextPosition,
                    inPlaylist = now(),
                )
            runBlocking {
                localDataSource.insertPairSongLocalPlaylist(nextPair)
                localDataSource.updateLocalPlaylistTracks(
                    localPlaylist.tracks?.plus(song.videoId) ?: mutableListOf(song.videoId),
                    id,
                )
            }
            // Emit success message
            // Add to YouTube playlist
            val ytId = localPlaylist.youtubePlaylistId
            if (ytId != null) {
                youTube
                    .addPlaylistItem(ytId, song.videoId)
                    .onSuccess {
                        val data = it.playlistEditResults
                        if (data.isNotEmpty()) {
                            for (d in data) {
                                localDataSource.insertSetVideoId(
                                    SetVideoIdEntity(
                                        videoId = d.playlistEditVideoAddedResultData.videoId,
                                        setVideoId = d.playlistEditVideoAddedResultData.setVideoId,
                                        youtubePlaylistId = ytId,
                                    ),
                                )
                            }
                            emit(LocalResource.Success(updatedYtMessage))
                        } else {
                            emit(LocalResource.Error<String>("$errorMessage: Empty playlistEditResults"))
                        }
                    }.onFailure {
                        emit(LocalResource.Error<String>("$errorMessage: ${it.message}"))
                    }
            } else {
                emit(LocalResource.Success(successMessage))
            }
        }.flowOn(Dispatchers.IO)

    override fun removeTrackFromLocalPlaylist(
        id: Long,
        song: SongEntity,
        successMessage: String,
        updatedYtMessage: String,
        errorMessage: String,
    ): Flow<LocalResource<String>> =
        flow {
            emit(LocalResource.Loading())
            val localPlaylist = localDataSource.getLocalPlaylist(id) ?: return@flow
            val ytPlaylistId = localPlaylist.youtubePlaylistId
            if (!ytPlaylistId.isNullOrBlank()) {
                val entry = findSetVideoId(song.videoId, ytPlaylistId)
                val setVideoId = entry?.setVideoId
                if (entry == null || setVideoId.isNullOrBlank()) {
                    emit(LocalResource.Error<String>("$errorMessage: SetVideoId is null"))
                    return@flow
                }
                youTube
                    .removeItemYouTubePlaylist(ytPlaylistId, song.videoId, setVideoId)
                    .onSuccess {
                        val nextTracks = localPlaylist.tracks?.toMutableList() ?: mutableListOf()
                        nextTracks.remove(song.videoId)
                        localDataSource.updateLocalPlaylistTracks(nextTracks, id)
                        localDataSource.deletePairSongLocalPlaylist(id, song.videoId)
                        // Nothing else ever deletes from set_video_id: a row left behind for an
                        // entry YouTube no longer has would be sent again on the next lookup.
                        // A legacy "" row is kept, since it may hold another playlist's entry
                        // that the other playlist still falls back to.
                        if (entry.youtubePlaylistId.isNotEmpty()) {
                            localDataSource.deleteSetVideoId(entry.videoId, entry.youtubePlaylistId)
                        }
                        emit(LocalResource.Success(updatedYtMessage))
                    }.onFailure {
                        emit(LocalResource.Error<String>("$errorMessage: ${it.message}"))
                    }
            } else {
                val nextTracks = localPlaylist.tracks?.toMutableList() ?: mutableListOf()
                nextTracks.remove(song.videoId)
                localDataSource.updateLocalPlaylistTracks(nextTracks, id)
                localDataSource.deletePairSongLocalPlaylist(id, song.videoId)
                emit(LocalResource.Success(successMessage))
            }
        }.flowOn(Dispatchers.IO)

    override fun removeTrackFromYouTubePlaylist(
        youtubePlaylistId: String,
        videoId: String,
        updatedYtMessage: String,
        errorMessage: String,
    ): Flow<LocalResource<String>> =
        flow {
            emit(LocalResource.Loading())
            if (youtubePlaylistId.isBlank() || videoId.isBlank()) {
                emit(LocalResource.Error<String>("$errorMessage: Invalid playlist or video ID"))
                return@flow
            }
            val barePlaylistId = youtubePlaylistId.removePrefix("VL")
            var entry = findSetVideoId(videoId, youtubePlaylistId)
            if (entry == null || entry.setVideoId.isNullOrBlank()) {
                getYouTubeSetVideoId(youtubePlaylistId).collect { }
                entry = findSetVideoId(videoId, youtubePlaylistId)
            }
            var setVideoId = entry?.setVideoId
            if (setVideoId.isNullOrBlank()) {
                val fetchedPair = youTube
                    .getYouTubePlaylistFullTracksWithSetVideoId(youtubePlaylistId)
                    .getOrNull()
                    ?.firstOrNull { it.first.id == videoId && it.second.isNotBlank() }
                if (fetchedPair != null) {
                    setVideoId = fetchedPair.second
                    val fallbackEntry = SetVideoIdEntity(
                        videoId = videoId,
                        setVideoId = setVideoId,
                        youtubePlaylistId = barePlaylistId,
                    )
                    localDataSource.insertSetVideoId(fallbackEntry)
                    entry = fallbackEntry
                }
            }
            val resolvedEntry = entry
            if (resolvedEntry == null || setVideoId.isNullOrBlank()) {
                emit(LocalResource.Error<String>("$errorMessage: SetVideoId is null"))
                return@flow
            }
            youTube
                .removeItemYouTubePlaylist(youtubePlaylistId, videoId, setVideoId)
                .onSuccess {
                    if (resolvedEntry.youtubePlaylistId.isNotEmpty()) {
                        localDataSource.deleteSetVideoId(resolvedEntry.videoId, resolvedEntry.youtubePlaylistId)
                    }
                    emit(LocalResource.Success(updatedYtMessage))
                }.onFailure {
                    emit(LocalResource.Error<String>("$errorMessage: ${it.message}"))
                }
        }.flowOn(Dispatchers.IO)

    /**
     * The stored entry of [videoId] in the YouTube playlist [youtubePlaylistId], matched with and
     * without the "VL" browse prefix since both spellings are stored.
     *
     * Rows written before the playlist id was recorded carry "". Such a row is used only when no row
     * names this playlist; it is the row every lookup returned first before, so old data with nothing
     * better resolves exactly as it used to.
     */
    private suspend fun findSetVideoId(
        videoId: String,
        youtubePlaylistId: String,
    ): SetVideoIdEntity? {
        val bareId = youtubePlaylistId.removePrefix("VL")
        return localDataSource.getSetVideoId(videoId, listOf(bareId, "VL$bareId"))
            ?: localDataSource.getSetVideoId(videoId, listOf(""))
    }

    override fun getSuggestionsTrackForPlaylist(id: Long): Flow<LocalResource<Pair<String?, List<Track>>>> =
        flow {
            val localPlaylist = localDataSource.getLocalPlaylist(id) ?: return@flow
            val ytPlaylistId = localPlaylist.youtubePlaylistId ?: return@flow

            youTube
                .getSuggestionsTrackForPlaylist(ytPlaylistId)
                .onSuccess { data ->
                    val listSongItem = data?.second?.map { it.toTrack() }
                    if (data != null && !listSongItem.isNullOrEmpty()) {
                        emit(
                            LocalResource.Success(
                                Pair(
                                    data.first,
                                    listSongItem,
                                ),
                            ),
                        )
                    } else {
                        emit(LocalResource.Error("List suggestions is null"))
                    }
                }.onFailure { e ->
                    e.printStackTrace()
                    emit(LocalResource.Error(e.message ?: "Error"))
                }
        }

    override fun reloadSuggestionPlaylist(reloadParams: String): Flow<LocalResource<Pair<String?, List<Track>>>> =
        flow {
            runCatching {
                emit(LocalResource.Loading())
                youTube
                    .customQuery(browseId = "", continuation = reloadParams, setLogin = true)
                    .onSuccess { values ->
                        val data = values.continuationContents?.musicShelfContinuation?.contents
                        val dataResult:
                            ArrayList<SearchResponse.ContinuationContents.MusicShelfContinuation.Content> =
                            arrayListOf()
                        if (!data.isNullOrEmpty()) {
                            dataResult.addAll(data)
                        }
                        val reloadParamsNew =
                            values.continuationContents
                                ?.musicShelfContinuation
                                ?.continuations
                                ?.get(
                                    0,
                                )?.reloadContinuationData
                                ?.continuation
                        if (dataResult.isNotEmpty()) {
                            val listTrack: ArrayList<Track> = arrayListOf()
                            dataResult.forEach {
                                listTrack.add(
                                    (
                                        SearchPage.toYTItem(
                                            it.musicResponsiveListItemRenderer,
                                        ) as SongItem
                                    ).toTrack(),
                                )
                            }
                            emit(LocalResource.Success(Pair(reloadParamsNew, listTrack.toList())))
                        } else {
                            emit(LocalResource.Error("Empty data"))
                        }
                    }.onFailure { exception ->
                        exception.printStackTrace()
                        emit(LocalResource.Error(exception.message ?: "Error"))
                    }
            }
        }.flowOn(Dispatchers.IO)

    override fun getYouTubeSetVideoId(youtubePlaylistId: String): Flow<List<SetVideoIdEntity>> =
        flow {
            runCatching {
                var id = ""
                if (!youtubePlaylistId.startsWith("VL")) {
                    id += "VL$youtubePlaylistId"
                } else {
                    id += youtubePlaylistId
                }
                Logger.d("Repository", "playlist id: $id")
                youTube
                    .customQuery(browseId = id, setLogin = true)
                    .onSuccess { result ->
                        val listContent: ArrayList<SongItem> = arrayListOf()
                        val data: List<MusicShelfRenderer.Content>? =
                            result.contents
                                ?.singleColumnBrowseResultsRenderer
                                ?.tabs
                                ?.get(
                                    0,
                                )?.tabRenderer
                                ?.content
                                ?.sectionListRenderer
                                ?.contents
                                ?.get(
                                    0,
                                )?.musicPlaylistShelfRenderer
                                ?.contents
                        var continueParam =
                            result.getPlaylistContinuation()
                        var count = 0
                        Logger.d("Repository", "playlist data: ${listContent.size}")
                        Logger.d("Repository", "continueParam: $continueParam")
                        while (continueParam != null) {
                            youTube
                                .customQuery(
                                    browseId = "",
                                    continuation = continueParam,
                                    setLogin = true,
                                ).onSuccess { values ->
                                    Logger.d("getPlaylistData", "continue: $continueParam")
                                    Logger.d(
                                        "getPlaylistData",
                                        "values: ${values.onResponseReceivedActions}",
                                    )
                                    val dataMore: List<SongItem> =
                                        values.onResponseReceivedActions
                                            ?.firstOrNull()
                                            ?.appendContinuationItemsAction
                                            ?.continuationItems
                                            ?.apply {
                                                Logger.w("getPlaylistData", "dataMore: ${this.size}")
                                            }?.mapNotNull {
                                                NextPage.fromMusicResponsiveListItemRenderer(
                                                    it.musicResponsiveListItemRenderer ?: return@mapNotNull null,
                                                )
                                            } ?: emptyList()
                                    listContent.addAll(dataMore)
                                    continueParam =
                                        values.getPlaylistContinuation()
                                    count++
                                }.onFailure {
                                    Logger.e("Continue", "Error: ${it.message}")
                                    continueParam = null
                                    count++
                                }
                        }
                        Logger.d("Repository", "playlist final data: ${listContent.size}")
                        parseSetVideoId(youtubePlaylistId, data ?: emptyList()).let { playlist ->
                            playlist.forEach { item ->
                                localDataSource.insertSetVideoId(item)
                            }
                            listContent.forEach { item ->
                                localDataSource.insertSetVideoId(
                                    SetVideoIdEntity(
                                        videoId = item.id,
                                        setVideoId = item.setVideoId,
                                        youtubePlaylistId = youtubePlaylistId,
                                    ),
                                )
                            }
                            emit(playlist)
                        }
                    }.onFailure { e ->
                        e.printStackTrace()
                        emit(emptyList())
                    }
            }
        }.flowOn(Dispatchers.IO)

    override fun addYouTubePlaylistItem(
        youtubePlaylistId: String,
        videoId: String,
    ): Flow<LocalResource<String>> =
        flow {
            emit(LocalResource.Loading())
            youTube
                .addPlaylistItem(youtubePlaylistId.verifyYouTubePlaylistId(), videoId)
                .onSuccess {
                    if (it.playlistEditResults.isNotEmpty()) {
                        for (playlistEditResult in it.playlistEditResults) {
                            localDataSource.insertSetVideoId(
                                SetVideoIdEntity(
                                    videoId = playlistEditResult.playlistEditVideoAddedResultData.videoId,
                                    setVideoId = playlistEditResult.playlistEditVideoAddedResultData.setVideoId,
                                    youtubePlaylistId = youtubePlaylistId.removePrefix("VL"),
                                ),
                            )
                        }
                        emit(LocalResource.Success("Added to playlist"))
                    } else {
                        emit(LocalResource.Error("FAILED"))
                    }
                }.onFailure {
                    emit(LocalResource.Error("FAILED"))
                }
        }.flowOn(Dispatchers.IO)

    override suspend fun insertPairSongLocalPlaylist(pairSongLocalPlaylist: PairSongLocalPlaylist) =
        withContext(Dispatchers.IO) {
            localDataSource.insertPairSongLocalPlaylist(pairSongLocalPlaylist)
        }

    override fun getPlaylistPairSongByListPosition(
        playlistId: Long,
        listPosition: List<Int>,
    ): Flow<List<PairSongLocalPlaylist>?> =
        flow {
            emit(localDataSource.getPlaylistPairSongByListPosition(playlistId, listPosition))
        }.flowOn(Dispatchers.IO)

    override fun getPlaylistPairSongByOffset(
        playlistId: Long,
        offset: Int,
        filterState: FilterState,
    ): Flow<List<PairSongLocalPlaylist>?> =
        flow {
            emit(localDataSource.getPlaylistPairSongByOffset(playlistId, offset, filterState))
        }.flowOn(Dispatchers.IO)

    override fun getPlaylistPairSongByTime(
        playlistId: Long,
        filterState: FilterState,
        localDateTime: LocalDateTime,
    ): Flow<List<PairSongLocalPlaylist>?> =
        flow {
            emit(
                localDataSource.getPlaylistPairSongByTime(
                    playlistId,
                    filterState,
                    localDateTime,
                ),
            )
        }.flowOn(Dispatchers.IO)

    override fun getPlaylistPairOfSong(
        playlistId: Long,
        videoId: String,
    ): Flow<PairSongLocalPlaylist?> =
        flow {
            emit(
                localDataSource.getPlaylistPairOfSong(
                    videoId,
                    playlistId,
                ),
            )
        }.flowOn(Dispatchers.IO)

    override fun changePositionOfSongInPlaylist(
        playlistId: Long,
        videoId: String,
        newPosition: Int,
    ): Flow<String> =
        flow {
            localDataSource.editPositionOfSongInPlaylist(
                playlistId,
                videoId,
                newPosition,
            )
            delay(100)
            emit("Position updated")
        }.flowOn(Dispatchers.IO)

    /**
     * Move a song within a synced playlist.
     * 1. Resolve setVideoIds for the moved item and its new successor from the local DB
     * 2. Call YouTube API (ACTION_MOVE_VIDEO_BEFORE) to reorder on YouTube
     * 3. Update local DB positions (shift items between from/to, then place the moved item)
     */
    override fun moveItemInSyncedPlaylist(
        playlistId: Long,
        fromIndex: Int,
        toIndex: Int,
    ): Flow<LocalResource<String>> =
        flow<LocalResource<String>> {
            if (fromIndex == toIndex) {
                emit(LocalResource.Success("No change"))
                return@flow
            }
            emit(LocalResource.Loading())

            val localPlaylist = localDataSource.getLocalPlaylist(playlistId) ?: run {
                emit(LocalResource.Error("Playlist not found"))
                return@flow
            }
            val ytPlaylistId = localPlaylist.youtubePlaylistId ?: run {
                emit(LocalResource.Error("Playlist is not synced with YouTube"))
                return@flow
            }

            // Get all pairs ordered by position to resolve indexes
            val allPairs = localDataSource.getAllPlaylistPairSongByPosition(playlistId)
            if (fromIndex >= allPairs.size || toIndex >= allPairs.size) {
                emit(LocalResource.Error("Index out of bounds"))
                return@flow
            }

            val movedPair = allPairs[fromIndex]
            val movedVideoId = movedPair.songId

            // Resolve setVideoId of the moved item
            val movedSetVideoIdEntity = findSetVideoId(movedVideoId, ytPlaylistId)
            val movedSetVideoId = movedSetVideoIdEntity?.setVideoId ?: run {
                emit(LocalResource.Error("SetVideoId not found for moved item: $movedVideoId"))
                return@flow
            }

            // Resolve the successor (the item that should come AFTER the moved item)
            // If moving down (fromIndex < toIndex): successor is the item at toIndex + 1 (if exists)
            // If moving up (fromIndex > toIndex): successor is the item at toIndex
            val successorVideoId: String? = if (fromIndex < toIndex) {
                // Moving down: after removal, the successor is at toIndex + 1 in original list
                allPairs.getOrNull(toIndex + 1)?.songId // null: move to end
            } else {
                // Moving up: successor is the item currently at toIndex
                allPairs[toIndex].songId
            }
            // A successor that exists but has no setVideoId must not be sent as null: YouTube reads
            // a missing successor as "move to the end", so the song would land at the end on YouTube
            // while the app shows it where the user dropped it.
            val successorSetVideoId: String? =
                successorVideoId?.let { videoId ->
                    findSetVideoId(videoId, ytPlaylistId)?.setVideoId ?: run {
                        emit(LocalResource.Error("SetVideoId not found for successor item: $videoId"))
                        return@flow
                    }
                }

            // Step 1: Call YouTube API
            youTube
                .movePlaylistItem(
                    playlistId = ytPlaylistId,
                    setVideoId = movedSetVideoId,
                    movedSetVideoIdSuccessor = successorSetVideoId,
                ).onSuccess {
                    Logger.d(TAG, "moveItemInSyncedPlaylist: YouTube API success, status=$it")
                }.onFailure { e ->
                    Logger.e(TAG, "moveItemInSyncedPlaylist: YouTube API failed: ${e.message}")
                    emit(LocalResource.Error("Failed to reorder on YouTube: ${e.message}"))
                    return@flow
                }

            // Step 2: Update local DB positions — read, shift and place as one transaction. The API
            // call above stays outside it: a DB lock must never be held while waiting on the network.
            if (!localDataSource.moveSongInPlaylist(playlistId, fromIndex, toIndex)) {
                emit(LocalResource.Error("Index out of bounds"))
                return@flow
            }

            emit(LocalResource.Success("Position updated"))
        }.flowOn(Dispatchers.IO)

    /**
     * Move a song within an unsynced local playlist.
     * Same position bookkeeping as [moveItemInSyncedPlaylist], without the YouTube API call:
     * shift the items between from/to by one, then place the moved item at the target position.
     */
    override fun reorderPlaylistTracks(
        playlistId: String,
        newTracks: List<Track>,
    ): Flow<LocalResource<String>> =
        flow<LocalResource<String>> {
            if (newTracks.size < 2) {
                emit(LocalResource.Success("Playlist reordered & synced with YouTube Music"))
                return@flow
            }
            emit(LocalResource.Loading())

            val cleanYtId = playlistId.removePrefix("VL")
            val allLocalPlaylists = localDataSource.getAllLocalPlaylists(limit = 1000, offset = 0)
            val matchedLocal =
                allLocalPlaylists.firstOrNull { lp ->
                    lp.id.toString() == playlistId ||
                        lp.youtubePlaylistId?.removePrefix("VL") == cleanYtId
                }

            val ytPlaylistId =
                matchedLocal?.youtubePlaylistId?.takeIf { it.isNotBlank() }
                    ?: if (cleanYtId.isNotBlank() && cleanYtId.all { it.isDigit().not() }) "VL$cleanYtId" else null

            var syncedAnyToYouTube = false

            if (!ytPlaylistId.isNullOrBlank()) {
                val bareYtId = ytPlaylistId.removePrefix("VL")
                val setVideoMap = mutableMapOf<String, String>()

                // Populate any missing setVideoIds from YouTube playlist tracks
                val needsFetch =
                    newTracks.any { track ->
                        track.videoId.isNotBlank() &&
                            findSetVideoId(track.videoId, bareYtId) == null
                    }
                if (needsFetch) {
                    youTube.getYouTubePlaylistFullTracksWithSetVideoId(ytPlaylistId).onSuccess { pairs ->
                        pairs.forEach { (songItem, setVideoId) ->
                            if (songItem.id.isNotBlank() && setVideoId.isNotBlank()) {
                                localDataSource.insertSetVideoId(
                                    SetVideoIdEntity(
                                        videoId = songItem.id,
                                        setVideoId = setVideoId,
                                    ),
                                )
                            }
                        }
                    }
                }

                for (track in newTracks) {
                    if (track.videoId.isNotBlank()) {
                        val svId = findSetVideoId(track.videoId, bareYtId)?.setVideoId
                        if (!svId.isNullOrBlank()) {
                            setVideoMap[track.videoId] = svId
                        }
                    }
                }

                // Compute minimal move sequence matching desired order
                val currentOrder = newTracks.mapNotNull { t ->
                    t.videoId.takeIf { it.isNotBlank() && setVideoMap.containsKey(it) }
                }.toMutableList()
                val desiredOrder = currentOrder.toList()

                if (currentOrder.size >= 2 && setVideoMap.size >= 2) {
                    // Build desired order from original pairs if available
                    val originalPairs =
                        matchedLocal?.let { localDataSource.getAllPlaylistPairSongByPosition(it.id) }
                            .orEmpty()
                    val desiredByVid =
                        newTracks.mapIndexedNotNull { index, track ->
                            if (track.videoId.isNotBlank() && setVideoMap.containsKey(track.videoId)) {
                                track.videoId to index
                            } else {
                                null
                            }
                        }.toMap()

                    val working =
                        if (originalPairs.isNotEmpty()) {
                            originalPairs.mapNotNull { pair ->
                                if (setVideoMap.containsKey(pair.songId)) pair.songId else null
                            }.toMutableList()
                        } else {
                            currentOrder
                        }

                    val targetSequence =
                        working.sortedBy { vid -> desiredByVid[vid] ?: Int.MAX_VALUE }

                    for (targetIdx in targetSequence.indices) {
                        val desiredVid = targetSequence[targetIdx]
                        val curIdx = working.indexOf(desiredVid)
                        if (curIdx != -1 && curIdx != targetIdx) {
                            val movedSetVideoId = setVideoMap[desiredVid]
                            val successorVid = working.getOrNull(targetIdx + 1)
                            val successorSetVideoId = successorVid?.let { setVideoMap[it] }
                            if (!movedSetVideoId.isNullOrBlank() && (successorVid == null || !successorSetVideoId.isNullOrBlank())) {
                                youTube
                                    .movePlaylistItem(
                                        playlistId = bareYtId,
                                        setVideoId = movedSetVideoId,
                                        movedSetVideoIdSuccessor = successorSetVideoId,
                                    ).onSuccess {
                                        syncedAnyToYouTube = true
                                        working.removeAt(curIdx)
                                        val insertAt = if (curIdx < targetIdx) targetIdx - 1 else targetIdx
                                        working.add(insertAt.coerceIn(0, working.size), desiredVid)
                                    }.onFailure { e ->
                                        Logger.e(TAG, "reorderPlaylistTracks move failed for $desiredVid: ${e.message}")
                                    }
                            }
                        }
                    }
                }
            }

            if (matchedLocal != null) {
                newTracks.forEachIndexed { index, track ->
                    if (track.videoId.isNotBlank()) {
                        localDataSource.insertPairSongLocalPlaylist(
                            com.oblivion.nocturne.domain.data.entities.PairSongLocalPlaylist(
                                playlistId = matchedLocal.id,
                                songId = track.videoId,
                                position = index,
                                inPlaylist = com.oblivion.nocturne.domain.extension.now(),
                            ),
                        )
                    }
                }
            }

            if (syncedAnyToYouTube) {
                emit(LocalResource.Success("Playlist reordered & synced with YouTube Music"))
            } else {
                emit(LocalResource.Success("Playlist reordering saved"))
            }
        }.flowOn(Dispatchers.IO)

    override fun moveItemInLocalPlaylist(
        playlistId: Long,
        fromIndex: Int,
        toIndex: Int,
    ): Flow<LocalResource<String>> =
        flow<LocalResource<String>> {
            if (fromIndex == toIndex) {
                emit(LocalResource.Success("No change"))
                return@flow
            }
            emit(LocalResource.Loading())

            if (!localDataSource.moveSongInPlaylist(playlistId, fromIndex, toIndex)) {
                emit(LocalResource.Error("Index out of bounds"))
                return@flow
            }

            emit(LocalResource.Success("Position updated"))
        }.flowOn(Dispatchers.IO)
}