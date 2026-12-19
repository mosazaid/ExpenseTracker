package com.mousa.mizani.presentation.feature.gamification

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.domain.gamification.Badge
import kotlin.random.Random

private const val CELEBRATION_MILLIS = 2_200
private const val PIECES = 60

private data class Piece(val x: Float, val delay: Float, val speed: Float, val drift: Float, val color: Color, val size: Float)

/**
 * A short burst of falling confetti and one vibration (B6); then it calls [onDone].
 * Shows the newly earned badges, if any. It never blocks touches for long.
 */
@Composable
fun CelebrationOverlay(newBadges: Set<Badge>, onDone: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, Color(0xFFF59E0B), Color(0xFF10B981))
    val pieces = remember {
        List(PIECES) {
            Piece(
                x = Random.nextFloat(),
                delay = Random.nextFloat() * 0.3f,
                speed = 0.7f + Random.nextFloat() * 0.6f,
                drift = (Random.nextFloat() - 0.5f) * 0.2f,
                color = colors[it % colors.size],
                size = 6f + Random.nextFloat() * 8f
            )
        }
    }
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        progress.animateTo(1f, tween(CELEBRATION_MILLIS, easing = LinearEasing))
        onDone()
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            pieces.forEach { piece ->
                val t = ((progress.value - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f) * piece.speed
                if (t <= 0f) return@forEach
                val x = (piece.x + piece.drift * t) * size.width
                val y = t * size.height
                drawCircle(piece.color.copy(alpha = 1f - progress.value * 0.6f), radius = piece.size, center = Offset(x, y))
            }
        }
        if (newBadges.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(newBadges.joinToString(" ") { it.text().emoji }, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        stringResource(R.string.game_new_badge),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    newBadges.forEach { badge ->
                        Text(stringResource(badge.text().title), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
