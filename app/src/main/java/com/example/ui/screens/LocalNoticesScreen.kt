package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DeveloperNoticeEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.openSafeExternalUrl
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LocalNoticesScreen(
    notices: List<DeveloperNoticeEntity>,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onMarkRead: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.notices_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
            }

            if (!hasNotificationPermission) {
                item {
                    GlassCard(highlighted = true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = CrimsonBright
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تفعيل إشعار حالة المساعد المحلي",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "يسمح بعرض إشعار التشغيل وزر الإيقاف الفوري في شريط الإشعارات.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onRequestNotificationPermission,
                            border = BorderStroke(1.dp, CrimsonBright.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("enable_notifications_button")
                        ) {
                            Text("تفعيل إذن الإشعارات", color = TextPrimary)
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "تنبيهات محلية فقط (بدون خادم)",
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusInfo
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "بعد إلغاء Firebase، لا يستقبل التطبيق إشعارات دفع عن بُعد (Push/FCM). يمكنك إضافة تنبيهات وملاحظات محلية من لوحة الإدارة المحلية داخل الحساب.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            if (notices.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.NotificationsNone,
                        title = stringResource(R.string.notices_empty_title),
                        body = "أضف تنبيهاً محلياً من لوحة الإدارة المحلية ليظهر هنا على هذا الجهاز."
                    )
                }
            } else {
                items(notices, key = { it.id }) { notice ->
                    GlassCard(
                        highlighted = !notice.isRead,
                        modifier = Modifier.clickable {
                            if (!notice.isRead) onMarkRead(notice.id)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (!notice.isRead) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(CrimsonBright)
                                    )
                                }
                                Text(
                                    text = notice.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = notice.createdAtIso.take(10),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = notice.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        if (!notice.externalUrl.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { openSafeExternalUrl(context, notice.externalUrl) },
                                border = BorderStroke(1.dp, CrimsonBright.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("open_notice_link_${notice.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = CrimsonBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.notices_open_link), color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
