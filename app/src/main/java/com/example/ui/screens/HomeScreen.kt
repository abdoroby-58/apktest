package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.tap.SpeedPreset
import com.example.core.tap.TapSafetyLimits
import com.example.data.local.AssistantSettings
import com.example.data.local.LocalUserEntity
import com.example.service.AccessibilityHelper
import com.example.service.AssistantLiveState
import com.example.service.AssistantRunStatus
import com.example.ui.components.EmergencyStopButton
import com.example.ui.components.GlassCard
import com.example.ui.components.PulseTapOrb
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBg
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.LocalBannerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    liveState: AssistantLiveState,
    settings: AssistantSettings,
    accessibilityEnabled: Boolean,
    todayTaps: Long,
    userProfile: LocalUserEntity?,
    banner: LocalBannerState,
    onManualTap: () -> Unit,
    onNavigateToAccount: () -> Unit,
    onSelectPreset: (SpeedPreset) -> Unit,
    onCustomIntervalChange: (Long) -> Unit,
    onToggleOverlay: () -> Unit,
    onStartOrPause: () -> Unit,
    onEmergencyStop: () -> Unit,
    onResetCounter: () -> Unit,
    onOpenDisclosure: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectiveStatus = when {
        !accessibilityEnabled && !liveState.serviceConnected -> AssistantRunStatus.PERMISSION_REQUIRED
        else -> liveState.status
    }
    val isRunning = effectiveStatus == AssistantRunStatus.RUNNING
    val canEmergencyStop = isRunning || effectiveStatus == AssistantRunStatus.PAUSED || liveState.overlayVisible
    val isPremium = userProfile?.hasActivePremium() == true
    val isBalanceExhausted = userProfile != null && !isPremium && userProfile.tapBalance <= 0L
    val dateFmt = remember { SimpleDateFormat("yyyy/MM/dd", Locale.US) }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero orb section
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF0E1018))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mind_tap_hero),
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.32f),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ObsidianBg.copy(alpha = 0.25f),
                                        ObsidianBg.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.app_tagline),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            StatusBadge(status = effectiveStatus)
                        }

                        Spacer(Modifier.height(18.dp))

                        PulseTapOrb(
                            tapCount = liveState.sessionTapCount,
                            status = effectiveStatus,
                            onClick = onManualTap
                        )

                        Spacer(Modifier.height(8.dp))

                        Button(
                            onClick = onManualTap,
                            enabled = !banner.isManualTapBusy && !isBalanceExhausted,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonPrimary.copy(alpha = 0.85f),
                                contentColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("manual_tap_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("تكبيسة يدوية (+1)", style = MaterialTheme.typography.labelLarge)
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniStatItem(
                                label = "ضغطات اليوم",
                                value = todayTaps.toString()
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(GlassBorder)
                            )
                            MiniStatItem(
                                label = "المعدل الحالي",
                                value = "${TapSafetyLimits.formatTapsPerSecond(settings.activeIntervalMs)} / ث"
                            )
                            IconButton(
                                onClick = onResetCounter,
                                modifier = Modifier.testTag("reset_counter_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.action_reset_counter),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onStartOrPause,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("start_pause_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRunning) StatusWarning else CrimsonPrimary,
                                    contentColor = if (isRunning) ObsidianBg else TextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isRunning) stringResource(R.string.action_pause_tapping)
                                    else stringResource(R.string.action_start_tapping),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = onToggleOverlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("toggle_overlay_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (liveState.overlayVisible) CrimsonBright else GlassBorder
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = if (liveState.overlayVisible) CrimsonBright else TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (liveState.overlayVisible) stringResource(R.string.action_hide_overlay)
                                    else stringResource(R.string.action_show_overlay),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        EmergencyStopButton(
                            enabled = canEmergencyStop,
                            onClick = onEmergencyStop
                        )

                        val errorText = banner.errorMessage ?: liveState.lastErrorMessage
                        AnimatedVisibility(
                            visible = !errorText.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Text(
                                text = errorText.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusDanger,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                    }
                }
            }

            // Local Room balance / Premium card
            item {
                GlassCard(highlighted = isPremium || isBalanceExhausted) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isPremium) PremiumGoldBg else CrimsonPrimary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPremium) Icons.Rounded.WorkspacePremium else Icons.Rounded.CardGiftcard,
                                    contentDescription = null,
                                    tint = if (isPremium) PremiumGold else CrimsonBright,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = when {
                                        isPremium -> "اشتراك Premium نشط محلياً"
                                        userProfile == null -> "جاري تهيئة الملف المحلي..."
                                        else -> "رصيد التكبيسات المحلي"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isPremium) PremiumGold else TextPrimary
                                )
                                val subtitle = when {
                                    isPremium -> {
                                        val exp = userProfile?.subscriptionExpiresAtMs?.let { dateFmt.format(Date(it)) }.orEmpty()
                                        "استخدام غير محدود حتى $exp"
                                    }
                                    userProfile == null -> "يعمل بدون إنترنت عبر قاعدة Room المحلية."
                                    isBalanceExhausted -> "نفد رصيدك المجاني. اطلب اشتراك Premium للمتابعة."
                                    else -> "المتبقي: ${userProfile.tapBalance} • الإجمالي المستخدم: ${userProfile.totalTapsUsed}"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isBalanceExhausted) StatusDanger else TextSecondary
                                )
                            }
                        }

                        if (!isPremium) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isBalanceExhausted) Color(0x28FF4757) else Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = userProfile?.tapBalance?.toString() ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isBalanceExhausted) StatusDanger else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (isBalanceExhausted) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onNavigateToAccount,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("upgrade_from_balance_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("طلب اشتراك Premium", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Setup checklist card
            item {
                GlassCard(highlighted = !accessibilityEnabled || !settings.disclosureAccepted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = CrimsonBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "متطلبات التشغيل الآمن",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SetupChecklistRow(
                        done = settings.disclosureAccepted,
                        title = "الموافقة على إفصاح الشفافية والسياسات",
                        actionLabel = if (settings.disclosureAccepted) "عرض" else "مراجعة",
                        onClick = onOpenDisclosure,
                        testTag = "checklist_disclosure_row"
                    )
                    Spacer(Modifier.height(8.dp))
                    SetupChecklistRow(
                        done = accessibilityEnabled || liveState.serviceConnected,
                        title = "تفعيل خدمة إمكانية الوصول (Accessibility)",
                        actionLabel = if (accessibilityEnabled) "مفعّلة" else "تفعيل",
                        onClick = { AccessibilityHelper.openAccessibilitySettings(context) },
                        testTag = "checklist_accessibility_row"
                    )
                }
            }

            // Speed control card
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = CrimsonBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.speed_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpeedPreset.entries.forEach { preset ->
                            val selected = settings.speedPreset == preset
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable { onSelectPreset(preset) }
                                    .testTag("speed_preset_${preset.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) CrimsonPrimary.copy(alpha = 0.24f)
                                else Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) CrimsonBright else GlassBorder
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = preset.labelAr,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) TextPrimary else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.speed_interval_label, settings.activeIntervalMs),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(
                                R.string.speed_rate_label,
                                TapSafetyLimits.formatTapsPerSecond(settings.activeIntervalMs)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = CrimsonBright
                        )
                    }

                    Slider(
                        value = settings.activeIntervalMs.toFloat(),
                        onValueChange = { onCustomIntervalChange(it.toLong()) },
                        valueRange = TapSafetyLimits.MIN_INTERVAL_MS.toFloat()..TapSafetyLimits.MAX_INTERVAL_MS.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = CrimsonBright,
                            activeTrackColor = CrimsonPrimary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.testTag("custom_speed_slider")
                    )

                    Text(
                        text = stringResource(R.string.speed_bounds_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            // Offline privacy & compliance note
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تطبيق محلي مستقل 100% (Offline)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "يعمل التطبيق بالكامل دون إنترنت ودون Firebase أو خدمات سحابية. تُحفظ بياناتك ورصيدك وسجلك على جهازك فقط.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}

@Composable
private fun SetupChecklistRow(
    done: Boolean,
    title: String,
    actionLabel: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) StatusSuccess else StatusWarning,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (done) StatusSuccess.copy(alpha = 0.16f) else CrimsonPrimary.copy(alpha = 0.22f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (done) StatusSuccess else CrimsonBright
            )
        }
    }
}
