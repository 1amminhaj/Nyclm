package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EncodedImageResult
import com.example.data.FileExportHelper
import com.example.model.AttendanceRecord
import com.example.model.CenterTrack
import com.example.model.CertificateRecord
import com.example.model.DocStatus
import com.example.model.DocType
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.IdStatus
import com.example.model.PaymentMethod
import com.example.model.StudentDocument
import com.example.model.Submission
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.Base64ImageView
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeeCalendarCard
import com.example.ui.components.MetricCard
import com.example.ui.components.ProfilePhotoSurface
import com.example.ui.components.StatusPill
import com.example.ui.components.TrackBadge
import com.example.ui.theme.CrestGold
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
fun AdminScreen(
    currentProfile: UserProfile,
    users: List<UserProfile>,
    attendance: List<AttendanceRecord>,
    submissions: List<Submission>,
    fees: List<FeePayment>,
    certificates: List<CertificateRecord>,
    inspectedDocuments: List<StudentDocument>,
    onInspectStudentDocs: (String?) -> Unit,
    onReviewDocument: (String, DocType, DocStatus, String) -> Unit,
    onCreateStudentId: (
        displayName: String,
        uniqueId: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String,
        email: String,
        photo: EncodedImageResult?
    ) -> Unit,
    onUpdateUserId: (
        target: UserProfile,
        displayName: String,
        uniqueId: String,
        email: String,
        role: UserRole,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String,
        idStatus: IdStatus,
        newPhoto: EncodedImageResult?,
        removePhoto: Boolean
    ) -> Unit,
    onDeleteUser: (UserProfile) -> Unit,
    onVerifyFee: (FeePayment, Boolean) -> Unit,
    onSetFeeMonthStatus: (
        student: UserProfile,
        existingFee: FeePayment?,
        title: String,
        monthLabel: String,
        amountInr: Long,
        markPaid: Boolean,
        method: PaymentMethod
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onCreateFeeDue: (UserProfile, String, String, Long) -> Unit,
    onIssueCertificate: (UserProfile, String, String, String, Long, String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAdmin = currentProfile.roleEnum == UserRole.ADMIN

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateStudentDialog by remember { mutableStateOf(false) }
    var manageUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var docsUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var certUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var feeUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var previewScreenshotFee by remember { mutableStateOf<FeePayment?>(null) }
    var pendingIdCardPdfUser by remember { mutableStateOf<UserProfile?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var userFilter by remember { mutableStateOf("ALL") }
    var feeCalendarYear by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.YEAR)) }
    var selectedFeeStudentUid by remember { mutableStateOf<String?>(null) }
    var adminMonthEditTarget by remember { mutableStateOf<Triple<UserProfile, String, FeePayment?>?>(null) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            FileExportHelper.writeAdminReportCsvToUri(
                context, uri, users, attendance, submissions, fees, certificates
            ).onSuccess { onMessage("Comprehensive CSV report exported!") }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to export report.") }
        }
    }

    val exportIdCardLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val student = pendingIdCardPdfUser
        pendingIdCardPdfUser = null
        if (uri != null && student != null) {
            FileExportHelper.writeIdCardPdfToUri(context, uri, student, student.photoLocalUri)
                .onSuccess { onMessage("ID Card PDF saved for ${student.displayName}!") }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to export ID Card PDF.") }
        }
    }

    val filteredUsers = remember(users, searchQuery, userFilter) {
        val q = searchQuery.trim().lowercase()
        users.filter { u ->
            val matchesFilter = when (userFilter) {
                "NO_EMAIL" -> u.createdByAdmin || u.email.isBlank()
                "COMPUTER" -> u.trackEnum.includesComputer
                "COACHING" -> u.trackEnum.includesCoaching
                "BOTH" -> u.trackEnum == CenterTrack.BOTH
                "SUSPENDED" -> u.idStatusEnum == IdStatus.SUSPENDED
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                u.displayName.lowercase().contains(q) ||
                u.uniqueId.lowercase().contains(q) ||
                u.courseOrClass.lowercase().contains(q) ||
                u.phone.lowercase().contains(q) ||
                u.email.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val computerCount = users.count { it.roleEnum == UserRole.STUDENT && it.trackEnum.includesComputer }
    val coachingCount = users.count { it.roleEnum == UserRole.STUDENT && it.trackEnum.includesCoaching }
    val teacherCount = users.count { it.roleEnum == UserRole.TEACHER }
    val collectedInr = fees.filter { it.statusEnum == FeeStatus.PAID }.sumOf { it.amountInr }
    val pendingFees = fees.filter { it.statusEnum == FeeStatus.PENDING_VERIFICATION }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Reports", maxLines = 1) },
                modifier = Modifier.testTag("tab_admin_reports")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("IDs (${users.size})", maxLines = 1) },
                modifier = Modifier.testTag("tab_admin_users")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(if (pendingFees.isNotEmpty()) "Fees (${pendingFees.size})" else "Fees", maxLines = 1) },
                modifier = Modifier.testTag("tab_admin_verify")
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                label = "Computer Students",
                                value = computerCount.toString(),
                                icon = Icons.Rounded.Groups,
                                accentColor = MissionEmerald,
                                containerColor = MissionEmeraldContainer,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                label = "Coaching Students",
                                value = coachingCount.toString(),
                                icon = Icons.Rounded.Groups,
                                accentColor = SaffronAmber,
                                containerColor = SaffronAmberContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                label = "Fees Collected",
                                value = "₹$collectedInr",
                                subtitle = "${pendingFees.size} pending review",
                                icon = Icons.Rounded.Payments,
                                accentColor = RoyalNavy,
                                containerColor = RoyalNavyContainer,
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                label = "Certificates Issued",
                                value = certificates.size.toString(),
                                subtitle = "$teacherCount teachers active",
                                icon = Icons.Rounded.WorkspacePremium,
                                accentColor = CrestGold,
                                containerColor = CrestGoldContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Comprehensive Institute Report", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Export all registered users (with Unique IDs), Computer & Coaching counts, attendance logs, assignment grading totals, fee ledger, and issued certificates as a spreadsheet-ready CSV file.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                        exportCsvLauncher.launch("NYCLM_Report_$stamp.csv")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("export_csv_report_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Export CSV Report")
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isAdmin) {
                        item {
                            Button(
                                onClick = { showCreateStudentDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("admin_add_student_id_button")
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Add Student & Create ID (No Email Needed)")
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search name, ID, course or phone") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_user_search_input")
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "ALL" to "All (${users.size})",
                                "NO_EMAIL" to "Admin IDs",
                                "COMPUTER" to "Computer",
                                "COACHING" to "Coaching",
                                "BOTH" to "Both",
                                "SUSPENDED" to "Suspended"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = userFilter == key,
                                    onClick = { userFilter = key },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    if (filteredUsers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Groups,
                                title = if (users.isEmpty()) "No student IDs yet" else "No matching IDs",
                                message = if (users.isEmpty()) {
                                    "Tap \"Add Student & Create ID\" above to add a student without an email, or wait for students to sign in."
                                } else {
                                    "Try clearing your search or choosing a different filter."
                                }
                            )
                        }
                    } else {
                        items(filteredUsers, key = { it.userId }) { user ->
                            AdminUserCard(
                                user = user,
                                isAdmin = isAdmin,
                                onManageId = { manageUserTarget = user },
                                onDownloadIdPdf = {
                                    pendingIdCardPdfUser = user
                                    exportIdCardLauncher.launch("NYCLM_ID_${user.uniqueId}.pdf")
                                },
                                onReviewDocs = {
                                    docsUserTarget = user
                                    onInspectStudentDocs(user.userId)
                                },
                                onIssueCert = { certUserTarget = user },
                                onAddFeeDue = { feeUserTarget = user }
                            )
                        }
                    }
                }
            }

            else -> {
                val students = remember(users) { users.filter { it.roleEnum == UserRole.STUDENT } }
                val activeFeeStudent = remember(students, selectedFeeStudentUid) {
                    students.firstOrNull { it.userId == selectedFeeStudentUid } ?: students.firstOrNull()
                }
                val activeStudentFees = remember(fees, activeFeeStudent?.userId) {
                    if (activeFeeStudent == null) emptyList()
                    else fees.filter { it.studentUid == activeFeeStudent.userId }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Student Fee Calendar Selector + Grid
                    if (students.isNotEmpty() && activeFeeStudent != null) {
                        item {
                            Text("Student Fee Calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                students.forEach { stu ->
                                    FilterChip(
                                        selected = stu.userId == activeFeeStudent.userId,
                                        onClick = { selectedFeeStudentUid = stu.userId },
                                        label = { Text(stu.displayName, maxLines = 1) },
                                        modifier = Modifier.testTag("fee_student_chip_${stu.uniqueId}")
                                    )
                                }
                            }
                        }
                        item {
                            FeeCalendarCard(
                                title = activeFeeStudent.displayName,
                                subtitle = "${activeFeeStudent.uniqueId} • Tap a month to mark Paid/Cash or Unpaid",
                                fees = activeStudentFees,
                                selectedYear = feeCalendarYear,
                                onYearChange = { feeCalendarYear = it },
                                onMonthClick = { _, monthLabel, existing ->
                                    if (isAdmin) {
                                        adminMonthEditTarget = Triple(activeFeeStudent, monthLabel, existing)
                                    } else {
                                        onMessage("$monthLabel: ${existing?.statusEnum?.label ?: "No Bill"}")
                                    }
                                }
                            )
                        }
                    }

                    // Pending Verifications (Online UPI & Student Cash requests)
                    item {
                        Text(
                            "Pending Verifications (${pendingFees.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (pendingFees.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Payments,
                                title = "No pending fee verifications",
                                message = "Student-submitted UPI, Card, or Cash payment requests will appear here for approval."
                            )
                        }
                    } else {
                        items(pendingFees, key = { it.id }) { fee ->
                            val matchingStudent = users.firstOrNull { it.userId == fee.studentUid }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, CrestGold.copy(alpha = 0.7f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(fee.studentName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${fee.studentUniqueId} • ${fee.monthLabel}",
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            text = fee.methodEnum.label,
                                            containerColor = if (fee.methodEnum == PaymentMethod.CASH) MissionEmeraldContainer else RoyalNavyContainer,
                                            contentColor = if (fee.methodEnum == PaymentMethod.CASH) MissionEmeraldDark else RoyalNavyDark
                                        )
                                        if (fee.transactionRef.isNotBlank()) {
                                            Text(
                                                "Ref: ${fee.transactionRef}",
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    if (fee.screenshotBase64.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { previewScreenshotFee = fee }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Base64ImageView(
                                                    base64 = fee.screenshotBase64,
                                                    contentDescription = "Payment screenshot from ${fee.studentName}",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(max = 180.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                                Text(
                                                    "Tap screenshot to enlarge (${fee.screenshotFileName.ifBlank { "payment_proof.jpg" }})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RoyalNavy
                                                )
                                            }
                                        }
                                    }
                                    if (isAdmin) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(
                                                onClick = { onVerifyFee(fee, true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve Paid", maxLines = 1)
                                            }
                                            if (matchingStudent != null && fee.methodEnum != PaymentMethod.CASH) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        onSetFeeMonthStatus(
                                                            matchingStudent, fee, fee.title, fee.monthLabel,
                                                            fee.amountInr, true, PaymentMethod.CASH
                                                        )
                                                    },
                                                    modifier = Modifier.weight(0.7f)
                                                ) { Text("Cash", maxLines = 1) }
                                            }
                                            OutlinedButton(
                                                onClick = { onVerifyFee(fee, false) },
                                                modifier = Modifier.weight(0.7f)
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text("Unpaid", maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Existing fee records for selected student (quick Paid/Unpaid/Cash toggle)
                    if (isAdmin && activeFeeStudent != null && activeStudentFees.isNotEmpty()) {
                        item {
                            Text(
                                "${activeFeeStudent.displayName}'s Fee Ledger",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(activeStudentFees, key = { "ledger_${it.id}" }) { fee ->
                            val isPaid = fee.statusEnum == FeeStatus.PAID
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    1.dp,
                                    if (isPaid) MissionEmerald.copy(alpha = 0.5f) else StatusError.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${fee.monthLabel} • ₹${fee.amountInr}",
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            "${fee.statusEnum.label} • ${fee.methodEnum.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isPaid) MissionEmeraldDark else StatusError
                                        )
                                    }
                                    if (isPaid) {
                                        OutlinedButton(
                                            onClick = {
                                                onSetFeeMonthStatus(
                                                    activeFeeStudent, fee, fee.title, fee.monthLabel,
                                                    fee.amountInr, false, PaymentMethod.NONE
                                                )
                                            }
                                        ) { Text("Mark Unpaid", maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                                    } else {
                                        Button(
                                            onClick = {
                                                onSetFeeMonthStatus(
                                                    activeFeeStudent, fee, fee.title, fee.monthLabel,
                                                    fee.amountInr, true, PaymentMethod.CASH
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald)
                                        ) { Text("Paid (Cash)", maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateStudentDialog) {
        CreateStudentIdDialog(
            onDismiss = { showCreateStudentDialog = false },
            onCreate = { displayName, uniqueId, track, course, batch, phone, guardian, email, photo ->
                onCreateStudentId(displayName, uniqueId, track, course, batch, phone, guardian, email, photo)
                showCreateStudentDialog = false
            },
            onMessage = onMessage
        )
    }

    // Full ID & Role management dialog
    manageUserTarget?.let { target ->
        ManageStudentIdDialog(
            target = target,
            isSelf = target.userId == currentProfile.userId,
            onDismiss = { manageUserTarget = null },
            onSave = { displayName, uniqueId, email, role, track, course, batch, phone, guardian, status, newPhoto, removePhoto ->
                onUpdateUserId(
                    target, displayName, uniqueId, email, role, track,
                    course, batch, phone, guardian, status, newPhoto, removePhoto
                )
                manageUserTarget = null
            },
            onDelete = {
                onDeleteUser(target)
                manageUserTarget = null
            },
            onExportIdCard = { previewUser ->
                pendingIdCardPdfUser = previewUser
                exportIdCardLauncher.launch("NYCLM_ID_${previewUser.uniqueId}.pdf")
            },
            onMessage = onMessage
        )
    }

    // Student Document Review Dialog
    docsUserTarget?.let { student ->
        var remarks by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                docsUserTarget = null
                onInspectStudentDocs(null)
            },
            title = { Text("Documents: ${student.displayName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (inspectedDocuments.isEmpty()) {
                        Text("No verification documents uploaded yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("Verification Remarks (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        inspectedDocuments.forEach { doc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(doc.docTypeEnum.label, style = MaterialTheme.typography.titleSmall)
                                        StatusPill(
                                            doc.statusEnum.label,
                                            if (doc.statusEnum == DocStatus.VERIFIED) MissionEmeraldContainer else CrestGoldContainer,
                                            if (doc.statusEnum == DocStatus.VERIFIED) MissionEmeraldDark else Color(0xFF5A3E00)
                                        )
                                    }
                                    Text("${doc.fileName} • ${doc.maskedIdNumber}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(
                                            onClick = { onReviewDocument(student.userId, doc.docTypeEnum, DocStatus.VERIFIED, remarks.ifBlank { "Verified by Center Admin" }) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Verify") }
                                        OutlinedButton(
                                            onClick = { onReviewDocument(student.userId, doc.docTypeEnum, DocStatus.REJECTED, remarks.ifBlank { "Please upload a clearer copy" }) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Reject") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    docsUserTarget = null
                    onInspectStudentDocs(null)
                }) { Text("Done") }
            }
        )
    }

    // Issue Certificate Dialog
    certUserTarget?.let { student ->
        var course by remember(student.userId) { mutableStateOf(student.courseOrClass.ifBlank { "ADCA Diploma" }) }
        var duration by remember { mutableStateOf("12 Months") }
        var grade by remember { mutableStateOf("A+") }
        var pct by remember { mutableStateOf("88") }
        val todayStr = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
        AlertDialog(
            onDismissRequest = { certUserTarget = null },
            title = { Text("Issue Certificate") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${student.displayName} (${student.uniqueId})", style = MaterialTheme.typography.labelLarge, color = RoyalNavy)
                    OutlinedTextField(course, { course = it }, label = { Text("Course Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(duration, { duration = it }, label = { Text("Duration") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(grade, { grade = it }, label = { Text("Grade") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            pct,
                            { pct = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Score %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onIssueCertificate(student, course, duration, grade, (pct.toLongOrNull() ?: 80L).coerceIn(0L, 100L), todayStr)
                    certUserTarget = null
                }) { Text("Issue PDF Cert") }
            },
            dismissButton = { TextButton(onClick = { certUserTarget = null }) { Text("Cancel") } }
        )
    }

    // Create Fee Due Dialog
    feeUserTarget?.let { student ->
        var title by remember { mutableStateOf("Monthly Tuition Fee") }
        var month by remember { mutableStateOf(SimpleDateFormat("MMM yyyy", Locale.US).format(Date())) }
        var amount by remember { mutableStateOf("800") }
        AlertDialog(
            onDismissRequest = { feeUserTarget = null },
            title = { Text("Assign Fee Due") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${student.displayName} (${student.uniqueId})", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(title, { title = it }, label = { Text("Fee Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(month, { month = it }, label = { Text("Month") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        amount,
                        { amount = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFeeDue(student, title, month, amount.toLongOrNull() ?: 800L)
                        feeUserTarget = null
                    },
                    enabled = (amount.toLongOrNull() ?: 0L) > 0L
                ) { Text("Assign Due") }
            },
            dismissButton = { TextButton(onClick = { feeUserTarget = null }) { Text("Cancel") } }
        )
    }

    previewScreenshotFee?.let { fee ->
        AlertDialog(
            onDismissRequest = { previewScreenshotFee = null },
            title = { Text("Payment Proof: ${fee.studentName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "₹${fee.amountInr} • ${fee.monthLabel} • Ref: ${fee.transactionRef}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Base64ImageView(
                        base64 = fee.screenshotBase64,
                        contentDescription = "Full payment screenshot",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { previewScreenshotFee = null }) { Text("Close") }
            }
        )
    }

    adminMonthEditTarget?.let { (student, monthLabel, existingFee) ->
        var title by remember(student.userId, monthLabel) {
            mutableStateOf(existingFee?.title ?: "Monthly Tuition Fee")
        }
        var amount by remember(student.userId, monthLabel) {
            mutableStateOf(existingFee?.amountInr?.toString() ?: "800")
        }
        AlertDialog(
            onDismissRequest = { adminMonthEditTarget = null },
            title = { Text("Fee Status — $monthLabel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${student.displayName} (${student.uniqueId})",
                        style = MaterialTheme.typography.labelLarge,
                        color = RoyalNavy
                    )
                    if (existingFee != null) {
                        val isPaid = existingFee.statusEnum == FeeStatus.PAID
                        StatusPill(
                            text = "Current: ${existingFee.statusEnum.label} (${existingFee.methodEnum.label})",
                            containerColor = if (isPaid) MissionEmeraldContainer else StatusErrorContainer,
                            contentColor = if (isPaid) MissionEmeraldDark else StatusError
                        )
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Fee Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val parsedAmt = amount.toLongOrNull() ?: 800L
                    Button(
                        onClick = {
                            onSetFeeMonthStatus(student, existingFee, title, monthLabel, parsedAmt, true, PaymentMethod.CASH)
                            adminMonthEditTarget = null
                        },
                        enabled = parsedAmt > 0L,
                        colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_mark_paid_cash_button")
                    ) {
                        Text("Mark Paid (Cash Payment)")
                    }
                    FilledTonalButton(
                        onClick = {
                            onSetFeeMonthStatus(student, existingFee, title, monthLabel, parsedAmt, true, PaymentMethod.UPI)
                            adminMonthEditTarget = null
                        },
                        enabled = parsedAmt > 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_mark_paid_upi_button")
                    ) {
                        Text("Mark Paid (UPI / Online)")
                    }
                    OutlinedButton(
                        onClick = {
                            onSetFeeMonthStatus(student, existingFee, title, monthLabel, parsedAmt, false, PaymentMethod.NONE)
                            adminMonthEditTarget = null
                        },
                        enabled = parsedAmt > 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_mark_unpaid_button")
                    ) {
                        Text("Mark Unpaid (Red / Due)", color = StatusError)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { adminMonthEditTarget = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun AdminUserCard(
    user: UserProfile,
    isAdmin: Boolean,
    onManageId: () -> Unit,
    onDownloadIdPdf: () -> Unit,
    onReviewDocs: () -> Unit,
    onIssueCert: () -> Unit,
    onAddFeeDue: () -> Unit
) {
    val isSuspended = user.idStatusEnum == IdStatus.SUSPENDED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isSuspended) StatusError.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfilePhotoSurface(
                        displayName = user.displayName,
                        photoBase64 = user.photoBase64,
                        photoLocalPath = user.photoLocalUri,
                        modifier = Modifier.size(44.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${user.uniqueId} • ${user.courseOrClass}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (user.email.isBlank()) "No email ID (Admin-issued ID)" else user.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(
                        text = user.roleEnum.label,
                        containerColor = if (user.roleEnum == UserRole.ADMIN) CrestGoldContainer else RoyalNavyContainer,
                        contentColor = if (user.roleEnum == UserRole.ADMIN) Color(0xFF5A3E00) else RoyalNavyDark
                    )
                    if (isSuspended) {
                        StatusPill(
                            text = "Suspended",
                            containerColor = StatusErrorContainer,
                            contentColor = StatusError
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrackBadge(user.track)
                Text(user.batch, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (isAdmin) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = onManageId,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_manage_id_${user.uniqueId}")
                    ) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Manage ID", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDownloadIdPdf,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ID Card PDF", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = onReviewDocs,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.FolderShared, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Docs", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                if (isAdmin) {
                    FilledTonalButton(
                        onClick = onAddFeeDue,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fee", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    if (user.trackEnum.includesComputer) {
                        FilledTonalButton(
                            onClick = onIssueCert,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cert", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
