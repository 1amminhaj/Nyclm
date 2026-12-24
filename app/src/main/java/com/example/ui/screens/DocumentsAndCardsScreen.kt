package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CopiedLocalFile
import com.example.data.EncodedImageResult
import com.example.data.FileExportHelper
import com.example.model.CenterTrack
import com.example.model.CertificateRecord
import com.example.model.DocStatus
import com.example.model.DocType
import com.example.model.StudentDocument
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NyclmLogoEmblem
import com.example.ui.components.ProfilePhotoSurface
import com.example.ui.components.StatusPill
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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DocumentsAndCardsScreen(
    profile: UserProfile,
    documents: List<StudentDocument>,
    certificates: List<CertificateRecord>,
    onUploadDocument: (DocType, String, CopiedLocalFile, String) -> Unit,
    onUpdatePhoto: (EncodedImageResult) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var uploadTarget by remember { mutableStateOf<DocType?>(null) }
    var pendingCertPdf by remember { mutableStateOf<CertificateRecord?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val studentPhotoPath = remember(documents, profile.photoLocalUri) {
        profile.photoLocalUri.takeIf { it.isNotBlank() && File(it).exists() }
            ?: documents.firstOrNull { it.docTypeEnum == DocType.PHOTO }?.localFilePath?.takeIf { it.isNotBlank() }
    }

    val idCardPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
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
                isProcessingPhoto = false
                res
                    .onSuccess { onUpdatePhoto(it) }
                    .onFailure { onMessage(it.localizedMessage ?: "Failed to update ID card photo.") }
            }
        }
    }

    val saveIdCardLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            FileExportHelper.writeIdCardPdfToUri(context, uri, profile, studentPhotoPath)
                .onSuccess { onMessage("Digital ID Card PDF saved!") }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to save ID Card.") }
        }
    }

    val saveCertLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val cert = pendingCertPdf
        pendingCertPdf = null
        if (uri != null && cert != null) {
            FileExportHelper.writeCertificatePdfToUri(context, uri, cert)
                .onSuccess { onMessage("Certificate PDF saved!") }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to save Certificate.") }
        }
    }

    val myCertificates = remember(certificates, profile.userId) {
        certificates.filter { it.studentUid == profile.userId }
    }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Documents (${documents.size}/4)", maxLines = 1) },
                modifier = Modifier.testTag("tab_docs_vault")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("ID Card", maxLines = 1) },
                modifier = Modifier.testTag("tab_id_card")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Certs (${myCertificates.size})", maxLines = 1) },
                modifier = Modifier.testTag("tab_certificates")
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
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = RoyalNavyContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, RoyalNavy.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = RoyalNavy)
                                Column {
                                    Text(
                                        "Encrypted Private Document Vault",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = RoyalNavyDark
                                    )
                                    Text(
                                        "Only you and verified center admins can view your verification status. Aadhaar/APAAR numbers are masked automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(DocType.entries, key = { it.name }) { docType ->
                        val doc = documents.firstOrNull { it.docTypeEnum == docType }
                        DocumentSlotCard(
                            docType = docType,
                            uploadedDoc = doc,
                            onUpload = { uploadTarget = docType }
                        )
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        DigitalIdCardPreview(
                            profile = profile,
                            photoPath = studentPhotoPath
                        )
                    }
                    item {
                        val hasPhoto = profile.photoBase64.isNotBlank() || !studentPhotoPath.isNullOrBlank()
                        OutlinedButton(
                            onClick = {
                                idCardPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhoto,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("id_card_change_photo_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isProcessingPhoto) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    isProcessingPhoto -> "Uploading Photo..."
                                    hasPhoto -> "Change Photo for ID Card"
                                    else -> "Add Photo for ID Card"
                                }
                            )
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                saveIdCardLauncher.launch("NYCLM_ID_${profile.uniqueId}.pdf")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("download_id_card_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Download Digital ID Card (PDF)")
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Tip: Your profile photo automatically appears here and inside the downloaded PDF ID card across devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!profile.trackEnum.includesComputer) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SaffronAmberContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "Completion certificates are primarily issued for Computer Center courses (DCA, ADCA, Tally, Python). Any certificates issued to your ID will appear below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SaffronAmberDark,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    if (myCertificates.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.WorkspacePremium,
                                title = "No certificates issued yet",
                                message = "Once you complete your Computer Center course and Admin verifies your documents & fees, your printable PDF Certificate will appear here."
                            )
                        }
                    } else {
                        items(myCertificates, key = { it.id }) { cert ->
                            CertificatePreviewCard(
                                cert = cert,
                                onDownload = {
                                    pendingCertPdf = cert
                                    saveCertLauncher.launch("NYCLM_Cert_${cert.certificateNo}.pdf")
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    uploadTarget?.let { docType ->
        UploadDocumentDialog(
            docType = docType,
            onDismiss = { uploadTarget = null },
            onSubmit = { idNumber, copied, notes, encodedPhoto ->
                onUploadDocument(docType, idNumber, copied, notes)
                if (docType == DocType.PHOTO && encodedPhoto != null) {
                    onUpdatePhoto(encodedPhoto)
                }
                uploadTarget = null
            },
            onMessage = onMessage
        )
    }
}

@Composable
private fun DocumentSlotCard(
    docType: DocType,
    uploadedDoc: StudentDocument?,
    onUpload: () -> Unit
) {
    val icon = when (docType) {
        DocType.AADHAAR -> Icons.Rounded.CreditCard
        DocType.APAAR -> Icons.Rounded.Badge
        DocType.PHOTO -> Icons.Rounded.Image
        DocType.RESULT -> Icons.Rounded.School
    }

    val (statusLabel, pillBg, pillFg) = when (uploadedDoc?.statusEnum) {
        DocStatus.VERIFIED -> Triple("Verified", MissionEmeraldContainer, MissionEmeraldDark)
        DocStatus.REJECTED -> Triple("Re-upload Needed", StatusErrorContainer, StatusError)
        DocStatus.PENDING -> Triple("Pending Review", CrestGoldContainer, Color(0xFF5A3E00))
        null -> Triple("Not Uploaded", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RoyalNavyContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = docType.label, tint = RoyalNavy, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(docType.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            docType.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                StatusPill(text = statusLabel, containerColor = pillBg, contentColor = pillFg)
            }

            if (uploadedDoc != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (docType == DocType.PHOTO && uploadedDoc.localFilePath.isNotBlank() && File(uploadedDoc.localFilePath).exists()) {
                            AsyncImage(
                                model = File(uploadedDoc.localFilePath),
                                contentDescription = "Uploaded student photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Icon(Icons.Rounded.FolderShared, contentDescription = null, tint = RoyalNavy)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                uploadedDoc.fileName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                if (uploadedDoc.maskedIdNumber.isNotBlank()) append("${uploadedDoc.maskedIdNumber} • ")
                                append(FileExportHelper.formatFileSize(uploadedDoc.fileSizeBytes))
                            }
                            Text(
                                meta,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (uploadedDoc.reviewerRemarks.isNotBlank()) {
                    Text(
                        text = "Admin Note: ${uploadedDoc.reviewerRemarks}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uploadedDoc.statusEnum == DocStatus.REJECTED) StatusError else MissionEmeraldDark
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FilledTonalButton(
                    onClick = onUpload,
                    modifier = Modifier.testTag("upload_doc_${docType.name.lowercase()}")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (uploadedDoc == null) "Upload ${docType.label}" else "Replace Document")
                }
            }
        }
    }
}

@Composable
private fun DigitalIdCardPreview(
    profile: UserProfile,
    photoPath: String?
) {
    val accent = when (profile.trackEnum) {
        CenterTrack.COMPUTER -> MissionEmerald
        CenterTrack.COACHING -> SaffronAmber
        CenterTrack.BOTH -> RoyalNavy
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        border = BorderStroke(2.dp, RoyalNavy)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(RoyalNavyDark, RoyalNavy)))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NyclmLogoEmblem(size = 54.dp)
                    Column {
                        Text(
                            text = "NATIONAL YOUTH COMPUTER",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "LITERACY MISSION & COACHING CENTER",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFE082)
                        )
                        Text(
                            text = "${profile.trackEnum.label.uppercase()} • ID CARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD6E2FF)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(accent)
            )
            // Body
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFF))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfilePhotoSurface(
                    displayName = profile.displayName,
                    photoBase64 = profile.photoBase64,
                    photoLocalPath = photoPath,
                    shape = RoundedCornerShape(12.dp),
                    borderColor = accent,
                    modifier = Modifier.size(width = 88.dp, height = 108.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        profile.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = RoyalNavyDark,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = profile.uniqueId,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                    IdFieldRow("Course", profile.courseOrClass)
                    IdFieldRow("Batch", profile.batch)
                    IdFieldRow("Role", profile.roleEnum.label)
                    if (profile.phone.isNotBlank()) IdFieldRow("Phone", profile.phone)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(CrestGold)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Session 2026–2027 • Portal Verified",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = MissionEmerald, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun IdFieldRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF5B6580),
            modifier = Modifier.width(50.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF111936),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CertificatePreviewCard(
    cert: CertificateRecord,
    onDownload: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(2.dp, CrestGold),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.nyclm_logo),
                contentDescription = "NYCLM emblem",
                modifier = Modifier.size(56.dp)
            )
            Text(
                "CERTIFICATE OF COMPLETION",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MissionEmeraldDark,
                fontWeight = FontWeight.Bold
            )
            Text(
                cert.studentName,
                style = MaterialTheme.typography.headlineSmall,
                color = RoyalNavyDark,
                fontWeight = FontWeight.Bold
            )
            Text(
                cert.courseName,
                style = MaterialTheme.typography.titleMedium,
                color = MissionEmerald
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(cert.duration, RoyalNavyContainer, RoyalNavyDark)
                StatusPill("Grade ${cert.grade} (${cert.percentage}%)", MissionEmeraldContainer, MissionEmeraldDark)
            }
            Text(
                "Cert No: ${cert.certificateNo} • Issued ${cert.issueDate}",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF4B556D)
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onDownload,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Download Certificate (PDF)")
            }
        }
    }
}

@Composable
private fun UploadDocumentDialog(
    docType: DocType,
    onDismiss: () -> Unit,
    onSubmit: (String, CopiedLocalFile, String, EncodedImageResult?) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rawIdNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var copiedFile by remember { mutableStateOf<CopiedLocalFile?>(null) }
    var encodedPhoto by remember { mutableStateOf<EncodedImageResult?>(null) }
    var isEncoding by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isEncoding = true
                val copiedRes = withContext(Dispatchers.IO) {
                    FileExportHelper.copyUriToInternalVault(context, uri, docType.name.lowercase())
                }
                copiedRes
                    .onSuccess { copiedFile = it }
                    .onFailure { onMessage(it.localizedMessage ?: "Failed to read image.") }

                if (docType == DocType.PHOTO) {
                    val encodedRes = withContext(Dispatchers.IO) {
                        FileExportHelper.encodeImageUriForCloud(
                            context = context,
                            uri = uri,
                            subfolder = "profile_photos",
                            maxDimension = 300,
                            initialQuality = 74,
                            maxBase64Chars = 120_000
                        )
                    }
                    encodedRes
                        .onSuccess { encodedPhoto = it }
                        .onFailure { onMessage(it.localizedMessage ?: "Could not optimize photo for ID card.") }
                }
                isEncoding = false
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            FileExportHelper.copyUriToInternalVault(context, uri, docType.name.lowercase())
                .onSuccess { copiedFile = it }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to read file.") }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload ${docType.label}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    docType.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (docType.requiresIdNumber) {
                    OutlinedTextField(
                        value = rawIdNumber,
                        onValueChange = { rawIdNumber = it },
                        label = {
                            Text(if (docType == DocType.AADHAAR) "Aadhaar Number (masked on save)" else "APAAR / ABC ID Number")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (docType == DocType.PHOTO) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(copiedFile?.fileName ?: "Pick Photo from Gallery")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Photo", maxLines = 1) }
                        OutlinedButton(
                            onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("PDF/File", maxLines = 1) }
                    }
                }
                if (copiedFile != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MissionEmeraldContainer.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = "Ready: ${copiedFile!!.fileName} (${FileExportHelper.formatFileSize(copiedFile!!.sizeBytes)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MissionEmeraldDark,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Optional Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { copiedFile?.let { onSubmit(rawIdNumber, it, notes, encodedPhoto) } },
                enabled = copiedFile != null && !isEncoding
            ) {
                Text(if (isEncoding) "Preparing..." else "Submit for Verification")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
