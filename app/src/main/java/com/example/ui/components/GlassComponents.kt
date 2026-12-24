package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.UrlValidator
import com.example.service.AssistantRunStatus
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassFill
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MindTapAmbientBackground(
    isRunning: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glowAlpha by animateColorAsState(
        targetValue = if (isRunning) Color(0x45E50914) else Color(0x28E50914),
        animationSpec = tween(400),
        label = "ambientGlow"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowAlpha, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.maxDimension * 0.55f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.14f),
                radius = size.maxDimension * 0.55f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x168F000A), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.85f),
                    radius = size.maxDimension * 0.45f
                ),
                center = Offset(size.width * 0.15f, size.height * 0.85f),
                radius = size.maxDimension * 0.45f
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderColor = if (highlighted) CrimsonBright.copy(alpha = 0.55f) else GlassBorder
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = GlassFill,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(borderColor, borderColor.copy(alpha = 0.18f))
            )
        ),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp),
            content = content
        )
    }
}

@Composable
fun StatusBadge(status: AssistantRunStatus, modifier: Modifier = Modifier) {
    val (label, dotColor, bgColor) = when (status) {
        AssistantRunStatus.RUNNING -> Triple(stringResource(R.string.status_running), StatusSuccess, StatusSuccessBg)
        AssistantRunStatus.PAUSED -> Triple(stringResource(R.string.status_paused), StatusWarning, StatusWarningBg)
        AssistantRunStatus.READY -> Triple(stringResource(R.string.status_ready), StatusInfo, StatusInfoBg)
        AssistantRunStatus.IDLE -> Triple(stringResource(R.string.status_idle), TextSecondary, Color.White.copy(alpha = 0.08f))
        AssistantRunStatus.PERMISSION_REQUIRED -> Triple(stringResource(R.string.status_permission_needed), StatusDanger, Color(0x28FF4757))
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50.dp))
            .background(bgColor)
            .border(1.dp, dotColor.copy(alpha = 0.45f), RoundedCornerShape(50.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = dotColor
        )
    }
}

@Composable
fun PulseTapOrb(
    tapCount: Int,
    status: AssistantRunStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = status == AssistantRunStatus.RUNNING
    val infinite = rememberInfiniteTransition(label = "pulse")
    val ringScale by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringScale"
    )
    val accentColor by animateColorAsState(
        targetValue = when (status) {
            AssistantRunStatus.RUNNING -> CrimsonBright
            AssistantRunStatus.PAUSED -> StatusWarning
            AssistantRunStatus.READY -> CrimsonPrimary
            AssistantRunStatus.IDLE -> Color(0xFF4A5068)
            AssistantRunStatus.PERMISSION_REQUIRED -> StatusDanger
        },
        label = "orbAccent"
    )

    Box(
        modifier = modifier
            .size(196.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("hero_pulse_orb"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val activeScale = if (isRunning) ringScale else 0.94f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.35f), Color.Transparent)
                ),
                radius = radius * activeScale
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = radius * 0.88f,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1D1F2E), Color(0xFF0E1019))
                ),
                radius = radius * 0.72f
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.75f),
                radius = radius * 0.72f,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = tapCount.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "ضغطة مسجّلة",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(4.dp))
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = "تشغيل أو إيقاف مؤقت",
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun ServerNotConfiguredBanner(modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, highlighted = false) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusWarningBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = StatusWarning,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.server_not_configured_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = StatusWarning
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.server_not_configured_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun EmergencyStopButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("emergency_stop_button"),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CrimsonDeep,
            contentColor = TextPrimary,
            disabledContainerColor = Color.White.copy(alpha = 0.06f),
            disabledContentColor = TextMuted
        ),
        border = BorderStroke(
            1.dp,
            if (enabled) CrimsonBright else GlassBorder
        )
    ) {
        Icon(
            imageVector = Icons.Rounded.Stop,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.action_emergency_stop),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun AccessibilityDisclosureDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141722),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = CrimsonBright,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.disclosure_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = stringResource(R.string.disclosure_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.testTag("disclosure_accept_button")
            ) {
                Text(stringResource(R.string.disclosure_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.disclosure_cancel), color = TextSecondary)
            }
        }
    )
}

@Composable
fun EmptyStatePanel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CrimsonGlow),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CrimsonBright,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onAction,
                    border = BorderStroke(1.dp, CrimsonBright.copy(alpha = 0.6f))
                ) {
                    Text(actionLabel, color = TextPrimary)
                }
            }
        }
    }
}

fun openSafeExternalUrl(context: Context, rawUrl: String?) {
    if (!UrlValidator.isSafeHttpsUrl(rawUrl)) {
        Toast.makeText(context, context.getString(R.string.error_invalid_url), Toast.LENGTH_LONG).show()
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl!!.trim())).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "لا يوجد متصفح متاح لفتح الرابط.", Toast.LENGTH_SHORT).show()
    }
}
