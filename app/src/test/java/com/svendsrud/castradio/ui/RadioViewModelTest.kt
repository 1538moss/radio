package com.svendsrud.castradio.ui

import android.os.SystemClock
import app.cash.turbine.test
import com.svendsrud.castradio.R
import com.svendsrud.castradio.cast.CastPlayerState
import com.svendsrud.castradio.cast.FakeCastSessionController
import com.svendsrud.castradio.model.StationRepository
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RadioViewModelTest {

    private val station = StationRepository.stations.first()
    private val otherStation = StationRepository.stations[1]

    @Before
    fun setUp() {
        mockkStatic(SystemClock::class)
        every { SystemClock.elapsedRealtime() } returns 0L
    }

    @After
    fun tearDown() {
        unmockkStatic(SystemClock::class)
    }

    @Test
    fun `initial state exposes stations and cast availability`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true)
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(StationRepository.stations, state.stations)
            assertTrue(state.castAvailable)
            assertNull(state.messageRes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial state shows message when cast is unavailable`() = runTest {
        val controller = FakeCastSessionController(isAvailable = false)
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.castAvailable)
            assertEquals(R.string.cast_unavailable, state.messageRes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `selecting a station on a connected session loads it immediately`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = true }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            val updated = awaitItem()
            assertEquals(station, updated.activeStation)
            assertTrue(updated.isBuffering)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(Triple(station.streamUrl, station.contentType, station.name)), controller.loadedMedia)
    }

    @Test
    fun `selecting a station without a connected session requests the device picker`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = false }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            val updated = awaitItem()
            assertTrue(updated.devicePickerRequested)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(controller.loadedMedia.isEmpty())
    }

    @Test
    fun `selecting a station when cast is unavailable shows a message instead`() = runTest {
        val controller = FakeCastSessionController(isAvailable = false)
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem() // initial state already carries cast_unavailable
            viewModel.onMessageShown()
            awaitItem() // messageRes cleared

            viewModel.onStationSelected(station)
            val updated = awaitItem()
            assertEquals(R.string.cast_unavailable, updated.messageRes)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(controller.loadedMedia.isEmpty())
    }

    @Test
    fun `pending station loads once the session starts within the timeout`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = false }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            awaitItem() // devicePickerRequested = true

            controller.emitSessionStarted()
            val loaded = awaitItem()
            assertEquals(station, loaded.activeStation)
            assertTrue(loaded.isBuffering)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(Triple(station.streamUrl, station.contentType, station.name)), controller.loadedMedia)
    }

    @Test
    fun `pending station is dropped once the timeout has elapsed`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = false }
        val viewModel = RadioViewModel(controller)
        viewModel.onStationSelected(station)

        every { SystemClock.elapsedRealtime() } returns (2 * 60 * 1000L + 1)
        controller.emitSessionStarted()

        assertTrue(controller.loadedMedia.isEmpty())
        assertNull(viewModel.uiState.value.activeStation)
    }

    @Test
    fun `player state changes update buffering`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = true }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            awaitItem() // isBuffering = true from loadStation

            controller.emitPlayerStateChanged(CastPlayerState.PLAYING)
            assertFalse(awaitItem().isBuffering)

            controller.emitPlayerStateChanged(CastPlayerState.BUFFERING)
            assertTrue(awaitItem().isBuffering)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `playback error clears the active station and shows a message`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = true }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            awaitItem()

            controller.emitPlayerStateChanged(CastPlayerState.IDLE_ERROR)
            val errored = awaitItem()
            assertNull(errored.activeStation)
            assertFalse(errored.isBuffering)
            assertEquals(R.string.cast_playback_error, errored.messageRes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `session ended clears the active station`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = true }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            awaitItem()

            controller.emitSessionEnded()
            val ended = awaitItem()
            assertNull(ended.activeStation)
            assertFalse(ended.isBuffering)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `session start and resume failures show a connect error`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true)
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            controller.emitSessionStartFailed()
            assertEquals(R.string.cast_connect_failed, awaitItem().messageRes)

            viewModel.onMessageShown()
            awaitItem()

            controller.emitSessionResumeFailed()
            assertEquals(R.string.cast_connect_failed, awaitItem().messageRes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `session resumed syncs the active station from the current content id`() = runTest {
        // sessionConnected starts false so init doesn't already sync this before the listener does.
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = false }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()

            controller.sessionConnected = true
            controller.contentId = otherStation.streamUrl
            controller.playerState = CastPlayerState.BUFFERING
            controller.emitSessionResumed()

            val resumed = awaitItem()
            assertEquals(otherStation, resumed.activeStation)
            assertTrue(resumed.isBuffering)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an already-connected session is synced on creation`() {
        val controller = FakeCastSessionController(isAvailable = true).apply {
            sessionConnected = true
            contentId = station.streamUrl
            playerState = CastPlayerState.PLAYING
        }
        val viewModel = RadioViewModel(controller)

        assertEquals(station, viewModel.uiState.value.activeStation)
        assertFalse(viewModel.uiState.value.isBuffering)
    }

    @Test
    fun `stopCasting ends the session and clears the active station`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = true }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            awaitItem()

            viewModel.stopCasting()
            val stopped = awaitItem()
            assertNull(stopped.activeStation)
            assertFalse(stopped.isBuffering)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(controller.endSessionCalled)
    }

    @Test
    fun `onDevicePickerLaunched clears the device picker request`() = runTest {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = false }
        val viewModel = RadioViewModel(controller)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onStationSelected(station)
            awaitItem()

            viewModel.onDevicePickerLaunched()
            assertFalse(awaitItem().devicePickerRequested)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `clearing the view model removes its listener from the controller`() {
        val controller = FakeCastSessionController(isAvailable = true)
        val viewModel = RadioViewModel(controller)

        assertTrue(controller.hasListener())
        viewModel.onCleared()
        assertFalse(controller.hasListener())
    }
}
