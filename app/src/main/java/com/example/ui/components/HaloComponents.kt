package com.example.ui.components

import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ble.ConnectionState
import com.example.ble.ProtocolTier
import com.example.ui.theme.HaloAmberWarning
import com.example.ui.theme.HaloCoralHeart
import com.example.ui.theme.HaloMintSecondary
import com.example.ui.theme.HaloTealPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun formatTimestampShort(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "Never"
    val now = System.currentTimeMillis()
    return if (now - epochMillis < 60_000L) {
        "Just now"
    } else {
        DateUtils.getRelativeTimeSpanString(
            epochMillis,
            now,
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()
    }
}

fun formatTimestampExact(epochMillis: Long): String {
    val formatter = SimpleDateFormat("MMM d · HH:mm:ss", Locale.getDefault())
    return formatter.format(Date(epochMillis))
}

@Composable
fun HaloCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp,
    ) {
        content()
    }
}

@Composable
fun ConnectionStatusPill(
    connectionState: ConnectionState,
    modifier: Modifier = Modifier,
) {
    val (label, color, icon) = when (connectionState) {
        is ConnectionState.Connected -> Triple(
            "Connected",
            HaloMintSecondary,
            Icons.Rounded.BluetoothConnected,
        )
        is ConnectionState.Scanning -> Triple(
            "Scanning",
            HaloTealPrimary,
            Icons.Rounded.BluetoothSearching,
        )
        is ConnectionState.Connecting,
        is ConnectionState.DiscoveringServices,
        is ConnectionState.Reconnecting,
        -> Triple(
            when (connectionState) {
                is ConnectionState.Reconnecting -> "Reconnecting (${connectionState.attempt})"
                is ConnectionState.DiscoveringServices -> "Discovering"
                else -> "Connecting"
            },
            HaloAmberWarning,
            Icons.Rounded.BluetoothSearching,
        )
        is ConnectionState.Error -> Triple(
            "Error",
            HaloCoralHeart,
            Icons.Rounded.ErrorOutline,
        )
        is ConnectionState.Disconnected -> Triple(
            "Disconnected",
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.Bluetooth,
        )
    }

    val animatedTint by animateColorAsState(targetValue = color, label = "connTint")

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = animatedTint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, animatedTint.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = animatedTint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = animatedTint,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun ProtocolTierBadge(
    tier: ProtocolTier,
    modifier: Modifier = Modifier,
) {
    val (text, color, icon) = when (tier) {
        ProtocolTier.STANDARD_SIG -> Triple("Standard SIG", HaloMintSecondary, Icons.Rounded.VerifiedUser)
        ProtocolTier.COMMUNITY_UNVERIFIED -> Triple("Unverified Vendor", HaloAmberWarning, Icons.Rounded.WarningAmber)
        ProtocolTier.UNKNOWN_VENDOR -> Triple("Proprietary", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Outlined.Info)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.38f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}

@Composable
fun HaloRingGauge(
    progress: Float?,
    centerText: String,
    subLabel: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 96.dp,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 8.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            if (progress != null && progress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(accentColor.copy(alpha = 0.65f), accentColor),
                    ),
                    startAngle = 135f,
                    sweepAngle = (270f * progress.coerceIn(0f, 1f)),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun MinimalHaloDialCanvas(
    accentColor: Color,
    modifier: Modifier = Modifier,
    timeLabel: String = "10:09",
    dateLabel: String = "SUN 27",
) {
    val infinite = rememberInfiniteTransition(label = "haloRing")
    val pulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black)
            .border(2.dp, Color(0xFF1F2B2C), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.16f * pulse), Color.Transparent),
                    center = center,
                    radius = radius * 0.92f,
                ),
                radius = radius * 0.92f,
                center = center,
            )

            drawCircle(
                color = accentColor.copy(alpha = 0.85f * pulse),
                radius = radius * 0.78f,
                center = center,
                style = Stroke(width = 3.dp.toPx()),
            )

            for (i in 0 until 12) {
                val angle = (i * 30.0 - 90.0) * PI / 180.0
                val inner = radius * if (i % 3 == 0) 0.84f else 0.88f
                val outer = radius * 0.94f
                drawLine(
                    color = if (i % 3 == 0) accentColor else Color(0xFF3E5052),
                    start = Offset(
                        center.x + (inner * cos(angle)).toFloat(),
                        center.y + (inner * sin(angle)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (outer * cos(angle)).toFloat(),
                        center.y + (outer * sin(angle)).toFloat(),
                    ),
                    strokeWidth = if (i % 3 == 0) 2.5.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
            )
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
        }
    }
}

@Composable
fun CircularFaceArtwork(
    model: Any?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    previewResId: Int? = null,
) {
    val inspectionMode = LocalInspectionMode.current
    val previewPainter = if (inspectionMode && previewResId != null) {
        painterResource(previewResId)
    } else {
        null
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black)
            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun ActionBannerCard(
    icon: ImageVector,
    title: String,
    body: String,
    buttonLabel: String,
    onAction: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    testTag: String = "action_banner_button",
    modifier: Modifier = Modifier,
) {
    HaloCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = accentColor.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color(0xFF001F1A),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
            ) {
                Text(text = buttonLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun EmptyMetricPlaceholder(
    icon: ImageVector,
    title: String,
    reason: String,
    badgeText: String = "Awaiting watch protocol",
    modifier: Modifier = Modifier,
) {
    HaloCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            StatusBadge(
                text = badgeText,
                color = HaloAmberWarning,
                icon = Icons.Outlined.Info,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun BluetoothDisabledBanner(
    onEnableClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ActionBannerCard(
        icon = Icons.Outlined.BluetoothDisabled,
        title = "Bluetooth is Off",
        body = "Turn on Bluetooth to discover your NoiseFit Halo and read live standard GATT data.",
        buttonLabel = "Enable Bluetooth",
        onAction = onEnableClick,
        accentColor = HaloAmberWarning,
        testTag = "enable_bluetooth_button",
        modifier = modifier,
    )
}
