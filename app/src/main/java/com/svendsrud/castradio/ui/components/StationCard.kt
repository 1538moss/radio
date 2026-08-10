package com.svendsrud.castradio.ui.components

import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.svendsrud.castradio.R
import com.svendsrud.castradio.model.RadioStation
import com.svendsrud.castradio.ui.theme.LogoTile

private enum class StationStatus { Idle, Buffering, Casting }

@Composable
fun StationCard(
    station: RadioStation,
    isActive: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(station.accentColor)
    val shape = RoundedCornerShape(24.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "cardScale")

    // Subtle gradient på overflaten basert på stasjonens aksentfarge.
    val surfaceGradient = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    )
    val activeGradient = Brush.verticalGradient(
        colors = listOf(
            accent.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    )

    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        interactionSource = interactionSource,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isActive) 12.dp else 4.dp,
                shape = shape,
                ambientColor = if (isActive) accent else MaterialTheme.colorScheme.primary,
                spotColor = if (isActive) accent else MaterialTheme.colorScheme.primary
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isActive) activeGradient else surfaceGradient)
        ) {
            if (isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.22f),
                                    Color.Transparent
                                ),
                                center = Offset(0.5f, 0f)
                            )
                        )
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(LogoTile)
                ) {
                    Image(
                        painter = painterResource(station.logoRes),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                val status = when {
                    isActive && isBuffering -> StationStatus.Buffering
                    isActive -> StationStatus.Casting
                    else -> StationStatus.Idle
                }
                Crossfade(
                    targetState = status,
                    label = "stationStatus"
                ) { current ->
                    StationStatusBadge(current, accent)
                }
            }
        }
    }
}

@Composable
private fun StationStatusBadge(status: StationStatus, accent: Color) {
    val content = when (status) {
        StationStatus.Buffering -> StatusBadgeContent(
            backgroundColor = accent.copy(alpha = 0.12f),
            contentColor = accent,
            icon = { BufferingIndicator(accent) },
            label = stringResource(R.string.buffering_label)
        )
        StationStatus.Casting -> StatusBadgeContent(
            backgroundColor = accent.copy(alpha = 0.16f),
            contentColor = accent,
            icon = { PulsingDot(accent) },
            label = stringResource(R.string.casting_label)
        )
        StationStatus.Idle -> StatusBadgeContent(
            backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = { LiveDot(MaterialTheme.colorScheme.tertiary) },
            label = stringResource(R.string.live_label)
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(content.backgroundColor)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        content.icon()
        Spacer(Modifier.width(6.dp))
        Text(
            text = content.label,
            style = MaterialTheme.typography.labelMedium,
            color = content.contentColor
        )
    }
}

@Composable
private fun BufferingIndicator(color: Color) {
    CircularProgressIndicator(
        color = color,
        strokeWidth = 2.dp,
        modifier = Modifier.size(12.dp)
    )
}

@Composable
private fun LiveDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(color, CircleShape)
    )
}

@Composable
private fun PulsingDot(color: Color) {
    if (rememberReducedMotion()) {
        Box(
            Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "liveDot")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )
    Box(
        Modifier
            .size(8.dp)
            .graphicsLayer { alpha = dotAlpha }
            .background(color, CircleShape)
    )
}

@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
}

private data class StatusBadgeContent(
    val backgroundColor: Color,
    val contentColor: Color,
    val icon: @Composable () -> Unit,
    val label: String
)
