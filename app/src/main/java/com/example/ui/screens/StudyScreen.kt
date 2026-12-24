package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CopiedLocalFile
import com.example.data.FileExportHelper
import com.example.data.PreparedUploadFile
import com.example.model.Assignment
import com.example.model.MaterialAttachment
import com.example.model.StudyMaterial
import com.example.model.Submission
import com.example.model.SubmissionStatus
import com.example.model.TrackFilter
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    profile: UserProfile,
    materials: List<StudyMaterial>,
    assignments: List<Assignment>,
    submissions: List<Submission>,
    selectedTrackFilter: TrackFilter,
    onSelectTrackFilter: (TrackFilter) -> Unit,
    onPublishMaterial: (
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        description: String,
        contentBody: String,
        fileName: String,
        externalUrl: String,
        attachments: List<PreparedUploadFile>
    ) -> Unit,
    onLoadAttachments: suspend (String) -> Result<List<MaterialAttachment>>,
    onCreateAssignment: (
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        instructions: String,
        dueDateText: String,
        maxMarks: Long
    ) -> Unit,
    onDeleteAssignment: (Assignment) -> Unit,
    onSubmitAssignment: (
        assignment: Assignment,
        answerText: String,
        copiedFile: CopiedLocalFile?,
        externalLink: String
    ) -> Unit,
    onGradeSubmission: (
        submission: Submission,
        marksObtained: Long,
        feedback: String
    ) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAdmin = profile.roleEnum == UserRole.ADMIN
    val isStaff = isAdmin || profile.roleEnum == UserRole.TEACHER

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var readerMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var pendingDownloadMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var pendingSaveAttachment by remember { mutableStateOf<MaterialAttachment?>(null) }
    var submitTarget by remember { mutableStateOf<Assignment?>(null) }
    var deleteAssignmentTarget by remember { mutableStateOf<Assignment?>(null) }
    var gradeTarget by remember { mutableStateOf<Submission?>(null) }
    var showPublishNoteDialog by remember { mutableStateOf(false) }
    var showCreateAssignmentDialog by remember { mutableStateOf(false) }

    // SAF Save Note launcher
    val saveNoteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val material = pendingDownloadMaterial
        pendingDownloadMaterial = null
        if (uri != null && material != null) {
            FileExportHelper.writeStudyMaterialToUri(context, uri, material)
                .onSuccess { onMessage("Downloaded \"${material.fileName}\"") }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to save note.") }
        }
    }

    // SAF Save exact PDF / Image attachment launcher
    val saveAttachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val att = pendingSaveAttachment
        pendingSaveAttachment = null
        if (uri != null && att != null) {
            FileExportHelper.writeBytesToUri(context, uri, att.bytes)
                .onSuccess { onMessage("Saved \"${att.fileName}\"") }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to save file.") }
        }
    }

    val filteredMaterials = remember(materials, selectedTrackFilter, searchQuery) {
        materials.filter { m ->
            selectedTrackFilter.matches(m.track) && (
                searchQuery.isBlank() ||
                    m.title.contains(searchQuery, ignoreCase = true) ||
                    m.subject.contains(searchQuery, ignoreCase = true) ||
                    m.courseOrClass.contains(searchQuery, ignoreCase = true)
                )
        }
    }

    val filteredAssignments = remember(assignments, selectedTrackFilter, searchQuery) {
        assignments.filter { a ->
            selectedTrackFilter.matches(a.track) && (
                searchQuery.isBlank() ||
                    a.title.contains(searchQuery, ignoreCase = true) ||
                    a.subject.contains(searchQuery, ignoreCase = true)
                )
        }
    }

    val filteredSubmissions = remember(submissions, selectedTrackFilter) {
        submissions.filter { s ->
            selectedTrackFilter.matches(s.track) &&
                (isStaff || s.studentUid == profile.userId)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Track Filter + Search + Tabs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrackFilterBar(
                    selected = selectedTrackFilter,
                    onSelected = onSelectTrackFilter
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search notes, subjects, assignments...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Notes (${filteredMaterials.size})", maxLines = 1) },
                    modifier = Modifier.testTag("tab_notes")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Tasks (${filteredAssignments.size})", maxLines = 1) },
                    modifier = Modifier.testTag("tab_assignments")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Uploads (${filteredSubmissions.size})", maxLines = 1) },
                    modifier = Modifier.testTag("tab_submissions")
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (filteredMaterials.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Description,
                                    title = "No study notes here yet",
                                    message = if (isStaff) "Tap + to publish notes and downloadable study material for students."
                                    else "Notes uploaded by your Computer & Coaching faculty will appear here."
                                )
                            }
                        } else {
                            items(filteredMaterials, key = { it.id }) { mat ->
                                StudyMaterialCard(
                                    material = mat,
                                    onRead = { readerMaterial = mat },
                                    onDownload = {
                                        pendingDownloadMaterial = mat
                                        saveNoteLauncher.launch(mat.fileName.ifBlank { "study_note.txt" })
                                    }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (filteredAssignments.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Assignment,
                                    title = "No assignments posted yet",
                                    message = if (isStaff) "Tap + to create a new task for Computer or Coaching batches."
                                    else "Assigned tasks and homework deadlines will appear here."
                                )
                            }
                        } else {
                            items(filteredAssignments, key = { it.id }) { asg ->
                                val mySub = submissions.firstOrNull {
                                    it.assignmentId == asg.id && it.studentUid == profile.userId
                                }
                                AssignmentCard(
                                    assignment = asg,
                                    mySubmission = mySub,
                                    isAdmin = isAdmin,
                                    onUploadTask = { submitTarget = asg },
                                    onDelete = { deleteAssignmentTarget = asg }
                                )
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (filteredSubmissions.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.TaskAlt,
                                    title = if (isStaff) "No student submissions yet" else "You haven't uploaded a task yet",
                                    message = "Open the Tasks tab to upload completed homework files and track grades."
                                )
                            }
                        } else {
                            items(filteredSubmissions, key = { it.id }) { sub ->
                                SubmissionCard(
                                    submission = sub,
                                    isStaff = isStaff,
                                    onGrade = { gradeTarget = sub }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Staff FAB for publishing Notes or Assignments
        if (isStaff && selectedTab in 0..1) {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showPublishNoteDialog = true
                    else showCreateAssignmentDialog = true
                },
                containerColor = RoyalNavy,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("study_add_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (selectedTab == 0) "Publish Study Note" else "Create Assignment"
                )
            }
        }
    }

    // Study Material Reader Dialog (with inline image previews & PDF open/save)
    readerMaterial?.let { mat ->
        StudyMaterialReaderDialog(
            material = mat,
            onLoadAttachments = onLoadAttachments,
            onOpenAttachment = { att ->
                FileExportHelper.openAttachmentWithSystemViewer(context, att)
                    .onFailure { onMessage(it.localizedMessage ?: "No viewer app found for this file.") }
            },
            onSaveAttachment = { att ->
                pendingSaveAttachment = att
                saveAttachmentLauncher.launch(att.fileName)
            },
            onDownloadSummary = {
                pendingDownloadMaterial = mat
                readerMaterial = null
                saveNoteLauncher.launch(
                    if (mat.fileName.endsWith(".txt", ignoreCase = true)) mat.fileName
                    else "${mat.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)}_notes.txt"
                )
            },
            onDismiss = { readerMaterial = null }
        )
    }

    // Student Submit Assignment Dialog
    submitTarget?.let { asg ->
        SubmitAssignmentDialog(
            assignment = asg,
            onDismiss = { submitTarget = null },
            onSubmit = { answer, file, link ->
                onSubmitAssignment(asg, answer, file, link)
                submitTarget = null
            },
            onMessage = onMessage
        )
    }

    // Staff Grade Submission Dialog
    gradeTarget?.let { sub ->
        GradeSubmissionDialog(
            submission = sub,
            onDismiss = { gradeTarget = null },
            onSave = { marks, feedback ->
                onGradeSubmission(sub, marks, feedback)
                gradeTarget = null
            }
        )
    }

    // Staff Publish Note Dialog
    if (showPublishNoteDialog) {
        PublishMaterialDialog(
            defaultTrack = if (selectedTrackFilter == TrackFilter.ALL) TrackFilter.COMPUTER else selectedTrackFilter,
            onDismiss = { showPublishNoteDialog = false },
            onPublish = { title, subject, track, course, desc, content, fileName, extUrl, attachments ->
                onPublishMaterial(title, subject, track, course, desc, content, fileName, extUrl, attachments)
                showPublishNoteDialog = false
            },
            onMessage = onMessage
        )
    }

    // Staff Create Assignment Dialog
    if (showCreateAssignmentDialog) {
        CreateAssignmentDialog(
            defaultTrack = if (selectedTrackFilter == TrackFilter.ALL) TrackFilter.COMPUTER else selectedTrackFilter,
            onDismiss = { showCreateAssignmentDialog = false },
            onCreate = { title, subject, track, course, instructions, dueDate, maxMarks ->
                onCreateAssignment(title, subject, track, course, instructions, dueDate, maxMarks)
                showCreateAssignmentDialog = false
            }
        )
    }

    // Admin Delete Assignment Confirmation Dialog
    deleteAssignmentTarget?.let { asg ->
        val linkedCount = submissions.count { it.assignmentId == asg.id }
        AlertDialog(
            onDismissRequest = { deleteAssignmentTarget = null },
            title = { Text("Delete Assignment?") },
            text = {
                Text(
                    if (linkedCount > 0) {
                        "Delete \"${asg.title}\" midway? $linkedCount student submission(s) already uploaded for this assignment will also be permanently removed."
                    } else {
                        "Delete \"${asg.title}\"? Students will no longer see or be able to upload work for this assignment."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAssignment(asg)
                        deleteAssignmentTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.testTag("confirm_delete_assignment_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteAssignmentTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StudyMaterialCard(
    material: StudyMaterial,
    onRead: () -> Unit,
    onDownload: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onRead() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackBadge(trackRaw = material.track)
                StatusPill(
                    text = material.subject,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = material.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = material.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (material.attachmentCount > 0L) {
                StatusPill(
                    text = material.attachmentSummary.ifBlank { "${material.attachmentCount} file(s) attached" },
                    containerColor = RoyalNavyContainer,
                    contentColor = RoyalNavyDark,
                    icon = Icons.Rounded.AttachFile
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${material.courseOrClass} • by ${material.authorName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = if (material.attachmentCount > 0L) onRead else onDownload,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("download_note_button")
                ) {
                    Icon(
                        imageVector = if (material.attachmentCount > 0L) Icons.Rounded.AttachFile else Icons.Rounded.Download,
                        contentDescription = if (material.attachmentCount > 0L) "Open attachments" else "Download note",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (material.attachmentCount > 0L) "Open Files" else "Download",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignmentCard(
    assignment: Assignment,
    mySubmission: Submission?,
    isAdmin: Boolean,
    onUploadTask: () -> Unit,
    onDelete: () -> Unit
) {
    val submitted = mySubmission != null
    val graded = mySubmission?.statusEnum == SubmissionStatus.GRADED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackBadge(trackRaw = assignment.track)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when {
                        graded -> StatusPill(
                            text = "${mySubmission?.marksObtained}/${assignment.maxMarks}",
                            containerColor = MissionEmeraldContainer,
                            contentColor = MissionEmeraldDark,
                            icon = Icons.Rounded.Grade
                        )
                        submitted -> StatusPill(
                            text = "Submitted",
                            containerColor = RoyalNavyContainer,
                            contentColor = RoyalNavyDark,
                            icon = Icons.Rounded.CheckCircle
                        )
                        else -> StatusPill(
                            text = "${assignment.maxMarks} marks",
                            containerColor = CrestGoldContainer,
                            contentColor = Color(0xFF5A3E00)
                        )
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_assignment_${assignment.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete assignment",
                                tint = StatusError
                            )
                        }
                    }
                }
            }
            Text(
                text = assignment.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = assignment.instructions,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = SaffronAmber,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Due: ${assignment.dueDateText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SaffronAmberDark
                    )
                }
                Button(
                    onClick = onUploadTask,
                    enabled = !graded,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("upload_task_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (graded) "Graded" else if (submitted) "Update Upload" else "Upload Task")
                }
            }
        }
    }
}

@Composable
private fun SubmissionCard(
    submission: Submission,
    isStaff: Boolean,
    onGrade: () -> Unit
) {
    val isGraded = submission.statusEnum == SubmissionStatus.GRADED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackBadge(trackRaw = submission.track)
                StatusPill(
                    text = if (isGraded) "${submission.marksObtained}/${submission.maxMarks} Graded" else "Pending Review",
                    containerColor = if (isGraded) MissionEmeraldContainer else SaffronAmberContainer,
                    contentColor = if (isGraded) MissionEmeraldDark else SaffronAmberDark
                )
            }
            Text(
                text = submission.assignmentTitle,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${submission.studentName} • ${submission.studentUniqueId}",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = submission.answerText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(15.dp), tint = RoyalNavy)
                Text(
                    text = "${submission.fileName}${if (submission.fileSizeBytes > 0) " (${FileExportHelper.formatFileSize(submission.fileSizeBytes)})" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (submission.feedback.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MissionEmeraldContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "Feedback (${submission.gradedByName}): ${submission.feedback}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MissionEmeraldDark,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            if (isStaff) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FilledTonalButton(onClick = onGrade) {
                        Icon(Icons.Rounded.Grade, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isGraded) "Update Grade" else "Grade Submission")
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmitAssignmentDialog(
    assignment: Assignment,
    onDismiss: () -> Unit,
    onSubmit: (String, CopiedLocalFile?, String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var answerText by remember { mutableStateOf("") }
    var externalLink by remember { mutableStateOf("") }
    var pickedFile by remember { mutableStateOf<CopiedLocalFile?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            FileExportHelper.copyUriToInternalVault(context, uri, "assignments")
                .onSuccess { pickedFile = it }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to attach file.") }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload Completed Task") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(assignment.title, style = MaterialTheme.typography.titleSmall, color = RoyalNavy)
                OutlinedTextField(
                    value = answerText,
                    onValueChange = { answerText = it },
                    label = { Text("Summary / Written Answer") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/pdf", "image/*", "*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = pickedFile?.fileName ?: "Choose Completed File (PDF / Image)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (pickedFile != null) {
                    Text(
                        text = "Attached: ${pickedFile!!.fileName} (${FileExportHelper.formatFileSize(pickedFile!!.sizeBytes)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MissionEmerald
                    )
                }
                OutlinedTextField(
                    value = externalLink,
                    onValueChange = { externalLink = it },
                    label = { Text("Optional Drive / Doc Link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(answerText, pickedFile, externalLink) },
                enabled = answerText.isNotBlank() || pickedFile != null || externalLink.isNotBlank()
            ) {
                Text("Submit Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun GradeSubmissionDialog(
    submission: Submission,
    onDismiss: () -> Unit,
    onSave: (Long, String) -> Unit
) {
    var marksInput by remember { mutableStateOf(submission.marksObtained?.toString() ?: "") }
    var feedback by remember { mutableStateOf(submission.feedback) }
    val parsedMarks = marksInput.toLongOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Grade: ${submission.studentName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${submission.assignmentTitle} (Max ${submission.maxMarks})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = marksInput,
                    onValueChange = { marksInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Marks Obtained (0–${submission.maxMarks})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Teacher Feedback") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsedMarks ?: 0L, feedback) },
                enabled = parsedMarks != null && parsedMarks in 0L..submission.maxMarks
            ) {
                Text("Save Grade")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StudyMaterialReaderDialog(
    material: StudyMaterial,
    onLoadAttachments: suspend (String) -> Result<List<MaterialAttachment>>,
    onOpenAttachment: (MaterialAttachment) -> Unit,
    onSaveAttachment: (MaterialAttachment) -> Unit,
    onDownloadSummary: () -> Unit,
    onDismiss: () -> Unit
) {
    var attachments by remember(material.id) { mutableStateOf<List<MaterialAttachment>>(emptyList()) }
    var isLoading by remember(material.id) { mutableStateOf(material.attachmentCount > 0L) }
    var loadError by remember(material.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(material.id, material.attachmentCount) {
        if (material.attachmentCount > 0L) {
            isLoading = true
            loadError = null
            onLoadAttachments(material.id)
                .onSuccess { attachments = it }
                .onFailure { loadError = it.localizedMessage ?: "Could not load attached files." }
            isLoading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TrackBadge(trackRaw = material.track)
                Text(material.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    "${material.subject} • ${material.courseOrClass}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    material.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = material.contentBody,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (material.attachmentCount > 0L) {
                    Text(
                        text = "Attached Files (${material.attachmentCount})",
                        style = MaterialTheme.typography.titleSmall,
                        color = RoyalNavy
                    )
                    when {
                        isLoading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Loading PDF & images...", style = MaterialTheme.typography.bodySmall)
                        }
                        loadError != null -> Text(
                            text = loadError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        else -> attachments.forEach { att ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (att.isImage) {
                                        val bmp = remember(att.groupId) {
                                            runCatching {
                                                BitmapFactory.decodeByteArray(att.bytes, 0, att.bytes.size)?.asImageBitmap()
                                            }.getOrNull()
                                        }
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = att.fileName,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 220.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (att.isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = if (att.isPdf) Color(0xFFB3261E) else MissionEmerald
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = att.fileName,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = FileExportHelper.formatFileSize(att.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(
                                            onClick = { onOpenAttachment(att) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Open", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { onSaveAttachment(att) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (material.externalUrl.isNotBlank()) {
                    Text(
                        text = "Reference: ${material.externalUrl}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalNavy
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDownloadSummary) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Note (.txt)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PublishMaterialDialog(
    defaultTrack: TrackFilter,
    onDismiss: () -> Unit,
    onPublish: (String, String, TrackFilter, String, String, String, String, String, List<PreparedUploadFile>) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var track by remember { mutableStateOf(defaultTrack) }
    var course by remember { mutableStateOf(if (defaultTrack == TrackFilter.COACHING) "Class 10" else "ADCA / DCA") }
    var description by remember { mutableStateOf("") }
    var contentBody by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var externalUrl by remember { mutableStateOf("") }
    var attachments by remember { mutableStateOf<List<PreparedUploadFile>>(emptyList()) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            if (attachments.size >= 6) {
                onMessage("Maximum 6 attachments per study note.")
            } else {
                FileExportHelper.prepareStudyAttachmentFromUri(context, uri)
                    .onSuccess { file ->
                        attachments = attachments + file
                        if (fileName.isBlank()) fileName = file.fileName
                    }
                    .onFailure { onMessage(it.localizedMessage ?: "Failed to attach PDF.") }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val remaining = (6 - attachments.size).coerceAtLeast(0)
            if (remaining == 0) {
                onMessage("Maximum 6 attachments per study note.")
                return@rememberLauncherForActivityResult
            }
            val added = mutableListOf<PreparedUploadFile>()
            uris.take(remaining).forEach { uri ->
                FileExportHelper.prepareStudyAttachmentFromUri(context, uri)
                    .onSuccess { added.add(it) }
                    .onFailure { onMessage(it.localizedMessage ?: "Could not load selected image.") }
            }
            if (added.isNotEmpty()) {
                attachments = attachments + added
                if (fileName.isBlank()) fileName = added.first().fileName
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Study Note") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrackFilterBar(selected = track, onSelected = { track = it })
                OutlinedTextField(title, { title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(course, { course = it }, label = { Text("Course / Class") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text("Short Summary") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    contentBody,
                    { contentBody = it },
                    label = { Text(if (attachments.isEmpty()) "Full Notes Content *" else "Additional Notes (optional)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                // Direct PDF & Image attachment pickers
                Text("Attach PDF or Images (up to 6 files)", style = MaterialTheme.typography.labelLarge, color = RoyalNavy)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_note_pdf_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFFB3261E))
                        Spacer(Modifier.width(5.dp))
                        Text("Add PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_note_image_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp), tint = MissionEmerald)
                        Spacer(Modifier.width(5.dp))
                        Text("Add Images", maxLines = 1)
                    }
                }
                Text(
                    "PDFs up to 2.3 MB • Images are auto-compressed for fast downloads.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                attachments.forEachIndexed { idx, file ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MissionEmeraldContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (file.isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image,
                                contentDescription = null,
                                tint = if (file.isPdf) Color(0xFFB3261E) else MissionEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.fileName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(FileExportHelper.formatFileSize(file.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MissionEmeraldDark)
                            }
                            IconButton(
                                onClick = { attachments = attachments.filterIndexed { i, _ -> i != idx } }
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(externalUrl, { externalUrl = it }, label = { Text("Optional Drive / External URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(title, subject, track, course, description, contentBody, fileName, externalUrl, attachments) },
                enabled = title.trim().length >= 2 && (contentBody.trim().length >= 2 || attachments.isNotEmpty())
            ) {
                Text("Publish")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateAssignmentDialog(
    defaultTrack: TrackFilter,
    onDismiss: () -> Unit,
    onCreate: (String, String, TrackFilter, String, String, String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var track by remember { mutableStateOf(defaultTrack) }
    var course by remember { mutableStateOf(if (defaultTrack == TrackFilter.COACHING) "Class 10" else "ADCA / DCA") }
    var instructions by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("31 Dec 2026") }
    var maxMarks by remember { mutableStateOf("50") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Assignment") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrackFilterBar(selected = track, onSelected = { track = it })
                OutlinedTextField(title, { title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(course, { course = it }, label = { Text("Course / Class") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(instructions, { instructions = it }, label = { Text("Instructions *") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(dueDate, { dueDate = it }, label = { Text("Due Date (e.g., 31 Dec 2026)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = maxMarks,
                    onValueChange = { maxMarks = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Max Marks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, subject, track, course, instructions, dueDate, maxMarks.toLongOrNull() ?: 50L) },
                enabled = title.trim().length >= 2 && instructions.trim().length >= 2
            ) {
                Text("Publish Task")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
