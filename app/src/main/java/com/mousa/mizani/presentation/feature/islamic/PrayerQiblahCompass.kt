package com.mousa.mizani.presentation.feature.islamic

import android.hardware.SensorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.sensor.CompassReading
import com.mousa.mizani.presentation.theme.FinancePositive
import com.mousa.mizani.presentation.theme.withTabularNums
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// -------------------------------------------------------------
// Interactive Dynamic Qiblah Compass Card
// -------------------------------------------------------------
@Composable
internal fun QiblahCompassCard(
    compassReading: CompassReading,
    qiblahBearing: Float,
    relativeAngle: Float,
    isAligned: Boolean,
    onCalibrateClick: () -> Unit
) {
    val emeraldGreen = FinancePositive
    val goldAccent = Color(0xFFD4AF37)

    // Animated glow pulse when aligned
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val dialBorderColor by animateColorAsState(
        targetValue = if (isAligned) emeraldGreen else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        animationSpec = tween(300),
        label = "dialBorderColor"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (isAligned) 2.dp else 1.dp,
            color = if (isAligned) emeraldGreen.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with title and target bearing
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.qiblah_direction_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.islamic_prayer_qiblah_target, String.format(java.util.Locale.US, "%.1f", qiblahBearing)),
                        style = MaterialTheme.typography.bodySmall.withTabularNums(),
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                // Accuracy chip
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (compassReading.accuracy) {
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> emeraldGreen.copy(alpha = 0.12f)
                        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> goldAccent.copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                    },
                    modifier = Modifier.clickable { onCalibrateClick() }
                ) {
                    Text(
                        text = when (compassReading.accuracy) {
                            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> stringResource(R.string.islamic_prayer_accuracy_high)
                            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> stringResource(R.string.islamic_prayer_accuracy_medium)
                            else -> stringResource(R.string.islamic_prayer_accuracy_calibrate)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when (compassReading.accuracy) {
                            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> emeraldGreen
                            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> goldAccent
                            else -> MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Real-Time Compass Dial
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(240.dp)
                    .padding(8.dp)
            ) {
                // Outer glowing halo when aligned
                if (isAligned) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        emeraldGreen.copy(alpha = pulseAlpha * 0.4f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                // Canvas drawing the rotating compass dial and needles
                val onSurfaceColor = MaterialTheme.colorScheme.onSurface
                val outlineColor = MaterialTheme.colorScheme.outline
                val primaryColor = MaterialTheme.colorScheme.primary

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension / 2f - 14.dp.toPx()

                    // Background dial circle
                    drawCircle(
                        color = onSurfaceColor.copy(alpha = 0.04f),
                        radius = radius,
                        center = center
                    )

                    // Outer dial border
                    drawCircle(
                        color = dialBorderColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = if (isAligned) 3.5.dp.toPx() else 2.dp.toPx())
                    )

                    // Rotating Dial (rotates by -azimuth so True North stays North)
                    val dialRotation = -compassReading.azimuth
                    rotate(degrees = dialRotation, pivot = center) {
                        // Ticks around the dial (every 10° minor, 30° major)
                        for (degree in 0 until 360 step 10) {
                            val isMajor = degree % 30 == 0
                            val tickLength = if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                            val strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx()
                            val rad = Math.toRadians(degree.toDouble())

                            val startX = center.x + (radius - tickLength) * sin(rad).toFloat()
                            val startY = center.y - (radius - tickLength) * cos(rad).toFloat()
                            val endX = center.x + radius * sin(rad).toFloat()
                            val endY = center.y - radius * cos(rad).toFloat()

                            drawLine(
                                color = if (isMajor) outlineColor.copy(alpha = 0.8f) else outlineColor.copy(alpha = 0.35f),
                                start = Offset(startX, startY),
                                end = Offset(endX, endY),
                                strokeWidth = strokeWidth
                            )
                        }

                        // Cardinal Directions
                        // North (Red indicator)
                        drawLine(
                            color = Color(0xFFEF4444),
                            start = center,
                            end = Offset(center.x, center.y - radius + 12.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Qiblah Needle on the rotating dial pointing at target bearing
                        rotate(degrees = qiblahBearing, pivot = center) {
                            // Needle shaft
                            drawLine(
                                color = if (isAligned) emeraldGreen else goldAccent,
                                start = center,
                                end = Offset(center.x, center.y - radius + 14.dp.toPx()),
                                strokeWidth = 5.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Pointer arrowhead (pointing at Kaaba)
                            val headPath = Path().apply {
                                val topY = center.y - radius + 4.dp.toPx()
                                moveTo(center.x, topY)
                                lineTo(center.x - 7.dp.toPx(), topY + 14.dp.toPx())
                                lineTo(center.x + 7.dp.toPx(), topY + 14.dp.toPx())
                                close()
                            }
                            drawPath(
                                path = headPath,
                                color = if (isAligned) emeraldGreen else goldAccent
                            )
                        }
                    }

                    // Top Device Pointer (Fixed at 12 o'clock, showing phone heading)
                    val fixedPointerPath = Path().apply {
                        moveTo(center.x, 2.dp.toPx())
                        lineTo(center.x - 8.dp.toPx(), 16.dp.toPx())
                        lineTo(center.x + 8.dp.toPx(), 16.dp.toPx())
                        close()
                    }
                    drawPath(
                        path = fixedPointerPath,
                        color = if (isAligned) emeraldGreen else primaryColor
                    )

                    // Center Hub
                    drawCircle(
                        color = if (isAligned) emeraldGreen else onSurfaceColor,
                        radius = 8.dp.toPx(),
                        center = center
                    )
                    drawCircle(
                        color = goldAccent,
                        radius = 4.dp.toPx(),
                        center = center
                    )
                }

                // Center Kaaba Emblem
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { /* no-op center tap */ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mosque,
                        contentDescription = stringResource(R.string.islamic_prayer_kaaba_cd),
                        tint = if (isAligned) emeraldGreen else goldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Real-time Guidance Banner with Fixed Height
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isAligned) emeraldGreen.copy(alpha = 0.15f)
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isAligned) emeraldGreen.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isAligned) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = emeraldGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.qiblah_aligned),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = emeraldGreen
                            )
                        } else {
                            val turnAngle = abs(relativeAngle).roundToInt()
                            val isTurnRight = relativeAngle > 0
                            Icon(
                                imageVector = if (isTurnRight) Icons.AutoMirrored.Outlined.ArrowForward else Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isTurnRight) stringResource(R.string.qiblah_turn_right, turnAngle)
                                else stringResource(R.string.qiblah_turn_left, turnAngle),
                                style = MaterialTheme.typography.titleSmall.withTabularNums(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Calibration / Tilt Warning Area with Constant Height (CLS = 0) to prevent table jumping
            val isTilted = abs(compassReading.pitch) > 35f || abs(compassReading.roll) > 35f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isTilted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ScreenRotation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.qiblah_level_phone_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else if (compassReading.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable { onCalibrateClick() }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.qiblah_calibrate_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = emeraldGreen.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.compass_calibrated),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompassCalibrationDialog(
    accuracy: Int,
    isTilted: Boolean,
    declination: Float,
    onDismiss: () -> Unit
) {
    val isCalibrated = accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
    val infiniteTransition = rememberInfiniteTransition(label = "infinityWave")
    val waveOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveOffset"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Explore,
                contentDescription = null,
                tint = if (isCalibrated) FinancePositive else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.compass_calibrate_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Status Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when (accuracy) {
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> FinancePositive.copy(alpha = 0.15f)
                        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> Color(0xFFD4AF37).copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isCalibrated) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                            contentDescription = null,
                            tint = when (accuracy) {
                                SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> FinancePositive
                                SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> Color(0xFFD4AF37)
                                else -> MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when (accuracy) {
                                SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> stringResource(R.string.islamic_prayer_precision_high)
                                SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> stringResource(R.string.islamic_prayer_precision_good)
                                else -> stringResource(R.string.islamic_prayer_precision_low)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = when (accuracy) {
                                SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> FinancePositive
                                SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> Color(0xFFD4AF37)
                                else -> MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }

                // Animated Figure-8 (∞) gesture graphic
                Box(
                    modifier = Modifier
                        .size(180.dp, 100.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    val outlineColor = MaterialTheme.colorScheme.outlineVariant
                    val accentDotColor = if (isCalibrated) FinancePositive else Color(0xFFD4AF37)

                    Canvas(modifier = Modifier.size(140.dp, 70.dp)) {
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        val cy = h / 2f
                        val scaleX = w * 0.42f
                        val scaleY = h * 0.40f

                        // Draw Lemniscate of Bernoulli (Figure-8)
                        val numPoints = 120
                        val path = Path()
                        for (i in 0..numPoints) {
                            val t = (i.toFloat() / numPoints) * (2 * Math.PI)
                            val denom = 1 + sin(t) * sin(t)
                            val x = cx + (scaleX * cos(t) / denom).toFloat()
                            val y = cy + (scaleY * sin(t) * cos(t) / denom).toFloat()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }

                        drawPath(
                            path = path,
                            color = outlineColor.copy(alpha = 0.8f),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )

                        // Animated glowing dot travelling along the figure-8
                        val movingT = (waveOffset * 2 * Math.PI)
                        val movingDenom = 1 + sin(movingT) * sin(movingT)
                        val dotX = cx + (scaleX * cos(movingT) / movingDenom).toFloat()
                        val dotY = cy + (scaleY * sin(movingT) * cos(movingT) / movingDenom).toFloat()

                        drawCircle(
                            color = accentDotColor,
                            radius = 6.dp.toPx(),
                            center = Offset(dotX, dotY)
                        )
                    }
                }

                // Step-by-step guidance
                Text(
                    text = stringResource(R.string.compass_calibrate_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isTilted) {
                    Text(
                        text = "• " + stringResource(R.string.qiblah_level_phone_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (abs(declination) > 0.1f) {
                    Text(
                        text = stringResource(R.string.islamic_prayer_declination, String.format(java.util.Locale.US, "%+.1f", declination)),
                        style = MaterialTheme.typography.labelSmall.withTabularNums(),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.compass_calibrate_understood))
            }
        }
    )
}
