package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CopiedLocalFile
import com.example.data.FileExportHelper
import com.example.model.Assignment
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
        externalUrl: String
    ) -> Unit,
    onCreateAssignment: (
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        instructions: String,
        dueDateText: String,
        maxMarks: Long
    ) -> Unit,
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
    val isStaff = profile.roleEnum == UserRole.ADMIN || profile.roleEnum == UserRole.TEACHER

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var readerMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var pendingDownloadMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var submitTarget by remember { mutableStateOf<Assignment?>(null) }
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
                                    onUploadTask = { submitTarget = asg }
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

    // Study Material Reader Dialog
    readerMaterial?.let { mat ->
        AlertDialog(
            onDismissRequest = { readerMaterial = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TrackBadge(trackRaw = mat.track)
                    Text(mat.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${mat.subject} • ${mat.courseOrClass}",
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
                        mat.description,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = mat.contentBody,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    if (mat.externalUrl.isNotBlank()) {
                        Text(
                            text = "Reference: ${mat.externalUrl}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoyalNavy
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDownloadMaterial = mat
                        readerMaterial = null
                        saveNoteLauncher.launch(mat.fileName.ifBlank { "study_note.txt" })
                    }
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { readerMaterial = null }) { Text("Close") }
            }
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
            onPublish = { title, subject, track, course, desc, content, fileName, extUrl ->
                onPublishMaterial(title, subject, track, course, desc, content, fileName, extUrl)
                showPublishNoteDialog = false
            }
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
                    onClick = onDownload,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("download_note_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download note", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Download", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AssignmentCard(
    assignment: Assignment,
    mySubmission: Submission?,
    onUploadTask: () -> Unit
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
private fun PublishMaterialDialog(
    defaultTrack: TrackFilter,
    onDismiss: () -> Unit,
    onPublish: (String, String, TrackFilter, String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var track by remember { mutableStateOf(defaultTrack) }
    var course by remember { mutableStateOf(if (defaultTrack == TrackFilter.COACHING) "Class 10" else "ADCA / DCA") }
    var description by remember { mutableStateOf("") }
    var contentBody by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var externalUrl by remember { mutableStateOf("") }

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
                OutlinedTextField(description, { description = it }, label = { Text("Short Summary *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(contentBody, { contentBody = it }, label = { Text("Full Notes Content *") }, minLines = 4, maxLines = 6, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(fileName, { fileName = it }, label = { Text("File Name (e.g., excel_notes.txt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(externalUrl, { externalUrl = it }, label = { Text("Optional PDF / Drive URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(title, subject, track, course, description, contentBody, fileName, externalUrl) },
                enabled = title.trim().length >= 2 && contentBody.trim().length >= 2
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
