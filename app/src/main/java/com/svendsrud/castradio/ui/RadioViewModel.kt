package com.svendsrud.castradio.ui

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import com.svendsrud.castradio.R
import com.svendsrud.castradio.cast.CastPlayerState
import com.svendsrud.castradio.cast.CastSessionController
import com.svendsrud.castradio.cast.CastSessionListener
import com.svendsrud.castradio.model.RadioStation
import com.svendsrud.castradio.model.StationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class RadioUiState(
    val stations: ImmutableList<RadioStation> = persistentListOf(),
    val activeStation: RadioStation? = null,
    val isBuffering: Boolean = false,
    val castAvailable: Boolean = true,
    @StringRes val messageRes: Int? = null,
    val devicePickerRequested: Boolean = false
)

@HiltViewModel
class RadioViewModel @Inject constructor(
    private val castSessionController: CastSessionController
) : ViewModel() {

    companion object {
        private const val PENDING_STATION_TIMEOUT_MS = 2 * 60 * 1000L
    }

    private val _uiState = MutableStateFlow(
        RadioUiState(
            stations = StationRepository.stations,
            castAvailable = castSessionController.isAvailable,
            messageRes = if (!castSessionController.isAvailable) R.string.cast_unavailable else null
        )
    )
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()

    private var pendingStation: RadioStation? = null
    private var pendingStationSetAtMs = 0L

    private val listener = object : CastSessionListener {
        override fun onSessionStarted() {
            val station = pendingStation
            pendingStation = null
            // Only honor a pending pick if it's fresh — otherwise a cancelled device
            // picker followed by an unrelated later connection would replay a stale tap.
            if (station != null && SystemClock.elapsedRealtime() - pendingStationSetAtMs <= PENDING_STATION_TIMEOUT_MS) {
                loadStation(station)
            }
        }

        override fun onSessionResumed() {
            syncActiveStationFromSession()
        }

        override fun onSessionEnded() {
            _uiState.update { it.copy(activeStation = null, isBuffering = false) }
        }

        override fun onSessionStartFailed() {
            _uiState.update { it.copy(messageRes = R.string.cast_connect_failed) }
        }

        override fun onSessionResumeFailed() {
            _uiState.update { it.copy(messageRes = R.string.cast_connect_failed) }
        }

        override fun onPlayerStateChanged(state: CastPlayerState) {
            when (state) {
                CastPlayerState.BUFFERING -> setBuffering(true)
                CastPlayerState.PLAYING -> setBuffering(false)
                CastPlayerState.IDLE_ERROR -> _uiState.update {
                    it.copy(activeStation = null, isBuffering = false, messageRes = R.string.cast_playback_error)
                }
                CastPlayerState.IDLE -> {}
            }
        }
    }

    init {
        castSessionController.addListener(listener)
        // Re-sync i tilfelle en økt allerede var aktiv før ViewModel ble opprettet
        // (f.eks. app-prosessen ble gjenskapt mens Cast-økten levde videre).
        if (castSessionController.isSessionConnected()) {
            syncActiveStationFromSession()
        }
    }

    // Public override (Kotlin allows widening visibility here) so tests can verify
    // cleanup without depending on androidx.lifecycle.ViewModel's internal clear().
    public override fun onCleared() {
        castSessionController.removeListener(listener)
    }

    fun onStationSelected(station: RadioStation) {
        if (!castSessionController.isAvailable) {
            _uiState.update { it.copy(messageRes = R.string.cast_unavailable) }
            return
        }
        if (castSessionController.isSessionConnected()) {
            loadStation(station)
        } else {
            pendingStation = station
            pendingStationSetAtMs = SystemClock.elapsedRealtime()
            _uiState.update { it.copy(devicePickerRequested = true) }
        }
    }

    fun stopCasting() {
        castSessionController.endSession()
        _uiState.update { it.copy(activeStation = null, isBuffering = false) }
    }

    fun onMessageShown() {
        _uiState.update { it.copy(messageRes = null) }
    }

    fun onDevicePickerLaunched() {
        _uiState.update { it.copy(devicePickerRequested = false) }
    }

    private fun syncActiveStationFromSession() {
        val contentId = castSessionController.currentContentId() ?: return
        val station = StationRepository.stations.firstOrNull { it.streamUrl == contentId } ?: return
        _uiState.update {
            it.copy(
                activeStation = station,
                isBuffering = castSessionController.currentPlayerState() == CastPlayerState.BUFFERING
            )
        }
    }

    private fun loadStation(station: RadioStation) {
        castSessionController.loadMedia(station.streamUrl, station.contentType, station.name)
        _uiState.update { it.copy(activeStation = station, isBuffering = true) }
    }

    private fun setBuffering(buffering: Boolean) {
        _uiState.update { it.copy(isBuffering = buffering) }
    }
}
