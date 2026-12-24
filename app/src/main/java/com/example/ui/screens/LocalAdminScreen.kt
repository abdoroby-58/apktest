package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AdminAuditLogEntity
import com.example.data.local.DeveloperNoticeEntity
import com.example.data.local.LocalAppConfigEntity
import com.example.data.local.LocalUserEntity
import com.example.data.local.SubscriptionRequestEntity
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LocalAdminScreen(
    isPinConfigured: Boolean,
    isUnlocked: Boolean,
    userProfile: LocalUserEntity?,
    appConfig: LocalAppConfigEntity,
    subscriptionRequests: List<SubscriptionRequestEntity>,
    notices: List<DeveloperNoticeEntity>,
    auditLogs: List<AdminAuditLogEntity>,
    feedback: Pair<Boolean, String>?,
    onSetupPin: (String) -> Unit,
    onUnlock: (String) -> Unit,
    onLock: () -> Unit,
    onBack: () -> Unit,
    onAdjustBalance: (Long, String) -> Unit,
    onReviewRequest: (String, Boolean, String) -> Unit,
    onManageSubscription: (String, Long) -> Unit,
    onSaveConfig: (Long, Long, Long, String) -> Unit,
    onCreateNotice: (String, String, String?) -> Unit,
    onDeleteNotice: (String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onLock()
        onBack()
    }

    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CrimsonBright,
        unfocusedBorderColor = GlassBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    if (!isUnlocked) {
        var pinInput by remember { mutableStateOf("") }
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = "بوابة الإدارة المحلية",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }

                GlassCard(highlighted = true) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = CrimsonBright,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isPinConfigured) "أدخل رمز الإدارة المحلي" else "إنشاء رمز PIN للإدارة المحلية",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isPinConfigured) {
                            "يُخزَّن الرمز مشفّراً على هذا الجهاز فقط دون أي خادم."
                        } else {
                            "عيّن رمز PIN من 4 إلى 8 أرقام لحماية إعدادات الجهاز المحلية."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 8) pinInput = it.filter { c -> c.isDigit() } },
                        label = { Text("رمز PIN (4-8 أرقام)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = colors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pin_input")
                    )
                    if (feedback != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = feedback.second,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (feedback.first) StatusSuccess else StatusDanger
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (isPinConfigured) onUnlock(pinInput) else onSetupPin(pinInput)
                            pinInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_pin_submit_button")
                    ) {
                        Text(if (isPinConfigured) "فتح لوحة الإدارة" else "حفظ الرمز والدخول")
                    }
                }
            }
        }
        return
    }

    val dateFmt = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US) }
    var deltaInput by remember { mutableStateOf("") }
    var reasonInput by remember { mutableStateOf("") }
    var subDaysInput by remember { mutableStateOf(appConfig.monthlyDurationDays.toString()) }
    var welcomeInput by remember(appConfig.welcomeFreeTaps) { mutableStateOf(appConfig.welcomeFreeTaps.toString()) }
    var priceInput by remember(appConfig.monthlyPriceEgp) { mutableStateOf(appConfig.monthlyPriceEgp.toString()) }
    var durationInput by remember(appConfig.monthlyDurationDays) { mutableStateOf(appConfig.monthlyDurationDays.toString()) }
    var whatsappInput by remember(appConfig.whatsappNumber) { mutableStateOf(appConfig.whatsappNumber) }
    var noticeTitle by remember { mutableStateOf("") }
    var noticeBody by remember { mutableStateOf("") }
    var noticeUrl by remember { mutableStateOf("") }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            onLock()
                            onBack()
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "رجوع",
                                tint = TextPrimary
                            )
                        }
                        Text(
                            text = "لوحة الإدارة المحلية",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                    }
                    TextButton(onClick = {
                        onLock()
                        onBack()
                    }) {
                        Text("قفل", color = StatusDanger)
                    }
                }
            }

            // Honest local-only banner
            item {
                GlassCard(highlighted = false) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = StatusWarning
                        )
                        Text(
                            text = "هذه الإدارة محلية على هذا الجهاز فقط (Offline). التغييرات لا تُرسل ولا تؤثر على أي هاتف آخر لعدم وجود خادم أو Firebase.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (feedback != null) {
                item {
                    GlassCard(highlighted = !feedback.first) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = feedback.second,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (feedback.first) StatusSuccess else StatusDanger,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearFeedback) {
                                Text("إغلاق", color = TextSecondary)
                            }
                        }
                    }
                }
            }

            // Adjust Balance
            item {
                GlassCard {
                    Text(
                        text = "إدارة الرصيد المحلي (الحالي: ${userProfile?.tapBalance ?: 0L})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = deltaInput,
                        onValueChange = { deltaInput = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text("القيمة (مثال: 500 أو -100)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        label = { Text("السبب (إلزامي)") },
                        singleLine = true,
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val delta = deltaInput.toLongOrNull() ?: 0L
                            onAdjustBalance(delta, reasonInput)
                            deltaInput = ""
                            reasonInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("تطبيق تعديل الرصيد")
                    }
                }
            }

            // Subscription Requests Review
            item {
                GlassCard {
                    Text(
                        text = "طلبات الاشتراك المحلية (${subscriptionRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    val pending = subscriptionRequests.filter { it.status == "pending" }
                    if (pending.isEmpty()) {
                        Text(
                            text = "لا توجد طلبات قيد المراجعة حالياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    } else {
                        pending.forEach { req ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "${req.planLabel} — ${req.requestedPriceEgp} جنيه",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = dateFmt.format(Date(req.createdAtMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onReviewRequest(req.id, true, "اعتماد يدوي محلي") },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("اعتماد", color = Color.Black)
                                    }
                                    OutlinedButton(
                                        onClick = { onReviewRequest(req.id, false, "رفض يدوي محلي") },
                                        border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.6f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("رفض", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "تحكم مباشر في اشتراك الجهاز",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = subDaysInput,
                        onValueChange = { subDaysInput = it.filter { c -> c.isDigit() } },
                        label = { Text("المدة بالأيام") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onManageSubscription("activate", subDaysInput.toLongOrNull() ?: 30L) },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("تفعيل / تمديد")
                        }
                        OutlinedButton(
                            onClick = { onManageSubscription("revoke", 0L) },
                            border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("إلغاء", color = StatusDanger)
                        }
                    }
                }
            }

            // Local App Config
            item {
                GlassCard {
                    Text(
                        text = "إعدادات الباقة والتواصل المحلية",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = welcomeInput,
                        onValueChange = { welcomeInput = it.filter { c -> c.isDigit() } },
                        label = { Text("رصيد البداية المجاني (للملفات الجديدة فقط)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = priceInput,
                            onValueChange = { priceInput = it.filter { c -> c.isDigit() } },
                            label = { Text("السعر (جنيه)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = colors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationInput,
                            onValueChange = { durationInput = it.filter { c -> c.isDigit() } },
                            label = { Text("المدة (يوم)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = colors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = whatsappInput,
                        onValueChange = { whatsappInput = it.filter { c -> c.isDigit() } },
                        label = { Text("رقم واتساب دولي بدون + (مثال: 2010xxxxxxxx)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveConfig(
                                welcomeInput.toLongOrNull() ?: 1000L,
                                priceInput.toLongOrNull() ?: 200L,
                                durationInput.toLongOrNull() ?: 30L,
                                whatsappInput
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("حفظ الإعدادات المحلية")
                    }
                }
            }

            // Local Notices Management
            item {
                GlassCard {
                    Text(
                        text = "إدارة التنبيهات المحلية",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noticeTitle,
                        onValueChange = { noticeTitle = it },
                        label = { Text("عنوان التنبيه") },
                        singleLine = true,
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noticeBody,
                        onValueChange = { noticeBody = it },
                        label = { Text("نص التنبيه") },
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noticeUrl,
                        onValueChange = { noticeUrl = it },
                        label = { Text("رابط https:// اختياري") },
                        singleLine = true,
                        colors = colors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onCreateNotice(noticeTitle, noticeBody, noticeUrl)
                            noticeTitle = ""
                            noticeBody = ""
                            noticeUrl = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("نشر تنبيه محلي")
                    }

                    if (notices.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        notices.take(5).forEach { n ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = n.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onDeleteNotice(n.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "حذف التنبيه",
                                        tint = StatusDanger
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Audit Logs
            item {
                GlassCard {
                    Text(
                        text = "سجل عمليات الإدارة المحلية",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    if (auditLogs.isEmpty()) {
                        Text("لا توجد عمليات بعد.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    } else {
                        auditLogs.take(10).forEach { log ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = log.action,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrimsonBright,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = dateFmt.format(Date(log.createdAtMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = log.details,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
