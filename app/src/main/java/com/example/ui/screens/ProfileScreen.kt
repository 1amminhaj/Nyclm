package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppUpdateStatus
import com.example.data.EncodedImageResult
import com.example.data.FileExportHelper
import com.example.model.AppReleaseInfo
import com.example.model.CenterTrack
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.AppVersionSectionCard
import com.example.ui.components.CenterTrackMultiSelector
import com.example.ui.components.ProfilePhotoSurface
import com.example.ui.components.PublishAppUpdateDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.TrackBadge
import com.example.ui.components.UniqueIdBadge
import com.example.ui.theme.CrestGoldContainer
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.StatusError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProfileScreen(
    profile: UserProfile,
    onUpdateProfile: (String, CenterTrack, String, String, String, String) -> Unit,
    onUpdatePhoto: (EncodedImageResult) -> Unit,
    onCopiedId: () -> Unit,
    onOpenDocs: () -> Unit,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
    updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
    latestRelease: AppReleaseInfo? = null,
    onCheckForUpdates: () -> Unit = {},
    onStartAppUpdate: (AppReleaseInfo) -> Unit = {},
    onInstallAppUpdate: (AppReleaseInfo, File) -> Unit = { _, _ -> },
    onOpenUpdateInBrowser: (String) -> Unit = {},
    onFetchGitHubRelease: suspend () -> Result<AppReleaseInfo?> = { Result.success(null) },
    onPublishAppRelease: (Long, String, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditDialog by remember { mutableStateOf(false) }
    var showPublishUpdateDialog by remember { mutableStateOf(false) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val result = withContext(Dispatchers.IO) {
                    FileExportHelper.encodeImageUriForCloud(
                        context = context,
                        uri = uri,
                        subfolder = "profile_photos",
                        maxDimension = 300,
                        initialQuality = 74,
                        maxBase64Chars = 120_000
                    )
                }
                isProcessingPhoto = false
                result
                    .onSuccess { onUpdatePhoto(it) }
                    .onFailure { onMessage(it.localizedMessage ?: "Failed to process profile photo.") }
            }
        }
    }

    val hasPhoto = profile.photoBase64.isNotBlank() || profile.photoLocalUri.isNotBlank()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        ProfilePhotoSurface(
                            displayName = profile.displayName,
                            photoBase64 = profile.photoBase64,
                            photoLocalPath = profile.photoLocalUri,
                            modifier = Modifier.size(96.dp),
                            shape = CircleShape
                        )
                        IconButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhoto,
                            modifier = Modifier.testTag("profile_photo_camera_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(RoyalNavy)
                                    .border(2.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isProcessingPhoto) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.AddAPhoto,
                                        contentDescription = if (hasPhoto) "Change profile photo" else "Add profile photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingPhoto,
                        modifier = Modifier.testTag("profile_change_photo_button")
                    ) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                isProcessingPhoto -> "Uploading..."
                                hasPhoto -> "Change Photo (ID Card)"
                                else -> "Add Photo for ID Card"
                            }
                        )
                    }
                    Text(
                        profile.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrackBadge(profile.track)
                        StatusPill(
                            text = profile.roleEnum.label,
                            containerColor = CrestGoldContainer,
                            contentColor = androidx.compose.ui.graphics.Color(0xFF5A3E00)
                        )
                    }
                    UniqueIdBadge(uniqueId = profile.uniqueId, onCopied = onCopiedId)
                    Text(
                        profile.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Academic & Contact Details", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                    DetailLine("Center Section", profile.trackEnum.label)
                    DetailLine("Course / Class", profile.courseOrClass)
                    DetailLine("Batch Timing", profile.batch)
                    DetailLine("Phone", profile.phone.ifBlank { "Not added" })
                    DetailLine("Guardian", profile.guardianName.ifBlank { "Not added" })
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenDocs,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.FolderShared, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Documents")
                }
                FilledTonalButton(
                    onClick = onOpenDocs,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ID & Certs")
                }
            }
        }

        item {
            AppVersionSectionCard(
                status = updateStatus,
                latestRelease = latestRelease,
                isAdmin = profile.roleEnum == UserRole.ADMIN,
                onCheckForUpdates = onCheckForUpdates,
                onStartDownload = onStartAppUpdate,
                onInstallApk = onInstallAppUpdate,
                onOpenBrowser = onOpenUpdateInBrowser,
                onOpenAdminPublish = { showPublishUpdateDialog = true }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile.displayName) }
        var track by remember { mutableStateOf(profile.trackEnum) }
        var course by remember { mutableStateOf(profile.courseOrClass) }
        var batch by remember { mutableStateOf(profile.batch) }
        var phone by remember { mutableStateOf(profile.phone) }
        var guardian by remember { mutableStateOf(profile.guardianName) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CenterTrackMultiSelector(
                        selectedTrack = track,
                        onTrackChanged = { track = it }
                    )
                    OutlinedTextField(name, { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(course, { course = it }, label = { Text("Course / Class") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(batch, { batch = it }, label = { Text("Batch Timing") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(guardian, { guardian = it }, label = { Text("Guardian Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(name, track, course, batch, phone, guardian)
                        showEditDialog = false
                    },
                    enabled = name.trim().length >= 2
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPublishUpdateDialog && profile.roleEnum == UserRole.ADMIN) {
        PublishAppUpdateDialog(
            currentRelease = latestRelease,
            onFetchFromGitHub = onFetchGitHubRelease,
            onPublish = onPublishAppRelease,
            onDismiss = { showPublishUpdateDialog = false },
            onMessage = onMessage
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
