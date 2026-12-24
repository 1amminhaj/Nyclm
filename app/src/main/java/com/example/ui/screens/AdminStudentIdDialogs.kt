package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EncodedImageResult
import com.example.data.FileExportHelper
import com.example.model.CenterTrack
import com.example.model.IdStatus
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.generateUniqueInstituteId
import com.example.ui.components.CenterTrackMultiSelector
import com.example.ui.components.ProfilePhotoSurface
import com.example.ui.theme.MissionEmerald
import com.example.ui.theme.MissionEmeraldContainer
import com.example.ui.theme.MissionEmeraldDark
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyContainer
import com.example.ui.theme.RoyalNavyDark
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CreateStudentIdDialog(
    onDismiss: () -> Unit,
    onCreate: (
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
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var track by remember { mutableStateOf(CenterTrack.COMPUTER) }
    var uniqueId by remember { mutableStateOf(generateUniqueInstituteId(CenterTrack.COMPUTER, UserRole.STUDENT)) }
    var customIdEdited by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("ADCA Diploma") }
    var batch by remember { mutableStateOf("Morning 8 AM") }
    var phone by remember { mutableStateOf("") }
    var guardian by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var encodedPhoto by remember { mutableStateOf<EncodedImageResult?>(null) }
    var isEncodingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isEncodingPhoto = true
                val res = withContext(Dispatchers.IO) {
                    FileExportHelper.encodeImageUriForCloud(
                        context = context,
                        uri = uri,
                        subfolder = "profile_photos",
                        maxDimension = 300,
                        initialQuality = 74,
                        maxBase64Chars = 120_000
                    )
                }
                isEncodingPhoto = false
                res
                    .onSuccess { encodedPhoto = it }
                    .onFailure { onMessage(it.localizedMessage ?: "Could not process student photo.") }
            }
        }
    }

    val isValid = name.trim().length >= 2 &&
        uniqueId.trim().length >= 4 &&
        course.trim().isNotEmpty() &&
        batch.trim().isNotEmpty() &&
        !isEncodingPhoto

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Student & Create ID") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoyalNavyContainer.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "No email ID is required. The student immediately gets an official NYCLM ID card for attendance, fees, and certificates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RoyalNavyDark,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Optional Student Photo picker
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfilePhotoSurface(
                        displayName = name.ifBlank { "NY" },
                        photoBase64 = encodedPhoto?.base64.orEmpty(),
                        photoLocalPath = encodedPhoto?.localPath,
                        modifier = Modifier.size(62.dp),
                        shape = CircleShape
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isEncodingPhoto,
                            modifier = Modifier.testTag("create_student_pick_photo_button")
                        ) {
                            if (isEncodingPhoto) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    isEncodingPhoto -> "Optimizing..."
                                    encodedPhoto != null -> "Change Photo"
                                    else -> "Add ID Photo (Optional)"
                                },
                                maxLines = 1
                            )
                        }
                        if (encodedPhoto != null) {
                            TextButton(
                                onClick = { encodedPhoto = null }
                            ) { Text("Remove photo", color = StatusError) }
                        }
                    }
                }

                CenterTrackMultiSelector(
                    selectedTrack = track,
                    onTrackChanged = { next ->
                        track = next
                        if (!customIdEdited) {
                            uniqueId = generateUniqueInstituteId(next, UserRole.STUDENT)
                        }
                        course = when (next) {
                            CenterTrack.COACHING -> if (course == "ADCA Diploma" || course == "ADCA + Class 10") "Class 10 Coaching" else course
                            CenterTrack.COMPUTER -> if (course == "Class 10 Coaching" || course == "ADCA + Class 10") "ADCA Diploma" else course
                            CenterTrack.BOTH -> if (course == "ADCA Diploma" || course == "Class 10 Coaching") "ADCA + Class 10" else course
                        }
                    }
                )

                // Unique ID with regenerate button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = uniqueId,
                        onValueChange = {
                            customIdEdited = true
                            uniqueId = it.uppercase().take(40)
                        },
                        label = { Text("Student Unique ID *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("create_student_id_input")
                    )
                    IconButton(
                        onClick = {
                            customIdEdited = false
                            uniqueId = generateUniqueInstituteId(track, UserRole.STUDENT)
                        },
                        modifier = Modifier.testTag("create_student_regen_id_button")
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Generate new student ID",
                            tint = RoyalNavy
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Student Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_student_name_input")
                )
                OutlinedTextField(
                    value = course,
                    onValueChange = { course = it },
                    label = {
                        Text(
                            when (track) {
                                CenterTrack.COMPUTER -> "Course (e.g. ADCA, DCA) *"
                                CenterTrack.COACHING -> "Class / Subject *"
                                CenterTrack.BOTH -> "Course & Class (e.g. ADCA + Class 10) *"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = batch,
                    onValueChange = { batch = it },
                    label = { Text("Batch Timing *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(24) },
                    label = { Text("Phone Number (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guardian,
                    onValueChange = { guardian = it.take(100) },
                    label = { Text("Guardian Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(160) },
                    label = { Text("Email ID (Optional — leave blank if none)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name, uniqueId, track, course, batch, phone, guardian, email, encodedPhoto
                    )
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy),
                modifier = Modifier.testTag("confirm_create_student_id_button")
            ) {
                Text("Create ID")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Suppress("DEPRECATION")
@Composable
fun ManageStudentIdDialog(
    target: UserProfile,
    isSelf: Boolean,
    onDismiss: () -> Unit,
    onSave: (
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
    onDelete: () -> Unit,
    onExportIdCard: (UserProfile) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var displayName by remember(target.userId) { mutableStateOf(target.displayName) }
    var uniqueId by remember(target.userId) { mutableStateOf(target.uniqueId) }
    var email by remember(target.userId) { mutableStateOf(target.email) }
    var selectedRole by remember(target.userId) { mutableStateOf(target.roleEnum) }
    var selectedTrack by remember(target.userId) { mutableStateOf(target.trackEnum) }
    var course by remember(target.userId) { mutableStateOf(target.courseOrClass) }
    var batch by remember(target.userId) { mutableStateOf(target.batch) }
    var phone by remember(target.userId) { mutableStateOf(target.phone) }
    var guardian by remember(target.userId) { mutableStateOf(target.guardianName) }
    var idStatus by remember(target.userId) { mutableStateOf(target.idStatusEnum) }

    var newPhoto by remember(target.userId) { mutableStateOf<EncodedImageResult?>(null) }
    var removePhoto by remember(target.userId) { mutableStateOf(false) }
    var isEncodingPhoto by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isEncodingPhoto = true
                val res = withContext(Dispatchers.IO) {
                    FileExportHelper.encodeImageUriForCloud(
                        context = context,
                        uri = uri,
                        subfolder = "profile_photos",
                        maxDimension = 300,
                        initialQuality = 74,
                        maxBase64Chars = 120_000
                    )
                }
                isEncodingPhoto = false
                res.onSuccess {
                    newPhoto = it
                    removePhoto = false
                }.onFailure {
                    onMessage(it.localizedMessage ?: "Failed to process photo.")
                }
            }
        }
    }

    val previewPhotoBase64 = when {
        newPhoto != null -> newPhoto!!.base64
        removePhoto -> ""
        else -> target.photoBase64
    }
    val previewPhotoPath = when {
        newPhoto != null -> newPhoto!!.localPath
        removePhoto -> null
        else -> target.photoLocalUri
    }
    val hasPhoto = previewPhotoBase64.isNotBlank() || !previewPhotoPath.isNullOrBlank()

    val previewProfile = target.copy(
        displayName = displayName.trim().ifBlank { target.displayName },
        uniqueId = uniqueId.trim().uppercase().ifBlank { target.uniqueId },
        email = email.trim(),
        role = if (target.createdByAdmin) UserRole.STUDENT.name else selectedRole.name,
        track = selectedTrack.name,
        courseOrClass = course.trim().ifBlank { target.courseOrClass },
        batch = batch.trim().ifBlank { target.batch },
        phone = phone.trim(),
        guardianName = guardian.trim(),
        idStatus = idStatus.name,
        photoBase64 = previewPhotoBase64,
        photoLocalUri = previewPhotoPath.orEmpty()
    )

    val canSave = displayName.trim().length >= 2 &&
        uniqueId.trim().length >= 4 &&
        course.trim().isNotEmpty() &&
        batch.trim().isNotEmpty() &&
        !isEncodingPhoto

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Student ID") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Photo + Quick PDF ID Card actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfilePhotoSurface(
                        displayName = displayName.ifBlank { target.displayName },
                        photoBase64 = previewPhotoBase64,
                        photoLocalPath = previewPhotoPath,
                        modifier = Modifier.size(64.dp),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isEncodingPhoto
                        ) {
                            if (isEncodingPhoto) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasPhoto) "Change Photo" else "Add Photo", maxLines = 1)
                        }
                        if (hasPhoto) {
                            TextButton(
                                onClick = {
                                    newPhoto = null
                                    removePhoto = true
                                }
                            ) { Text("Remove photo", color = StatusError) }
                        }
                    }
                }

                // Export ID Card PDF right from Manage dialog
                OutlinedButton(
                    onClick = { onExportIdCard(previewProfile) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manage_export_id_pdf_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Download ID Card (PDF)")
                }

                // Editable Unique ID + Regenerate + Copy
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedTextField(
                        value = uniqueId,
                        onValueChange = { uniqueId = it.uppercase().take(40) },
                        label = { Text("Unique ID *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manage_student_id_input")
                    )
                    IconButton(
                        onClick = {
                            uniqueId = generateUniqueInstituteId(
                                selectedTrack,
                                if (target.createdByAdmin) UserRole.STUDENT else selectedRole
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate ID", tint = RoyalNavy)
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(uniqueId.trim()))
                            onMessage("ID copied: ${uniqueId.trim()}")
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ID", tint = RoyalNavy)
                    }
                }

                // ID Status toggle
                Text("ID Status", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IdStatus.entries.forEach { st ->
                        val selected = idStatus == st
                        val bg = when {
                            selected && st == IdStatus.ACTIVE -> MissionEmeraldContainer
                            selected && st == IdStatus.SUSPENDED -> StatusErrorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = when {
                            selected && st == IdStatus.ACTIVE -> MissionEmeraldDark
                            selected && st == IdStatus.SUSPENDED -> StatusError
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val borderCol = when {
                            selected && st == IdStatus.ACTIVE -> MissionEmerald
                            selected && st == IdStatus.SUSPENDED -> StatusError
                            else -> Color.Transparent
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { idStatus = st }
                                .testTag("manage_id_status_${st.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            border = BorderStroke(1.dp, borderCol)
                        ) {
                            Text(
                                text = st.label,
                                color = fg,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp)
                            )
                        }
                    }
                }

                // Role selector (only for signed-in Google accounts)
                if (!target.createdByAdmin) {
                    Text("Role", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserRole.entries.forEach { role ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedRole = role },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedRole == role) RoyalNavy else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    role.label,
                                    color = if (selectedRole == role) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            "Admin-created student ID (no email login required).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                CenterTrackMultiSelector(
                    selectedTrack = selectedTrack,
                    onTrackChanged = { selectedTrack = it }
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = course,
                    onValueChange = { course = it },
                    label = { Text("Course / Class *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = batch,
                    onValueChange = { batch = it },
                    label = { Text("Batch Timing *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(24) },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guardian,
                    onValueChange = { guardian = it.take(100) },
                    label = { Text("Guardian Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(160) },
                    label = { Text("Email ID (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isSelf) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_delete_student_id_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Student ID")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        displayName,
                        uniqueId,
                        email,
                        if (target.createdByAdmin) UserRole.STUDENT else selectedRole,
                        selectedTrack,
                        course,
                        batch,
                        phone,
                        guardian,
                        idStatus,
                        newPhoto,
                        removePhoto
                    )
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy),
                modifier = Modifier.testTag("manage_save_student_id_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ID ${target.uniqueId}?") },
            text = {
                Text(
                    "Remove ${target.displayName}'s profile and ID from the portal? Existing attendance or fee records will stay in history.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Delete ID") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
