package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnnouncementNotificationHelper
import com.example.data.EncodedImageResult
import com.example.data.FileExportHelper
import com.example.model.Announcement
import com.example.model.AnnouncementCategory
import com.example.model.AnnouncementPriority
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.CENTER_UPI_ID
import com.example.model.CENTER_UPI_NAME
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.PaymentMethod
import com.example.model.TrackFilter
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.Base64ImageView
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeeCalendarCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TrackBadge
import com.example.ui.components.TrackFilterBar
import com.example.ui.theme.CrestGoldContainer
import com.example.ui.theme.MissionEmerald
import com.example.ui.theme.MissionEmeraldContainer
import com.example.ui.theme.MissionEmeraldDark
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyContainer
import com.example.ui.theme.RoyalNavyDark
import com.example.ui.theme.SaffronAmber
import com.example.ui.theme.SaffronAmberContainer
import com.example.ui.theme.SaffronAmberDark
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CampusScreen(
    initialTab: Int,
    profile: UserProfile,
    allUsers: List<UserProfile>,
    attendance: List<AttendanceRecord>,
    fees: List<FeePayment>,
    announcements: List<Announcement>,
    selectedTrackFilter: TrackFilter,
    onSelectTrackFilter: (TrackFilter) -> Unit,
    onMarkAttendance: (student: UserProfile, dateKey: String, status: AttendanceStatus) -> Unit,
    onSubmitFeePayment: (
        existingDue: FeePayment?,
        title: String,
        monthLabel: String,
        amountInr: Long,
        method: PaymentMethod,
        txRef: String,
        screenshot: EncodedImageResult?
    ) -> Unit,
    onPostAnnouncement: (
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority,
        shareToChat: Boolean
    ) -> Unit,
    onUpdateAnnouncement: (
        announcement: Announcement,
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteAnnouncement: (Announcement) -> Unit = {},
    notificationsEnabled: Boolean = true,
    onRequestNotifications: () -> Unit = {},
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAdmin = profile.roleEnum == UserRole.ADMIN
    val isStaff = isAdmin || profile.roleEnum == UserRole.TEACHER
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab.coerceIn(0, 2)
    }

    var payDialogTarget by remember { mutableStateOf<FeePayment?>(null) }
    var payPrefillMonth by remember { mutableStateOf<String?>(null) }
    var showNewFeeDialog by remember { mutableStateOf(false) }
    var feeCalendarYear by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.YEAR)) }
    var receiptPreviewFee by remember { mutableStateOf<FeePayment?>(null) }
    var showNoticeDialog by remember { mutableStateOf(false) }
    var editNoticeTarget by remember { mutableStateOf<Announcement?>(null) }
    var deleteNoticeTarget by remember { mutableStateOf<Announcement?>(null) }
    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Attendance", maxLines = 1) },
                    modifier = Modifier.testTag("tab_attendance")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Fees", maxLines = 1) },
                    modifier = Modifier.testTag("tab_fees")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Notices", maxLines = 1) },
                    modifier = Modifier.testTag("tab_notices")
                )
            }

            when (selectedTab) {
                0 -> {
                    val studentList = remember(allUsers, selectedTrackFilter) {
                        allUsers.filter { it.roleEnum == UserRole.STUDENT && selectedTrackFilter.matches(it.track) }
                    }
                    val displayRecords = remember(attendance, isStaff, profile.userId, selectedTrackFilter) {
                        attendance.filter {
                            (isStaff || it.studentUid == profile.userId) && selectedTrackFilter.matches(it.track)
                        }
                    }
                    val present = displayRecords.count { it.statusEnum == AttendanceStatus.PRESENT }
                    val late = displayRecords.count { it.statusEnum == AttendanceStatus.LATE }
                    val absent = displayRecords.count { it.statusEnum == AttendanceStatus.ABSENT }
                    val pct = if (displayRecords.isEmpty()) 0 else ((present + late) * 100) / displayRecords.size

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isStaff) {
                            item {
                                TrackFilterBar(selected = selectedTrackFilter, onSelected = onSelectTrackFilter)
                            }
                        }

                        // Summary ring card
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(78.dp)) {
                                        CircularProgressIndicator(
                                            progress = { pct / 100f },
                                            modifier = Modifier.fillMaxSize(),
                                            color = if (pct >= 75) MissionEmerald else SaffronAmber,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            strokeWidth = 8.dp
                                        )
                                        Text(
                                            text = if (displayRecords.isEmpty()) "—" else "$pct%",
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            if (isStaff) "Attendance Overview" else "Your Attendance Record",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            StatusPill("P: $present", MissionEmeraldContainer, MissionEmeraldDark)
                                            StatusPill("L: $late", CrestGoldContainer, Color(0xFF5A3E00))
                                            StatusPill("A: $absent", StatusErrorContainer, StatusError)
                                        }
                                        Text(
                                            "Today: $todayKey",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Staff Quick Mark Roster
                        if (isStaff) {
                            item {
                                Text(
                                    "Mark Today's Attendance ($todayKey)",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            if (studentList.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.EventAvailable,
                                        title = "No students registered yet",
                                        message = "Registered Computer & Coaching students will appear here for daily attendance."
                                    )
                                }
                            } else {
                                items(studentList, key = { "roster_${it.userId}" }) { student ->
                                    val todayEntry = attendance.firstOrNull {
                                        it.studentUid == student.userId && it.dateKey == todayKey
                                    }
                                    AttendanceRosterCard(
                                        student = student,
                                        currentStatus = todayEntry?.statusEnum,
                                        onSelect = { st -> onMarkAttendance(student, todayKey, st) }
                                    )
                                }
                            }
                        }

                        // Attendance History Log
                        item {
                            Text(
                                "Attendance History",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        if (displayRecords.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.EventAvailable,
                                    title = "No attendance records yet",
                                    message = "Daily Present, Late, and Absent entries marked by your faculty will appear here."
                                )
                            }
                        } else {
                            items(displayRecords, key = { it.id }) { rec ->
                                AttendanceLogCard(rec = rec, showStudentName = isStaff)
                            }
                        }
                    }
                }

                1 -> {
                    val paidTotal = fees.filter { it.statusEnum == FeeStatus.PAID }.sumOf { it.amountInr }
                    val pendingTotal = fees.filter { it.statusEnum == FeeStatus.PENDING_VERIFICATION }.sumOf { it.amountInr }
                    val dueTotal = fees.filter { it.statusEnum == FeeStatus.DUE }.sumOf { it.amountInr }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = RoyalNavy)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Tuition Fee Summary", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        FeeSummaryCol("Paid", "₹$paidTotal", MissionEmeraldContainer)
                                        FeeSummaryCol("Pending", "₹$pendingTotal", CrestGoldContainer)
                                        FeeSummaryCol("Due", "₹$dueTotal", SaffronAmberContainer)
                                    }
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.14f)
                                    ) {
                                        @Suppress("DEPRECATION")
                                        val clipboard = LocalClipboardManager.current
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Direct UPI ID",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFD6E2FF)
                                                )
                                                Text(
                                                    CENTER_UPI_ID,
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = Color.White
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(CENTER_UPI_ID))
                                                    onMessage("UPI ID copied: $CENTER_UPI_ID")
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy UPI ID",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            payPrefillMonth = null
                                            payDialogTarget = null
                                            showNewFeeDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = RoyalNavyDark),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pay_fee_button")
                                    ) {
                                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Pay Fees (UPI / Cash)")
                                    }
                                }
                            }
                        }

                        // Polished 12-Month Calendar Fee View (Green = Paid, Red = Unpaid, Amber = Pending)
                        item {
                            FeeCalendarCard(
                                title = "Monthly Fee Calendar",
                                subtitle = "Tap any month to pay or view receipt",
                                fees = if (isStaff) fees.filter { it.studentUid == profile.userId } else fees,
                                selectedYear = feeCalendarYear,
                                onYearChange = { feeCalendarYear = it },
                                onMonthClick = { _, monthLabel, existing ->
                                    when (existing?.statusEnum) {
                                        FeeStatus.PAID -> receiptPreviewFee = existing
                                        FeeStatus.PENDING_VERIFICATION -> {
                                            onMessage("$monthLabel is awaiting admin verification (${existing.methodEnum.label}).")
                                        }
                                        FeeStatus.DUE -> {
                                            payPrefillMonth = null
                                            payDialogTarget = existing
                                            showNewFeeDialog = false
                                        }
                                        null -> {
                                            payDialogTarget = null
                                            payPrefillMonth = monthLabel
                                            showNewFeeDialog = true
                                        }
                                    }
                                }
                            )
                        }

                        if (fees.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.ReceiptLong,
                                    title = "No payment history yet",
                                    message = "Tap any month in the calendar above to pay via UPI, Card, Net Banking, or Cash at counter."
                                )
                            }
                        } else {
                            item {
                                Text(
                                    "Payment History & Dues",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(fees, key = { it.id }) { fee ->
                                FeeItemCard(
                                    fee = fee,
                                    showStudent = isStaff,
                                    onPayDue = {
                                        payPrefillMonth = null
                                        payDialogTarget = fee
                                    }
                                )
                            }
                        }
                    }
                }

                else -> {
                    val filteredNotices = announcements.filter { selectedTrackFilter.matches(it.track) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            TrackFilterBar(selected = selectedTrackFilter, onSelected = onSelectTrackFilter)
                        }
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (notificationsEnabled) MissionEmeraldContainer.copy(alpha = 0.55f)
                                    else RoyalNavyContainer.copy(alpha = 0.7f)
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (notificationsEnabled) MissionEmerald.copy(alpha = 0.3f)
                                    else RoyalNavy.copy(alpha = 0.25f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.NotificationsActive,
                                            contentDescription = null,
                                            tint = if (notificationsEnabled) MissionEmeraldDark else RoyalNavy,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                if (notificationsEnabled) "Phone alerts active" else "Enable phone alerts",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (notificationsEnabled) MissionEmeraldDark else RoyalNavyDark,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                if (notificationsEnabled) "Checks automatically every 15 min & when back online."
                                                else "Tap Allow or Settings to turn on announcement alerts.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (notificationsEnabled) {
                                            OutlinedButton(
                                                onClick = {
                                                    AnnouncementNotificationHelper.sendTestNotification(context)
                                                        .onSuccess { onMessage("Test notification sent! Check your notification shade.") }
                                                        .onFailure { onMessage(it.localizedMessage ?: "Unable to send test notification.") }
                                                },
                                                modifier = Modifier.testTag("test_notification_button")
                                            ) {
                                                Text("Test", maxLines = 1)
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = onRequestNotifications,
                                                modifier = Modifier.testTag("enable_notifications_button")
                                            ) {
                                                Text("Allow", maxLines = 1)
                                            }
                                        }
                                    }

                                    if (notificationsEnabled) {
                                        val isBatteryUnrestricted = remember(context) {
                                            AnnouncementNotificationHelper.isIgnoringBatteryOptimizations(context)
                                        }
                                        if (!isBatteryUnrestricted) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "Set battery to Unrestricted so alerts arrive when closed.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp)
                                                )
                                                FilledTonalButton(
                                                    onClick = {
                                                        AnnouncementNotificationHelper.openBatteryOptimizationSettings(context)
                                                    },
                                                    modifier = Modifier.testTag("battery_unrestricted_button")
                                                ) {
                                                    Text("Fix Battery", maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (filteredNotices.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Campaign,
                                    title = "No announcements yet",
                                    message = if (isStaff) "Tap + to post exam schedules, holiday alerts, or batch updates."
                                    else "Important notices from the coaching and computer center will appear here."
                                )
                            }
                        } else {
                            items(filteredNotices, key = { it.id }) { notice ->
                                AnnouncementRowCard(
                                    notice = notice,
                                    onEdit = if (isAdmin) { { editNoticeTarget = notice } } else null,
                                    onDelete = if (isAdmin) { { deleteNoticeTarget = notice } } else null
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isStaff && selectedTab == 2) {
            FloatingActionButton(
                onClick = { showNoticeDialog = true },
                containerColor = RoyalNavy,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("post_notice_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Post Announcement")
            }
        }
    }

    // Pay existing due or new payment dialog
    if (showNewFeeDialog || payDialogTarget != null) {
        PayTuitionFeeDialog(
            existingDue = payDialogTarget,
            initialMonthLabel = payPrefillMonth,
            studentName = profile.displayName,
            studentUniqueId = profile.uniqueId,
            onDismiss = {
                showNewFeeDialog = false
                payDialogTarget = null
                payPrefillMonth = null
            },
            onSubmit = { title, month, amount, method, txRef, screenshot ->
                onSubmitFeePayment(payDialogTarget, title, month, amount, method, txRef, screenshot)
                showNewFeeDialog = false
                payDialogTarget = null
                payPrefillMonth = null
            },
            onMessage = onMessage
        )
    }

    receiptPreviewFee?.let { paidFee ->
        AlertDialog(
            onDismissRequest = { receiptPreviewFee = null },
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MissionEmerald) },
            title = { Text("Fee Paid — ${paidFee.monthLabel}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(paidFee.title, style = MaterialTheme.typography.titleSmall)
                    Text("Amount: ₹${paidFee.amountInr}", fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = MissionEmeraldDark)
                    Text("Method: ${paidFee.methodEnum.label}", style = MaterialTheme.typography.bodySmall)
                    if (paidFee.receiptNo.isNotBlank()) {
                        Text("Receipt No: ${paidFee.receiptNo}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall)
                    }
                    if (paidFee.transactionRef.isNotBlank()) {
                        Text("Ref: ${paidFee.transactionRef}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { receiptPreviewFee = null }) { Text("Close") }
            }
        )
    }

    if (showNoticeDialog) {
        PostAnnouncementDialog(
            onDismiss = { showNoticeDialog = false },
            onPost = { title, body, category, track, priority, shareToChat ->
                onPostAnnouncement(title, body, category, track, priority, shareToChat)
                showNoticeDialog = false
            }
        )
    }

    editNoticeTarget?.let { target ->
        PostAnnouncementDialog(
            editingAnnouncement = target,
            onDismiss = { editNoticeTarget = null },
            onPost = { title, body, category, track, priority, _ ->
                onUpdateAnnouncement(target, title, body, category, track, priority)
                editNoticeTarget = null
            }
        )
    }

    deleteNoticeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteNoticeTarget = null },
            title = { Text("Delete Announcement?") },
            text = {
                Text(
                    "Remove \"${target.title}\" from the Notices board? (If also posted in Chat, you can delete that card inside Chat.)",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAnnouncement(target)
                        deleteNoticeTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.testTag("confirm_delete_announcement_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteNoticeTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FeeSummaryCol(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFD6E2FF))
        Text(
            value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
            color = color
        )
    }
}

@Composable
private fun AttendanceRosterCard(
    student: UserProfile,
    currentStatus: AttendanceStatus?,
    onSelect: (AttendanceStatus) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(student.displayName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${student.uniqueId} • ${student.batch}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TrackBadge(student.track)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AttendanceStatus.entries.forEach { st ->
                    val active = currentStatus == st
                    val bg = when (st) {
                        AttendanceStatus.PRESENT -> MissionEmerald
                        AttendanceStatus.LATE -> Color(0xFFB45309)
                        AttendanceStatus.ABSENT -> StatusError
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(st) },
                        color = if (active) bg else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                st.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceLogCard(rec: AttendanceRecord, showStudentName: Boolean) {
    val (bg, fg) = when (rec.statusEnum) {
        AttendanceStatus.PRESENT -> MissionEmeraldContainer to MissionEmeraldDark
        AttendanceStatus.LATE -> CrestGoldContainer to Color(0xFF5A3E00)
        AttendanceStatus.ABSENT -> StatusErrorContainer to StatusError
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (showStudentName) "${rec.studentName} (${rec.dateKey})" else rec.dateKey,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "${rec.batch} • marked by ${rec.markedByName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(rec.statusEnum.label, bg, fg)
        }
    }
}

@Composable
private fun FeeItemCard(
    fee: FeePayment,
    showStudent: Boolean,
    onPayDue: () -> Unit
) {
    val (bg, fg) = when (fee.statusEnum) {
        FeeStatus.PAID -> MissionEmeraldContainer to MissionEmeraldDark
        FeeStatus.PENDING_VERIFICATION -> CrestGoldContainer to Color(0xFF5A3E00)
        FeeStatus.DUE -> StatusErrorContainer to StatusError
    }
    val borderAccent = when (fee.statusEnum) {
        FeeStatus.PAID -> MissionEmerald.copy(alpha = 0.45f)
        FeeStatus.PENDING_VERIFICATION -> SaffronAmber.copy(alpha = 0.45f)
        FeeStatus.DUE -> StatusError.copy(alpha = 0.45f)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderAccent)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(fee.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (showStudent) "${fee.studentName} • ${fee.monthLabel}" else fee.monthLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "₹${fee.amountInr}",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = RoyalNavy
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = fee.statusEnum.label,
                    containerColor = bg,
                    contentColor = fg,
                    icon = if (fee.statusEnum == FeeStatus.PAID) Icons.Rounded.CheckCircle else null
                )
                if (fee.statusEnum == FeeStatus.DUE && !showStudent) {
                    FilledTonalButton(onClick = onPayDue) { Text("Pay Now") }
                } else if (fee.receiptNo.isNotBlank()) {
                    Text(
                        "Receipt: ${fee.receiptNo}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MissionEmeraldDark
                    )
                }
            }
            if (fee.transactionRef.isNotBlank()) {
                Text(
                    "Ref (${fee.methodEnum.label}): ${fee.transactionRef}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (fee.screenshotBase64.isNotBlank()) {
                StatusPill(
                    text = "Payment screenshot sent",
                    containerColor = RoyalNavyContainer,
                    contentColor = RoyalNavyDark,
                    icon = Icons.Rounded.Image
                )
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun PayTuitionFeeDialog(
    existingDue: FeePayment?,
    initialMonthLabel: String? = null,
    studentName: String,
    studentUniqueId: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Long, PaymentMethod, String, EncodedImageResult?) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var title by remember { mutableStateOf(existingDue?.title ?: "Monthly Tuition Fee") }
    var month by remember {
        mutableStateOf(
            existingDue?.monthLabel
                ?: initialMonthLabel
                ?: SimpleDateFormat("MMM yyyy", Locale.US).format(Date())
        )
    }
    var amount by remember { mutableStateOf(existingDue?.amountInr?.toString() ?: "800") }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var txRef by remember { mutableStateOf("") }
    var screenshot by remember { mutableStateOf<EncodedImageResult?>(null) }

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            FileExportHelper.encodeImageUriForCloud(
                context = context,
                uri = uri,
                subfolder = "payment_screenshots",
                maxDimension = 1080,
                initialQuality = 74,
                maxBase64Chars = 420_000
            )
                .onSuccess { screenshot = it }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to attach screenshot.") }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Direct UPI Fee Payment") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoyalNavyContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, RoyalNavy.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pay to UPI ID", style = MaterialTheme.typography.labelSmall, color = RoyalNavyDark)
                            Text(
                                CENTER_UPI_ID,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = RoyalNavy
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(CENTER_UPI_ID))
                                onMessage("UPI ID copied: $CENTER_UPI_ID")
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", tint = RoyalNavy, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    enabled = existingDue == null,
                    label = { Text("Fee Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = month,
                        onValueChange = { month = it },
                        enabled = existingDue == null,
                        label = { Text("Month") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { ch -> ch.isDigit() } },
                        enabled = existingDue == null,
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.UPI, PaymentMethod.CASH).forEach { m ->
                            if (method == m) {
                                Button(
                                    onClick = { method = m },
                                    colors = if (m == PaymentMethod.CASH) ButtonDefaults.buttonColors(containerColor = MissionEmerald) else ButtonDefaults.buttonColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("fee_method_${m.name.lowercase()}"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                                ) { Text(if (m == PaymentMethod.CASH) "Cash" else "UPI", maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                            } else {
                                OutlinedButton(
                                    onClick = { method = m },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("fee_method_${m.name.lowercase()}"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                                ) { Text(if (m == PaymentMethod.CASH) "Cash" else "UPI", maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CARD, PaymentMethod.NETBANKING).forEach { m ->
                            if (method == m) {
                                Button(
                                    onClick = { method = m },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("fee_method_${m.name.lowercase()}"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                                ) { Text(m.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                            } else {
                                OutlinedButton(
                                    onClick = { method = m },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("fee_method_${m.name.lowercase()}"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                                ) { Text(m.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                }
                if (method == PaymentMethod.CASH) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MissionEmeraldContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MissionEmerald.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Cash Payment at Center Counter",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MissionEmeraldDark
                            )
                            Text(
                                "Hand ₹$amount cash to the center office. Submitting this marks your month as pending until Admin confirms receipt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MissionEmeraldDark
                            )
                        }
                    }
                } else {
                    if (method == PaymentMethod.UPI) {
                        Button(
                            onClick = {
                                val amt = amount.toLongOrNull() ?: 0L
                                val note = "$studentUniqueId $studentName $month Fee".take(60)
                                val upiUri = Uri.parse(
                                    "upi://pay?pa=$CENTER_UPI_ID&pn=${Uri.encode(CENTER_UPI_NAME)}&am=$amt&cu=INR&tn=${Uri.encode(note)}"
                                )
                                val intent = Intent(Intent.ACTION_VIEW, upiUri)
                                runCatching { context.startActivity(intent) }
                                    .onFailure { onMessage("No UPI app detected. Pay to $CENTER_UPI_ID and upload your screenshot below.") }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("launch_upi_app_button")
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pay ₹$amount via UPI App")
                        }
                    }

                    // Payment Screenshot Picker & Preview
                    OutlinedButton(
                        onClick = {
                            screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attach_payment_screenshot_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (screenshot == null) "Attach Payment Screenshot" else "Change Screenshot",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    screenshot?.let { shot ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MissionEmeraldContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MissionEmerald.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Base64ImageView(
                                    base64 = shot.base64,
                                    contentDescription = "Payment screenshot preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 160.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Text(
                                    text = "Attached: ${shot.fileName} (${FileExportHelper.formatFileSize(shot.byteSize)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MissionEmeraldDark
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = txRef,
                    onValueChange = { txRef = it },
                    label = {
                        Text(
                            when {
                                method == PaymentMethod.CASH -> "Optional Note (e.g. Paid to Sir)"
                                screenshot == null -> "UTR / Transaction Reference ID *"
                                else -> "UTR / Reference ID (optional)"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val canSubmit = (amount.toLongOrNull() ?: 0L) > 0L && (
                method == PaymentMethod.CASH || txRef.trim().length >= 4 || screenshot != null
            )
            Button(
                onClick = {
                    onSubmit(title, month, amount.toLongOrNull() ?: 0L, method, txRef, if (method == PaymentMethod.CASH) null else screenshot)
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("submit_fee_payment_button")
            ) {
                Text(if (method == PaymentMethod.CASH) "Notify Cash Payment" else "Submit Payment")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PostAnnouncementDialog(
    onDismiss: () -> Unit,
    onPost: (
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority,
        shareToChat: Boolean
    ) -> Unit,
    defaultShareToChat: Boolean = true,
    editingAnnouncement: Announcement? = null
) {
    val isEditing = editingAnnouncement != null
    var title by remember(editingAnnouncement?.id) { mutableStateOf(editingAnnouncement?.title.orEmpty()) }
    var body by remember(editingAnnouncement?.id) { mutableStateOf(editingAnnouncement?.body.orEmpty()) }
    var track by remember(editingAnnouncement?.id) {
        mutableStateOf(TrackFilter.fromRaw(editingAnnouncement?.track))
    }
    var category by remember(editingAnnouncement?.id) {
        mutableStateOf(AnnouncementCategory.fromRaw(editingAnnouncement?.category))
    }
    var priority by remember(editingAnnouncement?.id) {
        mutableStateOf(AnnouncementPriority.fromRaw(editingAnnouncement?.priority))
    }
    var shareToChat by remember(editingAnnouncement?.id) { mutableStateOf(defaultShareToChat) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Campaign, contentDescription = null, tint = RoyalNavy) },
        title = { Text(if (isEditing) "Edit Announcement" else "Post Announcement") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrackFilterBar(selected = track, onSelected = { track = it })
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it },
                    label = { Text("Headline *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_title_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= 2000) body = it },
                    label = { Text("Message Details *") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_body_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnnouncementPriority.entries.forEach { p ->
                        if (priority == p) {
                            Button(
                                onClick = { priority = p },
                                colors = if (p == AnnouncementPriority.URGENT) ButtonDefaults.buttonColors(containerColor = StatusError) else ButtonDefaults.buttonColors(),
                                modifier = Modifier.weight(1f)
                            ) { Text(p.label) }
                        } else {
                            OutlinedButton(onClick = { priority = p }, modifier = Modifier.weight(1f)) { Text(p.label) }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AnnouncementCategory.GENERAL, AnnouncementCategory.EXAM, AnnouncementCategory.HOLIDAY).forEach { c ->
                            CategoryChipOption(
                                label = c.label,
                                selected = category == c,
                                onClick = { category = c },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AnnouncementCategory.FEE, AnnouncementCategory.BATCH).forEach { c ->
                            CategoryChipOption(
                                label = c.label,
                                selected = category == c,
                                onClick = { category = c },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (!isEditing) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SaffronAmberContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, SaffronAmber.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Also post in Chat Section",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Sends phone alerts & a notice card in Chat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = shareToChat,
                                onCheckedChange = { shareToChat = it },
                                modifier = Modifier.testTag("announcement_share_chat_switch")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPost(title, body, category, track, priority, shareToChat) },
                enabled = title.trim().length >= 2 && body.trim().length >= 2,
                modifier = Modifier.testTag("announcement_submit_button")
            ) { Text(if (isEditing) "Save Changes" else "Send Notice") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CategoryChipOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(8.dp),
        color = if (selected) RoyalNavyContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) RoyalNavy.copy(alpha = 0.4f) else Color.Transparent
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) RoyalNavyDark else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
