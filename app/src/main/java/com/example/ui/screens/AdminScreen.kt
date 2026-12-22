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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import com.example.data.FileExportHelper
import com.example.model.AttendanceRecord
import com.example.model.CenterTrack
import com.example.model.CertificateRecord
import com.example.model.DocStatus
import com.example.model.DocType
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.StudentDocument
import com.example.model.Submission
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.Base64ImageView
import com.example.ui.components.EmptyStateCard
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
    onUpdateRoleAndTrack: (String, UserRole, CenterTrack, String) -> Unit,
    onVerifyFee: (FeePayment, Boolean) -> Unit,
    onCreateFeeDue: (UserProfile, String, String, Long) -> Unit,
    onIssueCertificate: (UserProfile, String, String, String, Long, String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAdmin = currentProfile.roleEnum == UserRole.ADMIN

    var selectedTab by remember { mutableIntStateOf(0) }
    var manageUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var docsUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var certUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var feeUserTarget by remember { mutableStateOf<UserProfile?>(null) }
    var previewScreenshotFee by remember { mutableStateOf<FeePayment?>(null) }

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

    val computerCount = users.count { it.roleEnum == UserRole.STUDENT && it.trackEnum == CenterTrack.COMPUTER }
    val coachingCount = users.count { it.roleEnum == UserRole.STUDENT && it.trackEnum == CenterTrack.COACHING }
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
                text = { Text("Users (${users.size})", maxLines = 1) },
                modifier = Modifier.testTag("tab_admin_users")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Verify (${pendingFees.size})", maxLines = 1) },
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
                    if (users.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Groups,
                                title = "No registered accounts yet",
                                message = "Students and teachers will appear here after signing in and completing registration."
                            )
                        }
                    } else {
                        items(users, key = { it.userId }) { user ->
                            AdminUserCard(
                                user = user,
                                isAdmin = isAdmin,
                                onManageRole = { manageUserTarget = user },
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
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pendingFees.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Payments,
                                title = "No pending fee verifications",
                                message = "Student-submitted online UPI/Card payment references will appear here for approval."
                            )
                        }
                    } else {
                        items(pendingFees, key = { it.id }) { fee ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, CrestGold.copy(alpha = 0.6f))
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
                                    Text(
                                        "Method: ${fee.methodEnum.label} • Ref: ${fee.transactionRef}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall
                                    )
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
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onVerifyFee(fee, true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve & Receipt")
                                            }
                                            OutlinedButton(
                                                onClick = { onVerifyFee(fee, false) },
                                                modifier = Modifier.weight(0.6f)
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text("Reject")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Role & Track management dialog
    manageUserTarget?.let { target ->
        var selectedRole by remember(target.userId) { mutableStateOf(target.roleEnum) }
        var selectedTrack by remember(target.userId) { mutableStateOf(target.trackEnum) }
        var batch by remember(target.userId) { mutableStateOf(target.batch) }
        AlertDialog(
            onDismissRequest = { manageUserTarget = null },
            title = { Text("Manage Role: ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(target.uniqueId, fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelLarge, color = RoyalNavy)
                    Text("Role", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserRole.entries.forEach { role ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedRole = role },
                                color = if (selectedRole == role) RoyalNavy else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    role.label,
                                    color = if (selectedRole == role) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                                )
                            }
                        }
                    }
                    Text("Center Track", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CenterTrack.entries.forEach { t ->
                            if (selectedTrack == t) {
                                Button(onClick = { selectedTrack = t }, modifier = Modifier.weight(1f)) { Text(t.shortLabel) }
                            } else {
                                OutlinedButton(onClick = { selectedTrack = t }, modifier = Modifier.weight(1f)) { Text(t.shortLabel) }
                            }
                        }
                    }
                    OutlinedTextField(batch, { batch = it }, label = { Text("Batch Timing") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateRoleAndTrack(target.userId, selectedRole, selectedTrack, batch)
                    manageUserTarget = null
                }) { Text("Save Changes") }
            },
            dismissButton = { TextButton(onClick = { manageUserTarget = null }) { Text("Cancel") } }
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
}

@Composable
private fun AdminUserCard(
    user: UserProfile,
    isAdmin: Boolean,
    onManageRole: () -> Unit,
    onReviewDocs: () -> Unit,
    onIssueCert: () -> Unit,
    onAddFeeDue: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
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
                        modifier = Modifier.size(42.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${user.uniqueId} • ${user.courseOrClass}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                StatusPill(
                    text = user.roleEnum.label,
                    containerColor = if (user.roleEnum == UserRole.ADMIN) CrestGoldContainer else RoyalNavyContainer,
                    contentColor = if (user.roleEnum == UserRole.ADMIN) Color(0xFF5A3E00) else RoyalNavyDark
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrackBadge(user.track)
                Text(user.batch, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        onClick = onManageRole,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Role", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onAddFeeDue,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fee", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    if (user.trackEnum == CenterTrack.COMPUTER) {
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
