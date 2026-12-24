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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OfflinePin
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.OfflineNotesStore
import com.example.data.PreparedUploadFile
import kotlinx.coroutines.launch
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
    onUpdateMaterial: (
        existing: StudyMaterial,
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        description: String,
        contentBody: String,
        fileName: String,
        externalUrl: String,
        removedGroupIds: Set<String>,
        newAttachments: List<PreparedUploadFile>,
        keptAttachments: List<MaterialAttachment>
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteMaterial: (StudyMaterial, (String) -> Unit) -> Unit = { _, _ -> },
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
    val scope = rememberCoroutineScope()
    val isAdmin = profile.roleEnum == UserRole.ADMIN
    val isStaff = isAdmin || profile.roleEnum == UserRole.TEACHER

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showOfflineOnly by remember { mutableStateOf(false) }

    var offlineNotes by remember { mutableStateOf<List<StudyMaterial>>(emptyList()) }
    var savingOfflineId by remember { mutableStateOf<String?>(null) }
    val offlineIds = remember(offlineNotes) { offlineNotes.map { it.id }.toSet() }

    LaunchedEffect(Unit) {
        offlineNotes = OfflineNotesStore.loadAllOfflineNotes(context)
    }

    val saveNoteOfflineAction: (StudyMaterial, List<MaterialAttachment>?) -> Unit = { mat, preloaded ->
        if (savingOfflineId == null) {
            scope.launch {
                savingOfflineId = mat.id
                try {
                    val attachmentsToSave = when {
                        preloaded != null -> preloaded
                        mat.attachmentCount > 0L -> onLoadAttachments(mat.id).getOrElse { err ->
                            onMessage(err.localizedMessage ?: "Connect to internet once to save attachments offline.")
                            return@launch
                        }
                        else -> emptyList()
                    }
                    OfflineNotesStore.saveNoteOffline(context, mat, attachmentsToSave)
                        .onSuccess {
                            offlineNotes = OfflineNotesStore.loadAllOfflineNotes(context)
                            onMessage("Saved \"${mat.title}\" for offline reading!")
                        }
                        .onFailure {
                            onMessage(it.localizedMessage ?: "Failed to save note offline.")
                        }
                } finally {
                    savingOfflineId = null
                }
            }
        }
    }

    val removeOfflineAction: (StudyMaterial) -> Unit = { mat ->
        scope.launch {
            OfflineNotesStore.removeOfflineNote(context, mat.id)
                .onSuccess {
                    offlineNotes = OfflineNotesStore.loadAllOfflineNotes(context)
                    onMessage("Removed \"${mat.title}\" from offline storage.")
                }
                .onFailure {
                    onMessage(it.localizedMessage ?: "Failed to remove offline note.")
                }
        }
    }

    var readerMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var editMaterialTarget by remember { mutableStateOf<StudyMaterial?>(null) }
    var deleteMaterialTarget by remember { mutableStateOf<StudyMaterial?>(null) }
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

    val combinedMaterials = remember(materials, offlineNotes, showOfflineOnly) {
        if (showOfflineOnly) {
            offlineNotes
        } else {
            val onlineIds = materials.map { it.id }.toSet()
            materials + offlineNotes.filter { it.id !in onlineIds }
        }
    }

    val filteredMaterials = remember(combinedMaterials, selectedTrackFilter, searchQuery) {
        combinedMaterials.filter { m ->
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
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = !showOfflineOnly,
                                    onClick = { showOfflineOnly = false },
                                    label = { Text("All Notes") },
                                    modifier = Modifier.testTag("notes_filter_all")
                                )
                                FilterChip(
                                    selected = showOfflineOnly,
                                    onClick = { showOfflineOnly = true },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.OfflinePin,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (showOfflineOnly) MissionEmeraldDark else MissionEmerald
                                        )
                                    },
                                    label = { Text("Saved Offline (${offlineNotes.size})") },
                                    modifier = Modifier.testTag("notes_filter_offline")
                                )
                            }
                        }
                        if (filteredMaterials.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = if (showOfflineOnly) Icons.Rounded.OfflinePin else Icons.Rounded.Description,
                                    title = if (showOfflineOnly) "No offline notes saved yet" else "No study notes here yet",
                                    message = when {
                                        showOfflineOnly -> "Tap \"Save Offline\" on any study note to open its text, PDFs, and images anytime without internet."
                                        isStaff -> "Tap + to publish notes and downloadable study material for students."
                                        else -> "Notes uploaded by your Computer & Coaching faculty will appear here."
                                    }
                                )
                            }
                        } else {
                            items(filteredMaterials, key = { it.id }) { mat ->
                                val isSaved = mat.id in offlineIds
                                StudyMaterialCard(
                                    material = mat,
                                    isSavedOffline = isSaved,
                                    isSavingOffline = savingOfflineId == mat.id,
                                    isAdmin = isAdmin,
                                    onRead = { readerMaterial = mat },
                                    onSaveOffline = {
                                        if (isSaved) removeOfflineAction(mat)
                                        else saveNoteOfflineAction(mat, null)
                                    },
                                    onDownload = {
                                        pendingDownloadMaterial = mat
                                        saveNoteLauncher.launch(mat.fileName.ifBlank { "study_note.txt" })
                                    },
                                    onEdit = { editMaterialTarget = mat },
                                    onDelete = { deleteMaterialTarget = mat }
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

    // Study Material Reader Dialog (offline-first attachments + inline image previews & PDF open/save)
    readerMaterial?.let { mat ->
        val isSaved = mat.id in offlineIds
        StudyMaterialReaderDialog(
            material = mat,
            isSavedOffline = isSaved,
            isSavingOffline = savingOfflineId == mat.id,
            onLoadAttachments = { id ->
                if (OfflineNotesStore.isNoteSavedOffline(context, id)) {
                    OfflineNotesStore.loadOfflineAttachments(context, id)
                } else {
                    onLoadAttachments(id)
                }
            },
            onToggleOffline = { loadedAttachments ->
                if (isSaved) removeOfflineAction(mat)
                else saveNoteOfflineAction(mat, loadedAttachments)
            },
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

    // Admin Edit Study Note Dialog
    editMaterialTarget?.let { target ->
        PublishMaterialDialog(
            defaultTrack = TrackFilter.fromRaw(target.track),
            editingMaterial = target,
            onLoadExistingAttachments = onLoadAttachments,
            onDismiss = { editMaterialTarget = null },
            onPublish = { _, _, _, _, _, _, _, _, _ -> },
            onSaveEdit = { title, subject, track, course, desc, content, fileName, extUrl, removedGroupIds, newAttachments, keptAttachments ->
                onUpdateMaterial(
                    target, title, subject, track, course, desc, content,
                    fileName, extUrl, removedGroupIds, newAttachments, keptAttachments
                )
                editMaterialTarget = null
            },
            onMessage = onMessage
        )
    }

    // Admin Delete Study Note Confirmation Dialog
    deleteMaterialTarget?.let { mat ->
        AlertDialog(
            onDismissRequest = { deleteMaterialTarget = null },
            title = { Text("Delete Study Note?") },
            text = {
                Text(
                    if (mat.attachmentCount > 0L) {
                        "Delete \"${mat.title}\" and its ${mat.attachmentCount} attached file(s) permanently? Students who already saved it offline will still keep their saved copy."
                    } else {
                        "Delete \"${mat.title}\" permanently? Students will no longer see it online."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMaterial(mat) { deletedId ->
                            scope.launch {
                                OfflineNotesStore.removeOfflineNote(context, deletedId)
                                offlineNotes = OfflineNotesStore.loadAllOfflineNotes(context)
                            }
                        }
                        deleteMaterialTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.testTag("confirm_delete_material_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteMaterialTarget = null }) { Text("Cancel") }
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
    isSavedOffline: Boolean,
    isSavingOffline: Boolean,
    isAdmin: Boolean,
    onRead: () -> Unit,
    onSaveOffline: () -> Unit,
    onDownload: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    TrackBadge(trackRaw = material.track)
                    if (isSavedOffline) {
                        StatusPill(
                            text = "Offline",
                            containerColor = MissionEmeraldContainer,
                            contentColor = MissionEmeraldDark,
                            icon = Icons.Rounded.OfflinePin
                        )
                    } else {
                        StatusPill(
                            text = material.subject,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_material_${material.id}")
                        ) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "Edit study note",
                                tint = RoyalNavy,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_material_${material.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete study note",
                                tint = StatusError,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSavedOffline) {
                    StatusPill(
                        text = material.subject,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (material.attachmentCount > 0L) {
                    StatusPill(
                        text = material.attachmentSummary.ifBlank { "${material.attachmentCount} file(s) attached" },
                        containerColor = RoyalNavyContainer,
                        contentColor = RoyalNavyDark,
                        icon = Icons.Rounded.AttachFile
                    )
                }
            }
            Text(
                text = "${material.courseOrClass} • by ${material.authorName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSaveOffline,
                    enabled = !isSavingOffline,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_offline_note_${material.id}")
                ) {
                    if (isSavingOffline) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(5.dp))
                        Text("Saving...", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            imageVector = if (isSavedOffline) Icons.Rounded.CloudDone else Icons.Rounded.OfflinePin,
                            contentDescription = if (isSavedOffline) "Saved offline" else "Save offline",
                            tint = MissionEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isSavedOffline) "Saved" else "Save Offline",
                            maxLines = 1,
                            color = MissionEmeraldDark,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                FilledTonalButton(
                    onClick = if (material.attachmentCount > 0L) onRead else onDownload,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("download_note_button")
                ) {
                    Icon(
                        imageVector = if (material.attachmentCount > 0L) Icons.Rounded.AttachFile else Icons.Rounded.Download,
                        contentDescription = if (material.attachmentCount > 0L) "Open attachments" else "Download note",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (material.attachmentCount > 0L) "Open Files" else "Export",
                        maxLines = 1,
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
    isSavedOffline: Boolean,
    isSavingOffline: Boolean,
    onLoadAttachments: suspend (String) -> Result<List<MaterialAttachment>>,
    onToggleOffline: (List<MaterialAttachment>?) -> Unit,
    onOpenAttachment: (MaterialAttachment) -> Unit,
    onSaveAttachment: (MaterialAttachment) -> Unit,
    onDownloadSummary: () -> Unit,
    onDismiss: () -> Unit
) {
    var attachments by remember(material.id) { mutableStateOf<List<MaterialAttachment>>(emptyList()) }
    var isLoading by remember(material.id) { mutableStateOf(material.attachmentCount > 0L) }
    var loadError by remember(material.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(material.id, material.attachmentCount, isSavedOffline) {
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackBadge(trackRaw = material.track)
                    if (isSavedOffline) {
                        StatusPill(
                            text = "Saved Offline",
                            containerColor = MissionEmeraldContainer,
                            contentColor = MissionEmeraldDark,
                            icon = Icons.Rounded.OfflinePin
                        )
                    }
                }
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
            Button(
                onClick = { onToggleOffline(if (material.attachmentCount > 0L && !isLoading && loadError == null) attachments else null) },
                enabled = !isSavingOffline && (!isLoading || isSavedOffline),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSavedOffline) RoyalNavy else MissionEmerald
                ),
                modifier = Modifier.testTag("reader_save_offline_button")
            ) {
                Icon(
                    imageVector = if (isSavedOffline) Icons.Rounded.CloudDone else Icons.Rounded.OfflinePin,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        isSavingOffline -> "Saving..."
                        isSavedOffline -> "Saved Offline"
                        else -> "Save Offline"
                    }
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDownloadSummary) { Text("Export .txt") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
private fun PublishMaterialDialog(
    defaultTrack: TrackFilter,
    onDismiss: () -> Unit,
    onPublish: (String, String, TrackFilter, String, String, String, String, String, List<PreparedUploadFile>) -> Unit,
    onMessage: (String) -> Unit,
    editingMaterial: StudyMaterial? = null,
    onLoadExistingAttachments: (suspend (String) -> Result<List<MaterialAttachment>>)? = null,
    onSaveEdit: ((
        title: String,
        subject: String,
        track: TrackFilter,
        course: String,
        desc: String,
        contentBody: String,
        fileName: String,
        externalUrl: String,
        removedGroupIds: Set<String>,
        newAttachments: List<PreparedUploadFile>,
        keptAttachments: List<MaterialAttachment>
    ) -> Unit)? = null
) {
    val context = LocalContext.current
    val isEditing = editingMaterial != null
    var title by remember(editingMaterial?.id) { mutableStateOf(editingMaterial?.title.orEmpty()) }
    var subject by remember(editingMaterial?.id) { mutableStateOf(editingMaterial?.subject.orEmpty()) }
    var track by remember(editingMaterial?.id) {
        mutableStateOf(editingMaterial?.let { TrackFilter.fromRaw(it.track) } ?: defaultTrack)
    }
    var course by remember(editingMaterial?.id) {
        mutableStateOf(
            editingMaterial?.courseOrClass
                ?: if (defaultTrack == TrackFilter.COACHING) "Class 10" else "ADCA / DCA"
        )
    }
    var description by remember(editingMaterial?.id) { mutableStateOf(editingMaterial?.description.orEmpty()) }
    var contentBody by remember(editingMaterial?.id) { mutableStateOf(editingMaterial?.contentBody.orEmpty()) }
    var fileName by remember(editingMaterial?.id) { mutableStateOf(editingMaterial?.fileName.orEmpty()) }
    var externalUrl by remember(editingMaterial?.id) { mutableStateOf(editingMaterial?.externalUrl.orEmpty()) }
    var attachments by remember(editingMaterial?.id) { mutableStateOf<List<PreparedUploadFile>>(emptyList()) }
    var existingAttachments by remember(editingMaterial?.id) { mutableStateOf<List<MaterialAttachment>>(emptyList()) }
    var removedGroupIds by remember(editingMaterial?.id) { mutableStateOf<Set<String>>(emptySet()) }
    var loadingExisting by remember(editingMaterial?.id) {
        mutableStateOf(editingMaterial != null && editingMaterial.attachmentCount > 0L)
    }

    LaunchedEffect(editingMaterial?.id) {
        val mat = editingMaterial ?: return@LaunchedEffect
        val loader = onLoadExistingAttachments ?: return@LaunchedEffect
        if (mat.attachmentCount > 0L) {
            loadingExisting = true
            loader(mat.id)
                .onSuccess { existingAttachments = it }
                .onFailure { onMessage("Could not load existing files: ${it.localizedMessage}") }
            loadingExisting = false
        }
    }

    val keptExisting = remember(existingAttachments, removedGroupIds) {
        existingAttachments.filter { it.groupId !in removedGroupIds }
    }
    val totalFileCount = keptExisting.size + attachments.size

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            if (totalFileCount >= 6) {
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
            val remaining = (6 - totalFileCount).coerceAtLeast(0)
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
        title = { Text(if (isEditing) "Edit Study Note" else "Publish Study Note") },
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
                    label = { Text(if (totalFileCount == 0) "Full Notes Content *" else "Additional Notes (optional)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                // Existing attachments when editing
                if (isEditing && loadingExisting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Loading existing files...", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (keptExisting.isNotEmpty()) {
                    Text("Existing Attachments", style = MaterialTheme.typography.labelLarge, color = RoyalNavy)
                    keptExisting.forEach { file ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = RoyalNavyContainer.copy(alpha = 0.45f),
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
                                    tint = if (file.isPdf) Color(0xFFB3261E) else RoyalNavy,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.fileName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(FileExportHelper.formatFileSize(file.sizeBytes), style = MaterialTheme.typography.labelSmall, color = RoyalNavyDark)
                                }
                                IconButton(
                                    onClick = { removedGroupIds = removedGroupIds + file.groupId }
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove existing file", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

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
                onClick = {
                    if (isEditing && onSaveEdit != null) {
                        onSaveEdit(
                            title, subject, track, course, description, contentBody,
                            fileName, externalUrl, removedGroupIds, attachments, keptExisting
                        )
                    } else {
                        onPublish(title, subject, track, course, description, contentBody, fileName, externalUrl, attachments)
                    }
                },
                enabled = !loadingExisting && title.trim().length >= 2 && (contentBody.trim().length >= 2 || totalFileCount > 0),
                modifier = Modifier.testTag("publish_material_submit_button")
            ) {
                Text(if (isEditing) "Save Changes" else "Publish")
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
