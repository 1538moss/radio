package com.svendsrud.castradio.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.svendsrud.castradio.cast.FakeCastSessionController
import com.svendsrud.castradio.model.StationRepository
import com.svendsrud.castradio.ui.theme.CastRadioTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RadioScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun tappingAStationLoadsItOnAConnectedSession() {
        val controller = FakeCastSessionController(isAvailable = true).apply { sessionConnected = true }
        val viewModel = RadioViewModel(controller)
        val station = StationRepository.stations.first()

        composeTestRule.setContent {
            CastRadioTheme(dynamicColor = false) {
                RadioScreen(viewModel = viewModel)
            }
        }

        composeTestRule.onNodeWithText(station.name).performClick()

        composeTestRule.waitUntil(timeoutMillis = 2_000) {
            controller.loadedMedia.isNotEmpty()
        }
        assertEquals(station.streamUrl, controller.loadedMedia.first().first)
    }

    @Test
    fun castUnavailableMessageIsShownAsASnackbar() {
        val controller = FakeCastSessionController(isAvailable = false)
        val viewModel = RadioViewModel(controller)

        composeTestRule.setContent {
            CastRadioTheme(dynamicColor = false) {
                RadioScreen(viewModel = viewModel)
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 2_000) {
            composeTestRule
                .onAllNodesWithText("Cast er ikke tilgjengelig på denne enheten")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithText("Cast er ikke tilgjengelig på denne enheten").assertExists()
    }
}
