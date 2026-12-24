package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.LocalAppConfigEntity
import com.example.data.local.LocalUserEntity
import com.example.data.local.SubscriptionRequestEntity
import com.example.data.local.WalletLedgerEntity
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassBorder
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
fun AccountScreen(
    currentInstallId: String,
    userProfile: LocalUserEntity?,
    appConfig: LocalAppConfigEntity,
    walletLedger: List<WalletLedgerEntity>,
    subscriptionRequests: List<SubscriptionRequestEntity>,
    banner: LocalBannerState,
    onUpdateProfile: (String, String, String) -> Unit,
    onSubmitSubscriptionRequest: () -> Unit,
    onOpenLocalAdmin: () -> Unit,
    onOpenDisclosure: () -> Unit,
    onDismissMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("yyyy/MM/dd", Locale.US) }
    val isPremium = userProfile?.hasActivePremium() == true
    val hasPendingRequest = subscriptionRequests.any { it.status == "pending" }
    var showEditDialog by remember { mutableStateOf(false) }

    if (showEditDialog && userProfile != null) {
        EditLocalProfileDialog(
            user = userProfile,
            onSave = { name, phone, email ->
                showEditDialog = false
                onUpdateProfile(name, phone, email)
            },
            onDismiss = { showEditDialog = false }
        )
    }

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
                    text = "الحساب والاشتراك والإعدادات",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
            }

            if (!banner.infoMessage.isNullOrBlank() || !banner.errorMessage.isNullOrBlank()) {
                item {
                    val isError = !banner.errorMessage.isNullOrBlank()
                    GlassCard(highlighted = isError) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = banner.errorMessage ?: banner.infoMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isError) StatusDanger else StatusSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissMessages) {
                                Text("إغلاق", color = TextSecondary)
                            }
                        }
                    }
                }
            }

            // Local Profile Card
            item {
                GlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(CrimsonGlow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = CrimsonBright,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userProfile?.displayName ?: "مستخدم MIND TAP",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            val subInfo = listOfNotNull(
                                userProfile?.phone?.takeIf { it.isNotBlank() },
                                userProfile?.email?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (subInfo.isNotBlank()) {
                                Text(
                                    text = subInfo,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = "ملف محلي على هذا الجهاز فقط • ${currentInstallId.take(10)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonBright
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("edit_local_profile_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("تعديل الملف المحلي", color = TextPrimary)
                    }
                }
            }

            // Local Admin Panel Entry
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = CrimsonBright,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "لوحة الإدارة المحلية",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "محمية برمز PIN محلي لإدارة الرصيد والباقات وطلبات الاشتراك والتنبيهات على هذا الجهاز فقط.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onOpenLocalAdmin,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF232838)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_local_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = CrimsonBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("فتح لوحة الإدارة المحلية", color = TextPrimary)
                    }
                }
            }

            // Subscription & WhatsApp Request Card
            item {
                GlassCard(highlighted = isPremium) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = if (isPremium) PremiumGold else TextSecondary
                            )
                            Text(
                                text = stringResource(R.string.sub_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isPremium) PremiumGoldBg else Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isPremium) stringResource(R.string.sub_premium)
                                else stringResource(R.string.sub_free),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isPremium) PremiumGold else TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    val expiresText = userProfile?.subscriptionExpiresAtMs?.let { dateFmt.format(Date(it)) }
                    Text(
                        text = if (isPremium && expiresText != null) {
                            "اشتراك Premium نشط محلياً حتى $expiresText (استخدام غير محدود ضمن حدود السرعة الآمنة)."
                        } else {
                            "الرصيد المحلي الحالي: ${userProfile?.tapBalance ?: 0L} تكبيسة.\nخطة Premium: ${appConfig.monthlyPriceEgp} جنيه / ${appConfig.monthlyDurationDays} يوماً (قابلة للتعديل من لوحة الإدارة المحلية)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "لا توجد بوابة دفع أو خدمة Firebase. يُحفظ الطلب محلياً ويتاح التواصل عبر واتساب دون تفعيل تلقائي قبل التأكيد الفعلي.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.sub_expired_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )

                    if (!isPremium) {
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onSubmitSubscriptionRequest,
                            enabled = !banner.isSubmittingRequest && !hasPendingRequest,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("request_subscription_button")
                        ) {
                            if (banner.isSubmittingRequest) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = TextPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    hasPendingRequest -> "لديك طلب اشتراك قيد المراجعة محلياً"
                                    banner.isSubmittingRequest -> "جاري حفظ الطلب..."
                                    else -> "طلب الاشتراك (${appConfig.monthlyPriceEgp} جنيه / ${appConfig.monthlyDurationDays} يوم)"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (appConfig.whatsappNumber.isBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "لم يُضبط رقم واتساب بعد من لوحة الإدارة المحلية. سيُحفظ الطلب بحالة قيد المراجعة على جهازك.",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarning
                            )
                        }
                    }

                    if (subscriptionRequests.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "سجل طلبات الاشتراك المحلية",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        subscriptionRequests.take(5).forEach { req ->
                            val (statusLabel, statusColor) = when (req.status) {
                                "approved" -> "معتمد" to StatusSuccess
                                "rejected" -> "مرفوض" to StatusDanger
                                else -> "قيد المراجعة" to StatusWarning
                            }
                            val reqDate = dateFmt.format(Date(req.createdAtMs))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${req.requestedPriceEgp} جنيه • ${req.requestedDurationDays} يوماً",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    val note = req.adminNote?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                    Text(
                                        text = "$reqDate$note",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Wallet Ledger Card
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = CrimsonBright
                        )
                        Text(
                            text = "سجل حركات الرصيد المحلي",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (walletLedger.isEmpty()) {
                        Text(
                            text = "لا توجد حركات رصيد مسجّلة بعد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    } else {
                        walletLedger.take(10).forEach { entry ->
                            val isCredit = entry.amount > 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = localLedgerTypeLabel(entry.type),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary
                                    )
                                    if (entry.reason.isNotBlank()) {
                                        Text(
                                            text = entry.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = when {
                                            isCredit -> "+${entry.amount}"
                                            entry.amount == 0L -> "Premium"
                                            else -> entry.amount.toString()
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            isCredit -> StatusSuccess
                                            entry.amount == 0L -> PremiumGold
                                            else -> StatusWarning
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "الرصيد: ${entry.balanceAfter}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Offline Storage & Privacy Card
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = StatusSuccess
                        )
                        Text(
                            text = "التخزين المحلي والخصوصية",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "• الإصدار: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}).\n• يعمل بدون Firebase أو حساب Google أو اتصال إنترنت.\n• تُحفظ الأرصدة والطلبات والسجلات في قاعدة Room SQLite المحلية على الجهاز نفسه فقط.\n• لا توجد مزامنة سحابية بين الأجهزة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = onOpenDisclosure,
                        modifier = Modifier.testTag("account_disclosure_button")
                    ) {
                        Text(stringResource(R.string.action_review_disclosure), color = CrimsonBright)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditLocalProfileDialog(
    user: LocalUserEntity,
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(user.displayName) }
    var phone by remember { mutableStateOf(user.phone) }
    var email by remember { mutableStateOf(user.email) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CrimsonBright,
        unfocusedBorderColor = GlassBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141722),
        title = { Text("تعديل الملف المحلي", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.auth_name_label)) },
                    singleLine = true,
                    colors = colors
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.auth_phone_label)) },
                    singleLine = true,
                    colors = colors
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.auth_email_label)) },
                    singleLine = true,
                    colors = colors
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, email) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                Text(stringResource(R.string.auth_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.disclosure_cancel), color = TextSecondary)
            }
        }
    )
}

private fun localLedgerTypeLabel(type: String): String = when (type) {
    "welcome_grant" -> "منحة ترحيبية (مرة واحدة)"
    "tap_deduction" -> "استهلاك تكبيسات"
    "admin_grant" -> "إضافة رصيد (إدارة محلية)"
    "admin_deduction" -> "خصم رصيد (إدارة محلية)"
    else -> "حركة رصيد"
}
