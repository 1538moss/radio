package com.svendsrud.castradio.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.svendsrud.castradio.BuildConfig
import com.svendsrud.castradio.R
import com.svendsrud.castradio.model.RadioStation
import com.svendsrud.castradio.model.StationRepository
import com.svendsrud.castradio.ui.components.NowPlayingBar
import com.svendsrud.castradio.ui.components.StationCard
import com.svendsrud.castradio.ui.theme.CastRadioTheme

@Composable
fun RadioScreen(viewModel: RadioViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RadioScreenContent(
        state = state,
        onStationClick = viewModel::onStationSelected,
        onStopCasting = viewModel::stopCasting,
        onMessageShown = viewModel::onMessageShown,
        onDevicePickerLaunched = viewModel::onDevicePickerLaunched
    )
}

@Composable
private fun RadioScreenContent(
    state: RadioUiState,
    onStationClick: (RadioStation) -> Unit,
    onStopCasting: () -> Unit,
    onMessageShown: () -> Unit,
    onDevicePickerLaunched: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var mediaRouteButton by remember { mutableStateOf<MediaRouteButton?>(null) }

    state.messageRes?.let { messageRes ->
        LaunchedEffect(messageRes) {
            snackbarHostState.showSnackbar(context.getString(messageRes))
            onMessageShown()
        }
    }

    if (state.devicePickerRequested) {
        LaunchedEffect(Unit) {
            mediaRouteButton?.performClick()
            onDevicePickerLaunched()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
        ),
        bottomBar = {
            AnimatedVisibility(
                visible = state.activeStation != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                var displayedStation by remember { mutableStateOf(state.activeStation) }
                if (state.activeStation != null) {
                    displayedStation = state.activeStation
                }
                displayedStation?.let { station ->
                    NowPlayingBar(
                        station = station,
                        isBuffering = state.isBuffering,
                        onStopCasting = onStopCasting
                    )
                }
            }
        }
    ) { innerPadding ->
        val useNavigationRail = LocalConfiguration.current.screenWidthDp >= 600

        if (useNavigationRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavigationRail {
                    NavigationRailItem(
                        selected = true,
                        onClick = {},
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_cast),
                                contentDescription = null
                            )
                        },
                        label = { Text(stringResource(R.string.app_name)) }
                    )
                }
                StationsColumn(
                    state = state,
                    onStationClick = onStationClick,
                    onButtonCreated = { mediaRouteButton = it },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            StationsColumn(
                state = state,
                onStationClick = onStationClick,
                onButtonCreated = { mediaRouteButton = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}

@Composable
private fun StationsColumn(
    state: RadioUiState,
    onStationClick: (RadioStation) -> Unit,
    onButtonCreated: (MediaRouteButton) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        RadioHeader(
            castAvailable = state.castAvailable,
            onButtonCreated = onButtonCreated
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(state.stations, key = { it.streamUrl }) { station ->
                StationCard(
                    station = station,
                    isActive = station == state.activeStation,
                    isBuffering = state.isBuffering,
                    onClick = { onStationClick(station) }
                )
            }
        }
    }
}

@Composable
private fun RadioHeader(
    castAvailable: Boolean,
    onButtonCreated: (MediaRouteButton) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Myk, diffus bakgrunnsglød øverst til venstre for dybde.
        val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        Box(
            modifier = Modifier
                .size(160.dp)
                .align(Alignment.TopStart)
                .offset(x = (-50).dp, y = (-60).dp)
                .blur(64.dp)
                .background(glowColor, CircleShape)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = stringResource(
                        R.string.app_version,
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (castAvailable && !LocalInspectionMode.current) {
                AndroidView(
                    factory = { viewContext ->
                        MediaRouteButton(viewContext).also { button ->
                            CastButtonFactory.setUpMediaRouteButton(viewContext, button)
                            onButtonCreated(button)
                        }
                    }
                )
            }
        }
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(showBackground = true)
@Composable
private fun RadioScreenPreview() {
    CastRadioTheme(dynamicColor = false) {
        RadioScreenContent(
            state = RadioUiState(
                stations = StationRepository.stations,
                activeStation = StationRepository.stations.first(),
                isBuffering = false
            ),
            onStationClick = {},
            onStopCasting = {},
            onMessageShown = {},
            onDevicePickerLaunched = {}
        )
    }
}
