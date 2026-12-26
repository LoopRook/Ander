package com.metrolist.android.viewmodels

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.theme.extractThemeColor
import com.metrolist.android.utils.artworkUiVisible
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeStyle // MetroLoop: T39
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.SongCover // MetroLoop: T83
import com.metrolist.shared.utils.artworkColors
import com.metrolist.shared.utils.collectLatestWhileVisible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@UnstableApi
class PlaybackViewModel(
    application: Application,
    private val imageLoader: ImageLoader,
    val playerConnection: PlayerConnection,
) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "PlaybackViewModel"
    }

    private val initStartTime: Long = SystemClock.elapsedRealtime()

    init {
        Timber.tag(TAG).d("PlayerConnection ready elapsed=%dms", SystemClock.elapsedRealtime() - initStartTime)
    }

    val isPlaying: StateFlow<Boolean> = playerConnection.isPlaying
    val currentSong: StateFlow<SongItem?> = playerConnection.currentSong
    val currentPosition: StateFlow<Long> = playerConnection.currentPosition
    val duration: StateFlow<Long> = playerConnection.duration
    val progress: StateFlow<Float> = playerConnection.progress

    val canSkipPrevious: StateFlow<Boolean> = playerConnection.canSkipPrevious
    val canSkipNext: StateFlow<Boolean> = playerConnection.canSkipNext

    val repeatMode: StateFlow<Int> = playerConnection.repeatMode
    val shuffleModeEnabled: StateFlow<Boolean> = playerConnection.shuffleModeEnabled

    val playbackState: StateFlow<PlayerConnection.PlaybackState> = playerConnection.playbackState

    private val _seedColor = MutableStateFlow<Color?>(null)
    val seedColor: StateFlow<Color?> = _seedColor.asStateFlow()
    private var seedArtworkUrl: String? = null
    private val _homeCoverColor = MutableStateFlow<Color?>(null) // MetroLoop: T39
    val homeCoverColor: StateFlow<Color?> = _homeCoverColor.asStateFlow() // MetroLoop: T39
    private val _homeCover = MutableStateFlow<SongCover?>(null) // MetroLoop: T83 the same colour with the cover it came from
    val homeCover: StateFlow<SongCover?> = _homeCover.asStateFlow() // MetroLoop: T83
    private var homeCoverUrl: String? = null // MetroLoop: T39

    // MetroLoop: T90 true only where the app wears a home style's look (T133: any touch screen); elsewhere no cover is decoded for it.
    private val homeLookShown = MutableStateFlow(false)

    fun setHomeLookShown(shown: Boolean) {
        homeLookShown.value = shown
    }

    val hasMedia: StateFlow<Boolean> =
        currentSong
            .map { it != null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            combine(
                currentSong.map { it?.thumbnail }.distinctUntilChanged(),
                snapshotFlow { Settings.shared.materialYouEnabled && Settings.shared.dynamicTheme },
            ) { thumbnail, enabled -> thumbnail.takeIf { enabled } }
                .distinctUntilChanged()
                .collectLatestWhileVisible(artworkUiVisible(application)) { url ->
                    if (url != null) {
                        extractColor(url)
                    } else {
                        seedArtworkUrl = null
                        _seedColor.value = null
                    }
                }
        }
        // MetroLoop: T39: extract cover colour for the home styles while active, leaving seedColor untouched.
        viewModelScope.launch {
            combine(
                currentSong.map { it?.thumbnail }.distinctUntilChanged(),
                snapshotFlow { Settings.shared.metroLoopHomeStyle != HomeStyle.METROLIST },
                homeLookShown,
            ) { thumbnail, styleOn, shown -> thumbnail.takeIf { styleOn && shown } }
                .distinctUntilChanged()
                .collectLatestWhileVisible(artworkUiVisible(application)) { url ->
                    if (url != null) {
                        extractHomeCoverColor(url)
                    } else {
                        homeCoverUrl = null
                        _homeCoverColor.value = null
                        _homeCover.value = null // MetroLoop: T83
                    }
                }
        }
    }

    private suspend fun extractColor(url: String) {
        if (seedArtworkUrl == url) return
        try {
            val request =
                ImageRequest
                    .Builder(getApplication())
                    .artworkColors(url)
                    .allowHardware(false)
                    .build()
            val result = imageLoader.execute(request)
            _seedColor.value =
                if (result is SuccessResult) {
                    withContext(Dispatchers.Default) {
                        result.image.toBitmap().extractThemeColor()
                    }
                } else {
                    null
                }
            seedArtworkUrl = url.takeIf { result is SuccessResult }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            seedArtworkUrl = null
            _seedColor.value = null
        }
    }

    // MetroLoop: T39
    private suspend fun extractHomeCoverColor(url: String) {
        if (homeCoverUrl == url) return
        try {
            val request =
                ImageRequest
                    .Builder(getApplication())
                    .artworkColors(url)
                    .allowHardware(false)
                    .build()
            val result = imageLoader.execute(request)
            _homeCoverColor.value =
                if (result is SuccessResult) {
                    // MetroLoop: T90 the copy to a bitmap and the colour work both run off the main thread
                    withContext(Dispatchers.Default) { result.image.toBitmap().extractThemeColor() }
                } else {
                    null
                }
            homeCoverUrl = url.takeIf { result is SuccessResult }
            _homeCover.value = SongCover(url, _homeCoverColor.value) // MetroLoop: T83 null colour = finished with nothing
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            homeCoverUrl = null
            _homeCoverColor.value = null
            _homeCover.value = SongCover(url, null) // MetroLoop: T83 finished with nothing
        }
    }

    fun togglePlayPause() = playerConnection.togglePlayPause()

    fun seekTo(position: Long) = playerConnection.seekTo(position)

    fun skipToNext() = playerConnection.skipToNext()

    fun skipToPrevious() = playerConnection.skipToPrevious()

    fun setRepeatMode(mode: Int) = playerConnection.setRepeatMode(mode)

    fun toggleShuffle() = playerConnection.toggleShuffle()

    fun cycleRepeatMode() {
        val nextMode =
            when (repeatMode.value) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
                else -> Player.REPEAT_MODE_OFF
            }
        setRepeatMode(nextMode)
    }
}
