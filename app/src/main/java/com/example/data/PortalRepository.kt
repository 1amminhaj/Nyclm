package com.example.data

import android.content.Context
import android.util.Base64
import com.example.R
import com.example.model.Announcement
import com.example.model.AnnouncementCategory
import com.example.model.AnnouncementPriority
import com.example.model.AppReleaseInfo
import com.example.model.Assignment
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.model.CenterTrack
import com.example.model.CertificateRecord
import com.example.model.ChatMessage
import com.example.model.ChatPresence
import com.example.model.ChatSettings
import com.example.model.DocStatus
import com.example.model.DocType
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.IdStatus
import com.example.model.MaterialAttachment
import com.example.model.MaterialAttachmentChunk
import com.example.model.PaymentMethod
import com.example.model.StudentDocument
import com.example.model.StudyMaterial
import com.example.model.Submission
import com.example.model.SubmissionStatus
import com.example.model.TrackFilter
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.generateCertificateNumber
import com.example.model.generateOfflineStudentDocId
import com.example.model.generateReceiptNumber
import com.example.model.generateUniqueInstituteId
import com.example.model.maskSensitiveNumber
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PortalRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.handleFlowErrors(
        operationType: OperationType,
        path: String,
        ownerUid: String
    ): Flow<T> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == ownerUid) {
            handleFirestoreError(fsError ?: error, operationType, path)
        }
        throw (fsError ?: error)
    }

    // --- USER PROFILE & STAFF ---

    fun observeMyProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFlowErrors(OperationType.GET, path, uid)
        )
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .handleFlowErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createInitialProfile(
        displayName: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String
    ): Result<UserProfile> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser ?: error("Not signed in")
            val email = user.email?.takeIf { it.isNotBlank() } ?: "$uid@nyclm.local"
            val isBootstrappedAdmin = user.isEmailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            val assignedRole = if (isBootstrappedAdmin) UserRole.ADMIN else UserRole.STUDENT
            val uniqueId = generateUniqueInstituteId(track, assignedRole)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val cleanName = displayName.trim().take(100)
            val cleanCourse = courseOrClass.trim().take(80)
            val cleanBatch = batch.trim().take(60)
            require(cleanName.length >= 2) { "Full name must be at least 2 characters." }
            require(cleanCourse.isNotEmpty()) { "Please enter your course or class." }
            require(cleanBatch.isNotEmpty()) { "Please enter your batch timing." }

            val payload = mapOf(
                "userId" to uid,
                "uniqueId" to uniqueId,
                "displayName" to cleanName,
                "email" to email.take(160),
                "role" to assignedRole.name,
                "track" to track.name,
                "courseOrClass" to cleanCourse,
                "batch" to cleanBatch,
                "phone" to phone.trim().take(24).ifBlank { null },
                "guardianName" to guardianName.trim().take(100).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    uniqueId = uniqueId,
                    displayName = cleanName,
                    email = email,
                    role = assignedRole.name,
                    track = track.name,
                    courseOrClass = cleanCourse,
                    batch = cleanBatch,
                    phone = phone.trim().take(24),
                    guardianName = guardianName.trim().take(100)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMyProfile(
        displayName: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val cleanName = displayName.trim().take(100)
            require(cleanName.length >= 2) { "Full name must be at least 2 characters." }
            val payload = mapOf(
                "displayName" to cleanName,
                "track" to track.name,
                "courseOrClass" to courseOrClass.trim().ifBlank { "General" }.take(80),
                "batch" to batch.trim().ifBlank { "Regular" }.take(60),
                "phone" to phone.trim().take(24),
                "guardianName" to guardianName.trim().take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMyProfilePhoto(encoded: EncodedImageResult): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "photoLocalUri" to encoded.localPath.take(500),
                    "photoBase64" to encoded.base64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserRoleAndTrack(
        targetUid: String,
        newRole: UserRole,
        newTrack: CenterTrack,
        newBatch: String
    ): Result<Unit> {
        var docPath = "users/$targetUid"
        return try {
            val adminUid = requireUserId()
            require(targetUid.isNotBlank()) { "Target user ID required." }
            val batch = db.batch()
            val userRef = db.collection("users").document(targetUid)
            docPath = userRef.path
            batch.update(
                userRef,
                mapOf(
                    "role" to newRole.name,
                    "track" to newTrack.name,
                    "batch" to newBatch.trim().ifBlank { "Regular" }.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val staffRef = db.collection("staff").document(targetUid)
            if (newRole == UserRole.TEACHER || newRole == UserRole.ADMIN) {
                batch.set(
                    staffRef,
                    mapOf(
                        "userId" to targetUid,
                        "role" to newRole.name,
                        "assignedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(staffRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createStudentByAdmin(
        displayName: String,
        uniqueId: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String,
        email: String,
        photo: EncodedImageResult?
    ): Result<UserProfile> {
        var docPath = "users/unknown"
        return try {
            requireUserId()
            val cleanName = displayName.trim().take(100)
            val cleanUniqueId = uniqueId.trim().uppercase().take(40)
            val cleanCourse = courseOrClass.trim().take(80)
            val cleanBatch = batch.trim().take(60)
            val cleanPhone = phone.trim().take(24)
            val cleanGuardian = guardianName.trim().take(100)
            val cleanEmail = email.trim().take(160)

            require(cleanName.length >= 2) { "Student name must be at least 2 characters." }
            require(cleanUniqueId.length >= 4) { "Student ID must be at least 4 characters." }
            require(cleanCourse.isNotEmpty()) { "Please enter a course or class." }
            require(cleanBatch.isNotEmpty()) { "Please enter a batch timing." }

            val docId = generateOfflineStudentDocId()
            val docRef = db.collection("users").document(docId)
            docPath = docRef.path

            val payload = mapOf(
                "userId" to docId,
                "uniqueId" to cleanUniqueId,
                "displayName" to cleanName,
                "email" to cleanEmail,
                "role" to UserRole.STUDENT.name,
                "track" to track.name,
                "courseOrClass" to cleanCourse,
                "batch" to cleanBatch,
                "phone" to cleanPhone,
                "guardianName" to cleanGuardian,
                "photoLocalUri" to (photo?.localPath?.take(500) ?: ""),
                "photoBase64" to (photo?.base64 ?: ""),
                "idStatus" to IdStatus.ACTIVE.name,
                "createdByAdmin" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            Result.success(
                UserProfile(
                    id = docId,
                    userId = docId,
                    uniqueId = cleanUniqueId,
                    displayName = cleanName,
                    email = cleanEmail,
                    role = UserRole.STUDENT.name,
                    track = track.name,
                    courseOrClass = cleanCourse,
                    batch = cleanBatch,
                    phone = cleanPhone,
                    guardianName = cleanGuardian,
                    photoLocalUri = photo?.localPath?.take(500) ?: "",
                    photoBase64 = photo?.base64 ?: "",
                    idStatus = IdStatus.ACTIVE.name,
                    createdByAdmin = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserIdAndDetailsByAdmin(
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
    ): Result<Unit> {
        var docPath = "users/${target.userId}"
        return try {
            val adminUid = requireUserId()
            require(target.userId.isNotBlank()) { "Target student ID is required." }

            val cleanName = displayName.trim().take(100)
            val cleanUniqueId = uniqueId.trim().uppercase().take(40)
            val cleanCourse = courseOrClass.trim().ifBlank { "General" }.take(80)
            val cleanBatch = batch.trim().ifBlank { "Regular" }.take(60)
            val cleanPhone = phone.trim().take(24)
            val cleanGuardian = guardianName.trim().take(100)
            val cleanEmail = email.trim().take(160)

            require(cleanName.length >= 2) { "Full name must be at least 2 characters." }
            require(cleanUniqueId.length >= 4) { "Unique ID must be at least 4 characters." }

            val safeRole = if (target.createdByAdmin) UserRole.STUDENT else role
            val writeBatch = db.batch()
            val userRef = db.collection("users").document(target.userId)
            docPath = userRef.path

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "uniqueId" to cleanUniqueId,
                "email" to cleanEmail,
                "role" to safeRole.name,
                "track" to track.name,
                "courseOrClass" to cleanCourse,
                "batch" to cleanBatch,
                "phone" to cleanPhone,
                "guardianName" to cleanGuardian,
                "idStatus" to idStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when {
                newPhoto != null -> {
                    updates["photoLocalUri"] = newPhoto.localPath.take(500)
                    updates["photoBase64"] = newPhoto.base64
                }
                removePhoto -> {
                    updates["photoLocalUri"] = ""
                    updates["photoBase64"] = ""
                }
            }
            writeBatch.update(userRef, updates)

            if (!target.createdByAdmin) {
                val staffRef = db.collection("staff").document(target.userId)
                if (safeRole == UserRole.TEACHER || safeRole == UserRole.ADMIN) {
                    writeBatch.set(
                        staffRef,
                        mapOf(
                            "userId" to target.userId,
                            "role" to safeRole.name,
                            "assignedBy" to adminUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    writeBatch.delete(staffRef)
                }
            }

            writeBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserByAdmin(targetUid: String): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            val adminUid = requireUserId()
            require(targetUid.isNotBlank()) { "Target ID is required." }
            require(targetUid != adminUid) { "You cannot delete your own active Admin profile." }
            val writeBatch = db.batch()
            writeBatch.delete(db.collection("users").document(targetUid))
            writeBatch.delete(db.collection("staff").document(targetUid))
            writeBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- VERIFICATION DOCUMENTS ---

    fun observeDocuments(studentUid: String): Flow<List<StudentDocument>> = flow {
        val uid = requireUserId()
        val path = "users/$studentUid/documents"
        emitAll(
            db.collection("users").document(studentUid).collection("documents")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudentDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFlowErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun uploadStudentDocument(
        profile: UserProfile,
        docType: DocType,
        rawIdNumber: String,
        copiedFile: CopiedLocalFile,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${profile.userId}/documents/${docType.name}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("documents").document(docType.name)
            docPath = docRef.path
            val existing = docRef.get().await()
            val masked = maskSensitiveNumber(rawIdNumber, docType)

            if (!existing.exists()) {
                val payload = mapOf(
                    "studentUid" to uid,
                    "studentUniqueId" to profile.uniqueId,
                    "docType" to docType.name,
                    "maskedIdNumber" to masked.ifBlank { null },
                    "fileName" to copiedFile.fileName.take(180),
                    "mimeType" to copiedFile.mimeType.take(100),
                    "fileSizeBytes" to copiedFile.sizeBytes.coerceAtLeast(0L),
                    "localFilePath" to copiedFile.localPath.take(500),
                    "notes" to notes.trim().take(500).ifBlank { null },
                    "status" to DocStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "maskedIdNumber" to masked,
                    "fileName" to copiedFile.fileName.take(180),
                    "mimeType" to copiedFile.mimeType.take(100),
                    "fileSizeBytes" to copiedFile.sizeBytes.coerceAtLeast(0L),
                    "localFilePath" to copiedFile.localPath.take(500),
                    "notes" to notes.trim().take(500),
                    "status" to DocStatus.PENDING.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }

            if (docType == DocType.PHOTO) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "photoLocalUri" to copiedFile.localPath.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviewStudentDocument(
        studentUid: String,
        docType: DocType,
        status: DocStatus,
        remarks: String
    ): Result<Unit> {
        val docPath = "users/$studentUid/documents/${docType.name}"
        return try {
            requireUserId()
            db.collection("users").document(studentUid)
                .collection("documents").document(docType.name)
                .update(
                    mapOf(
                        "status" to status.name,
                        "reviewerRemarks" to remarks.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- STUDY MATERIALS ---

    fun observeMaterials(): Flow<List<StudyMaterial>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("materials")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(StudyMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFlowErrors(OperationType.LIST, "materials", uid)
        )
    }

    suspend fun publishMaterial(
        author: UserProfile,
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        description: String,
        contentBody: String,
        fileName: String,
        externalUrl: String,
        attachments: List<PreparedUploadFile> = emptyList()
    ): Result<Unit> {
        var docPath = "materials"
        return try {
            val uid = requireUserId()
            val ref = db.collection("materials").document()
            docPath = ref.path
            val safeTitle = title.trim().take(140)
            require(safeTitle.length >= 2) { "Title must be at least 2 characters." }
            val safeBody = contentBody.trim().ifBlank {
                if (attachments.isNotEmpty()) "Attached files: ${attachments.joinToString(", ") { it.fileName }}"
                else ""
            }.take(20000)
            require(safeBody.length >= 2) { "Please add study notes content or attach a PDF/image." }

            val firstAttachmentName = attachments.firstOrNull()?.fileName.orEmpty()
            val safeFile = fileName.trim()
                .ifBlank { firstAttachmentName }
                .ifBlank { "${safeTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_")}.txt" }
                .take(140)

            val pdfCount = attachments.count { it.isPdf }
            val imgCount = attachments.count { it.isImage }
            val summary = buildList {
                if (pdfCount > 0) add(if (pdfCount == 1) "1 PDF" else "$pdfCount PDFs")
                if (imgCount > 0) add(if (imgCount == 1) "1 image" else "$imgCount images")
            }.joinToString(" • ").take(240)

            val payload = mapOf(
                "title" to safeTitle,
                "subject" to subject.trim().ifBlank { "General" }.take(80),
                "track" to track.name,
                "courseOrClass" to courseOrClass.trim().ifBlank { "All Batches" }.take(80),
                "description" to description.trim().ifBlank { safeTitle }.take(600),
                "contentBody" to safeBody,
                "fileName" to safeFile,
                "externalUrl" to externalUrl.trim().take(500).ifBlank { null },
                "attachmentCount" to attachments.size.toLong().coerceIn(0L, 10L),
                "attachmentSummary" to summary.ifBlank { null },
                "authorUid" to uid,
                "authorName" to author.displayName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()

            // Upload direct PDF/image attachments as raw-byte chunks (max 500 KB raw per doc ≈ 667 KB base64)
            val rawChunkSize = 500_000
            attachments.take(10).forEachIndexed { fileIdx, file ->
                val groupId = "att_${fileIdx}_${System.currentTimeMillis()}"
                val totalChunks = ((file.bytes.size + rawChunkSize - 1) / rawChunkSize).coerceIn(1, 6)
                for (chunkIdx in 0 until totalChunks) {
                    val start = chunkIdx * rawChunkSize
                    val end = minOf(start + rawChunkSize, file.bytes.size)
                    val slice = file.bytes.copyOfRange(start, end)
                    val chunkB64 = Base64.encodeToString(slice, Base64.NO_WRAP)
                    val chunkDocId = "${groupId}_c$chunkIdx"
                    val chunkRef = ref.collection("files").document(chunkDocId)
                    docPath = chunkRef.path
                    chunkRef.set(
                        mapOf(
                            "materialId" to ref.id,
                            "groupId" to groupId,
                            "fileName" to file.fileName.take(180),
                            "mimeType" to file.mimeType.take(100),
                            "sizeBytes" to file.sizeBytes.coerceIn(1L, 3_145_728L),
                            "chunkIndex" to chunkIdx.toLong(),
                            "chunkCount" to totalChunks.toLong(),
                            "dataBase64" to chunkB64,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun loadMaterialAttachments(materialId: String): Result<List<MaterialAttachment>> {
        val path = "materials/$materialId/files"
        return try {
            requireUserId()
            val snap = db.collection("materials").document(materialId).collection("files").get().await()
            val chunks = snap.toObjects(MaterialAttachmentChunk::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val grouped = chunks.groupBy { it.groupId }.values.mapNotNull { groupChunks ->
                val ordered = groupChunks.sortedBy { it.chunkIndex }
                val first = ordered.firstOrNull() ?: return@mapNotNull null
                val out = java.io.ByteArrayOutputStream()
                ordered.forEach { chunk ->
                    out.write(Base64.decode(chunk.dataBase64, Base64.DEFAULT))
                }
                MaterialAttachment(
                    groupId = first.groupId,
                    fileName = first.fileName,
                    mimeType = first.mimeType,
                    sizeBytes = if (first.sizeBytes > 0L) first.sizeBytes else out.size().toLong(),
                    bytes = out.toByteArray()
                )
            }
            Result.success(grouped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun updateMaterial(
        existing: StudyMaterial,
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        description: String,
        contentBody: String,
        fileName: String,
        externalUrl: String,
        removedGroupIds: Set<String> = emptySet(),
        newAttachments: List<PreparedUploadFile> = emptyList(),
        keptAttachments: List<MaterialAttachment> = emptyList()
    ): Result<Unit> {
        var docPath = "materials/${existing.id}"
        return try {
            requireUserId()
            require(existing.id.isNotBlank()) { "Study note ID is required." }
            val ref = db.collection("materials").document(existing.id)
            val safeTitle = title.trim().take(140)
            require(safeTitle.length >= 2) { "Title must be at least 2 characters." }

            val totalAttachments = (keptAttachments.size + newAttachments.size).coerceIn(0, 10)
            val allFileNames = keptAttachments.map { it.fileName } + newAttachments.map { it.fileName }
            val safeBody = contentBody.trim().ifBlank {
                if (allFileNames.isNotEmpty()) "Attached files: ${allFileNames.joinToString(", ")}"
                else ""
            }.take(20000)
            require(safeBody.length >= 2) { "Please add study notes content or attach a PDF/image." }

            val safeFile = fileName.trim()
                .ifBlank { allFileNames.firstOrNull().orEmpty() }
                .ifBlank { existing.fileName }
                .ifBlank { "${safeTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_")}.txt" }
                .take(140)

            val pdfCount = keptAttachments.count { it.isPdf } + newAttachments.count { it.isPdf }
            val imgCount = keptAttachments.count { it.isImage } + newAttachments.count { it.isImage }
            val summary = buildList {
                if (pdfCount > 0) add(if (pdfCount == 1) "1 PDF" else "$pdfCount PDFs")
                if (imgCount > 0) add(if (imgCount == 1) "1 image" else "$imgCount images")
            }.joinToString(" • ").take(240)

            // Delete removed attachment chunks first
            if (removedGroupIds.isNotEmpty()) {
                val snap = ref.collection("files").get().await()
                val toDelete = snap.documents.filter { doc ->
                    removedGroupIds.contains(doc.getString("groupId"))
                }
                toDelete.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            // Upload newly attached PDFs/images
            val rawChunkSize = 500_000
            newAttachments.take((10 - keptAttachments.size).coerceAtLeast(0)).forEachIndexed { fileIdx, file ->
                val groupId = "att_${fileIdx}_${System.currentTimeMillis()}"
                val totalChunks = ((file.bytes.size + rawChunkSize - 1) / rawChunkSize).coerceIn(1, 6)
                for (chunkIdx in 0 until totalChunks) {
                    val start = chunkIdx * rawChunkSize
                    val end = minOf(start + rawChunkSize, file.bytes.size)
                    val slice = file.bytes.copyOfRange(start, end)
                    val chunkB64 = Base64.encodeToString(slice, Base64.NO_WRAP)
                    val chunkDocId = "${groupId}_c$chunkIdx"
                    val chunkRef = ref.collection("files").document(chunkDocId)
                    docPath = chunkRef.path
                    chunkRef.set(
                        mapOf(
                            "materialId" to ref.id,
                            "groupId" to groupId,
                            "fileName" to file.fileName.take(180),
                            "mimeType" to file.mimeType.take(100),
                            "sizeBytes" to file.sizeBytes.coerceIn(1L, 3_145_728L),
                            "chunkIndex" to chunkIdx.toLong(),
                            "chunkCount" to totalChunks.toLong(),
                            "dataBase64" to chunkB64,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            docPath = ref.path
            ref.update(
                mapOf(
                    "title" to safeTitle,
                    "subject" to subject.trim().ifBlank { "General" }.take(80),
                    "track" to track.name,
                    "courseOrClass" to courseOrClass.trim().ifBlank { "All Batches" }.take(80),
                    "description" to description.trim().ifBlank { safeTitle }.take(600),
                    "contentBody" to safeBody,
                    "fileName" to safeFile,
                    "externalUrl" to externalUrl.trim().take(500),
                    "attachmentCount" to totalAttachments.toLong(),
                    "attachmentSummary" to summary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMaterial(materialId: String): Result<Unit> {
        val docPath = "materials/$materialId"
        return try {
            requireUserId()
            require(materialId.isNotBlank()) { "Study note ID is required." }
            val ref = db.collection("materials").document(materialId)
            val fileDocs = ref.collection("files").get().await().documents
            val allRefs = fileDocs.map { it.reference } + ref
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ASSIGNMENTS & SUBMISSIONS ---

    fun observeAssignments(): Flow<List<Assignment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("assignments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Assignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFlowErrors(OperationType.LIST, "assignments", uid)
        )
    }

    suspend fun createAssignment(
        author: UserProfile,
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        instructions: String,
        dueDateText: String,
        maxMarks: Long
    ): Result<Unit> {
        var docPath = "assignments"
        return try {
            val uid = requireUserId()
            val ref = db.collection("assignments").document()
            docPath = ref.path
            val safeTitle = title.trim().take(140)
            require(safeTitle.length >= 2) { "Title must be at least 2 characters." }
            val payload = mapOf(
                "title" to safeTitle,
                "subject" to subject.trim().ifBlank { "General" }.take(80),
                "track" to track.name,
                "courseOrClass" to courseOrClass.trim().ifBlank { "All Batches" }.take(80),
                "instructions" to instructions.trim().ifBlank { "Complete and upload your work before the due date." }.take(4000),
                "dueDateText" to dueDateText.trim().ifBlank { "31 Dec 2026" }.take(40),
                "maxMarks" to maxMarks.coerceIn(1L, 1000L),
                "authorUid" to uid,
                "authorName" to author.displayName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAssignment(assignmentId: String): Result<Int> {
        val docPath = "assignments/$assignmentId"
        return try {
            requireUserId()
            require(assignmentId.isNotBlank()) { "Assignment ID is required." }

            val linkedSubs = db.collection("submissions")
                .whereEqualTo("assignmentId", assignmentId)
                .get()
                .await()
                .documents

            val allRefs = linkedSubs.map { it.reference } + db.collection("assignments").document(assignmentId)
            allRefs.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            Result.success(linkedSubs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeSubmissions(isStaff: Boolean): Flow<List<Submission>> = flow {
        val uid = requireUserId()
        val query = if (isStaff) {
            db.collection("submissions")
        } else {
            db.collection("submissions").whereEqualTo("studentUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Submission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .handleFlowErrors(OperationType.LIST, "submissions", uid)
        )
    }

    suspend fun submitAssignment(
        student: UserProfile,
        assignment: Assignment,
        answerText: String,
        copiedFile: CopiedLocalFile?,
        externalLink: String
    ): Result<Unit> {
        val subId = "sub_${assignment.id}_${student.userId}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
        val docPath = "submissions/$subId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("submissions").document(subId)
            val existing = ref.get().await()
            val safeAnswer = answerText.trim().ifBlank { "Completed assignment file attached." }.take(6000)
            val fileName = (copiedFile?.fileName ?: "written_submission.txt").take(180)
            val resolvedTrack = if (assignment.track == "ALL") student.trackEnum.name else assignment.track

            if (!existing.exists()) {
                val payload = mapOf(
                    "assignmentId" to assignment.id,
                    "assignmentTitle" to assignment.title.take(140),
                    "track" to resolvedTrack,
                    "studentUid" to uid,
                    "studentUniqueId" to student.uniqueId,
                    "studentName" to student.displayName.take(100),
                    "answerText" to safeAnswer,
                    "fileName" to fileName,
                    "mimeType" to copiedFile?.mimeType?.take(100),
                    "fileSizeBytes" to copiedFile?.sizeBytes,
                    "localFilePath" to copiedFile?.localPath?.take(500),
                    "externalLink" to externalLink.trim().take(500).ifBlank { null },
                    "status" to SubmissionStatus.SUBMITTED.name,
                    "maxMarks" to assignment.maxMarks.coerceIn(1L, 1000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val payload = mapOf(
                    "answerText" to safeAnswer,
                    "fileName" to fileName,
                    "mimeType" to (copiedFile?.mimeType ?: "text/plain").take(100),
                    "fileSizeBytes" to (copiedFile?.sizeBytes ?: 0L),
                    "localFilePath" to (copiedFile?.localPath ?: "").take(500),
                    "externalLink" to externalLink.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun gradeSubmission(
        submission: Submission,
        graderName: String,
        marksObtained: Long,
        feedback: String
    ): Result<Unit> {
        val docPath = "submissions/${submission.id}"
        return try {
            requireUserId()
            val boundedMarks = marksObtained.coerceIn(0L, submission.maxMarks)
            db.collection("submissions").document(submission.id)
                .update(
                    mapOf(
                        "status" to SubmissionStatus.GRADED.name,
                        "marksObtained" to boundedMarks,
                        "feedback" to feedback.trim().take(1000),
                        "gradedByName" to graderName.trim().ifBlank { "Faculty" }.take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- ATTENDANCE ---

    fun observeAttendance(isStaff: Boolean): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        val query = if (isStaff) {
            db.collection("attendance")
        } else {
            db.collection("attendance").whereEqualTo("studentUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .handleFlowErrors(OperationType.LIST, "attendance", uid)
        )
    }

    suspend fun markAttendance(
        marker: UserProfile,
        student: UserProfile,
        dateKey: String,
        status: AttendanceStatus,
        remarks: String = ""
    ): Result<Unit> {
        val recordId = "${dateKey}_${student.userId}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
        val docPath = "attendance/$recordId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("attendance").document(recordId)
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "studentUid" to student.userId,
                    "studentUniqueId" to student.uniqueId,
                    "studentName" to student.displayName.take(100),
                    "track" to student.trackEnum.name,
                    "batch" to student.batch.ifBlank { "Regular" }.take(60),
                    "dateKey" to dateKey,
                    "status" to status.name,
                    "markedByUid" to uid,
                    "markedByName" to marker.displayName.take(100),
                    "remarks" to remarks.trim().take(240).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                ref.update(
                    mapOf(
                        "status" to status.name,
                        "remarks" to remarks.trim().take(240),
                        "markedByUid" to uid,
                        "markedByName" to marker.displayName.take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS ---

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("announcements")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFlowErrors(OperationType.LIST, "announcements", uid)
        )
    }

    suspend fun postAnnouncement(
        author: UserProfile,
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority,
        shareToChat: Boolean = true
    ): Result<Unit> {
        var docPath = "announcements"
        return try {
            val uid = requireUserId()
            val ref = db.collection("announcements").document()
            docPath = ref.path
            val safeTitle = title.trim().take(140)
            require(safeTitle.length >= 2) { "Title must be at least 2 characters." }
            val safeBody = body.trim().ifBlank { safeTitle }.take(2500)
            val payload = mapOf(
                "title" to safeTitle,
                "body" to safeBody,
                "category" to category.name,
                "track" to track.name,
                "priority" to priority.name,
                "authorUid" to uid,
                "authorName" to author.displayName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shareToChat) {
                val batch = db.batch()
                batch.set(ref, payload)
                val chatRef = db.collection("coachingMessages").document()
                val chatPayload = mapOf(
                    "roomId" to "coaching",
                    "senderUid" to uid,
                    "senderName" to author.displayName.trim().ifBlank { "Admin" }.take(100),
                    "senderUniqueId" to author.uniqueId.take(40),
                    "senderRole" to author.roleEnum.name,
                    "text" to safeBody.take(2000),
                    "messageType" to "ANNOUNCEMENT",
                    "announcementTitle" to safeTitle,
                    "announcementPriority" to priority.name,
                    "announcementCategory" to category.name,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(chatRef, chatPayload)
                batch.commit().await()
            } else {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAnnouncement(
        announcementId: String,
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority
    ): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUserId()
            require(announcementId.isNotBlank()) { "Announcement ID is required." }
            val safeTitle = title.trim().take(140)
            require(safeTitle.length >= 2) { "Title must be at least 2 characters." }
            val safeBody = body.trim().ifBlank { safeTitle }.take(2500)
            db.collection("announcements").document(announcementId)
                .update(
                    mapOf(
                        "title" to safeTitle,
                        "body" to safeBody,
                        "category" to category.name,
                        "track" to track.name,
                        "priority" to priority.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUserId()
            require(announcementId.isNotBlank()) { "Announcement ID is required." }
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- TUITION FEES & PAYMENT HISTORY ---

    fun observeFees(isStaff: Boolean): Flow<List<FeePayment>> = flow {
        val uid = requireUserId()
        val query = if (isStaff) {
            db.collection("fees")
        } else {
            db.collection("fees").whereEqualTo("studentUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(FeePayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .handleFlowErrors(OperationType.LIST, "fees", uid)
        )
    }

    suspend fun submitStudentFeePayment(
        student: UserProfile,
        existingDue: FeePayment?,
        title: String,
        monthLabel: String,
        amountInr: Long,
        method: PaymentMethod,
        transactionRef: String,
        screenshot: EncodedImageResult? = null
    ): Result<Unit> {
        var docPath = "fees"
        return try {
            val uid = requireUserId()
            val cleanedRef = transactionRef.trim().take(120)
            val safeRef = when {
                method == PaymentMethod.CASH -> cleanedRef.ifBlank { "CASH-AT-COUNTER" }
                cleanedRef.length >= 4 -> cleanedRef
                screenshot != null -> "SCREENSHOT-ATTACHED"
                else -> error("Enter a valid transaction / UTR reference ID or attach a payment screenshot.")
            }
            if (existingDue != null) {
                val ref = db.collection("fees").document(existingDue.id)
                docPath = ref.path
                val updateMap = mutableMapOf<String, Any>(
                    "status" to FeeStatus.PENDING_VERIFICATION.name,
                    "paymentMethod" to method.name,
                    "transactionRef" to safeRef,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (screenshot != null) {
                    updateMap["screenshotFileName"] = screenshot.fileName.take(180)
                    updateMap["screenshotMimeType"] = screenshot.mimeType.take(100)
                    updateMap["screenshotBase64"] = screenshot.base64
                }
                ref.update(updateMap).await()
            } else {
                val ref = db.collection("fees").document()
                docPath = ref.path
                val payload = mapOf(
                    "studentUid" to uid,
                    "studentUniqueId" to student.uniqueId,
                    "studentName" to student.displayName.take(100),
                    "track" to student.trackEnum.name,
                    "title" to title.trim().ifBlank { "Monthly Tuition Fee" }.take(120),
                    "monthLabel" to monthLabel.trim().ifBlank { "Dec 2026" }.take(40),
                    "amountInr" to amountInr.coerceIn(1L, 500000L),
                    "status" to FeeStatus.PENDING_VERIFICATION.name,
                    "paymentMethod" to method.name,
                    "transactionRef" to safeRef,
                    "screenshotFileName" to screenshot?.fileName?.take(180),
                    "screenshotMimeType" to screenshot?.mimeType?.take(100),
                    "screenshotBase64" to screenshot?.base64,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createFeeDue(
        student: UserProfile,
        title: String,
        monthLabel: String,
        amountInr: Long
    ): Result<Unit> {
        var docPath = "fees"
        return try {
            requireUserId()
            val ref = db.collection("fees").document()
            docPath = ref.path
            val payload = mapOf(
                "studentUid" to student.userId,
                "studentUniqueId" to student.uniqueId,
                "studentName" to student.displayName.take(100),
                "track" to student.trackEnum.name,
                "title" to title.trim().ifBlank { "Tuition Fee" }.take(120),
                "monthLabel" to monthLabel.trim().ifBlank { "Dec 2026" }.take(40),
                "amountInr" to amountInr.coerceIn(1L, 500000L),
                "status" to FeeStatus.DUE.name,
                "paymentMethod" to PaymentMethod.NONE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun verifyFeePayment(fee: FeePayment, markPaid: Boolean): Result<Unit> {
        val docPath = "fees/${fee.id}"
        return try {
            requireUserId()
            val receipt = if (markPaid) fee.receiptNo.ifBlank { generateReceiptNumber() } else fee.receiptNo
            db.collection("fees").document(fee.id).update(
                mapOf(
                    "status" to if (markPaid) FeeStatus.PAID.name else FeeStatus.DUE.name,
                    "receiptNo" to receipt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setFeeMonthStatus(
        student: UserProfile,
        existingFee: FeePayment?,
        title: String,
        monthLabel: String,
        amountInr: Long,
        markPaid: Boolean,
        method: PaymentMethod = if (markPaid) PaymentMethod.CASH else PaymentMethod.NONE
    ): Result<Unit> {
        var docPath = "fees"
        return try {
            requireUserId()
            val safeAmount = amountInr.coerceIn(1L, 500000L)
            val safeTitle = title.trim().ifBlank { "Monthly Tuition Fee" }.take(120)
            val safeMonth = monthLabel.trim().ifBlank { "Jan 2026" }.take(40)
            val effectiveMethod = if (markPaid) {
                if (method == PaymentMethod.NONE) PaymentMethod.CASH else method
            } else {
                PaymentMethod.NONE
            }
            val receipt = if (markPaid) {
                existingFee?.receiptNo?.ifBlank { generateReceiptNumber() } ?: generateReceiptNumber()
            } else {
                ""
            }
            val refText = when {
                markPaid && effectiveMethod == PaymentMethod.CASH -> "CASH-RECEIVED"
                markPaid && !existingFee?.transactionRef.isNullOrBlank() -> existingFee!!.transactionRef
                markPaid -> "VERIFIED-BY-ADMIN"
                else -> ""
            }

            if (existingFee != null) {
                val ref = db.collection("fees").document(existingFee.id)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "title" to safeTitle,
                        "monthLabel" to safeMonth,
                        "amountInr" to safeAmount,
                        "status" to if (markPaid) FeeStatus.PAID.name else FeeStatus.DUE.name,
                        "paymentMethod" to effectiveMethod.name,
                        "receiptNo" to receipt,
                        "transactionRef" to refText,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val ref = db.collection("fees").document()
                docPath = ref.path
                val payload = mutableMapOf<String, Any>(
                    "studentUid" to student.userId,
                    "studentUniqueId" to student.uniqueId,
                    "studentName" to student.displayName.take(100),
                    "track" to student.trackEnum.name,
                    "title" to safeTitle,
                    "monthLabel" to safeMonth,
                    "amountInr" to safeAmount,
                    "status" to if (markPaid) FeeStatus.PAID.name else FeeStatus.DUE.name,
                    "paymentMethod" to effectiveMethod.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (receipt.isNotBlank()) payload["receiptNo"] = receipt
                if (refText.isNotBlank()) payload["transactionRef"] = refText
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- CERTIFICATES ---

    fun observeCertificates(isStaff: Boolean): Flow<List<CertificateRecord>> = flow {
        val uid = requireUserId()
        val query = if (isStaff) {
            db.collection("certificates")
        } else {
            db.collection("certificates").whereEqualTo("studentUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CertificateRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleFlowErrors(OperationType.LIST, "certificates", uid)
        )
    }

    suspend fun issueCertificate(
        student: UserProfile,
        courseName: String,
        duration: String,
        grade: String,
        percentage: Long,
        issueDate: String
    ): Result<Unit> {
        var docPath = "certificates"
        return try {
            val adminUid = requireUserId()
            val ref = db.collection("certificates").document()
            docPath = ref.path
            val payload = mapOf(
                "studentUid" to student.userId,
                "studentUniqueId" to student.uniqueId,
                "studentName" to student.displayName.take(100),
                "track" to student.trackEnum.name,
                "courseName" to courseName.trim().ifBlank { student.courseOrClass }.take(120),
                "duration" to duration.trim().ifBlank { "12 Months" }.take(40),
                "grade" to grade.trim().ifBlank { "A" }.take(20),
                "percentage" to percentage.coerceIn(0L, 100L),
                "certificateNo" to generateCertificateNumber(),
                "issueDate" to issueDate.trim().ifBlank { "20 Dec 2026" }.take(40),
                "issuedByUid" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- COACHING CENTER GROUP CHAT ---

    fun observeCoachingMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("coachingMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFlowErrors(OperationType.LIST, "coachingMessages", uid)
        )
    }

    suspend fun sendCoachingMessage(
        sender: UserProfile,
        text: String,
        image: EncodedImageResult? = null,
        audio: EncodedAudioResult? = null
    ): Result<Unit> {
        var docPath = "coachingMessages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty() || image != null || audio != null) {
                "Type a message, pick an image, or record a voice note to send."
            }
            val ref = db.collection("coachingMessages").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "roomId" to "coaching",
                "senderUid" to uid,
                "senderName" to sender.displayName.trim().ifBlank { "Member" }.take(100),
                "senderUniqueId" to sender.uniqueId.take(40),
                "senderRole" to sender.roleEnum.name,
                "messageType" to if (audio != null) "VOICE" else "CHAT",
                "createdAt" to FieldValue.serverTimestamp()
            )
            sender.courseOrClass.trim().take(80).takeIf { it.isNotEmpty() }?.let {
                payload["senderCourse"] = it
            }
            if (cleanText.isNotEmpty()) {
                payload["text"] = cleanText
            }
            if (image != null) {
                payload["imageBase64"] = image.base64
                payload["imageFileName"] = image.fileName.take(180)
                payload["imageMimeType"] = image.mimeType.take(100)
            }
            if (audio != null) {
                payload["audioBase64"] = audio.base64
                payload["audioDurationSec"] = audio.durationSec.coerceIn(0L, 120L)
                payload["audioMimeType"] = audio.mimeType.take(100)
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCoachingMessage(messageId: String): Result<Unit> {
        val docPath = "coachingMessages/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Message ID is required." }
            db.collection("coachingMessages").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- COACHING CHAT PRESENCE (ONLINE / TYPING / AVATAR THUMBNAIL) ---

    fun observeChatPresence(): Flow<List<ChatPresence>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("chatPresence")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatPresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFlowErrors(OperationType.LIST, "chatPresence", uid)
        )
    }

    suspend fun updateMyChatPresence(
        profile: UserProfile,
        isOnline: Boolean,
        isTyping: Boolean,
        avatarThumbnailBase64: String? = null
    ): Result<Unit> {
        var docPath = "chatPresence"
        return try {
            val uid = requireUserId()
            val ref = db.collection("chatPresence").document(uid)
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to profile.displayName.trim().ifBlank { "Member" }.take(100),
                "role" to profile.roleEnum.name,
                "isOnline" to isOnline,
                "isTyping" to (isOnline && isTyping),
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarThumbnailBase64 != null && avatarThumbnailBase64.length <= 60_000) {
                payload["photoBase64"] = avatarThumbnailBase64
            }
            ref.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- COACHING CHAT SETTINGS (ADMIN WALLPAPER) ---

    fun observeChatSettings(): Flow<ChatSettings> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("chatSettings").document("coaching")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(ChatSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: ChatSettings()
                    } else {
                        ChatSettings()
                    }
                }
                .handleFlowErrors(OperationType.GET, "chatSettings/coaching", uid)
        )
    }

    suspend fun updateChatBackground(
        backgroundKey: String,
        imageBase64: String? = null
    ): Result<Unit> {
        val docPath = "chatSettings/coaching"
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any>(
                "backgroundKey" to backgroundKey,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (imageBase64 != null) {
                payload["backgroundImageBase64"] = imageBase64.take(450_000)
            } else {
                payload["backgroundImageBase64"] = ""
            }
            db.collection("chatSettings").document("coaching").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- APP RELEASE / IN-APP UPDATES ---

    fun observeLatestAppRelease(): Flow<AppReleaseInfo?> = flow {
        val uid = requireUserId()
        val path = "appConfig/latestRelease"
        emitAll(
            db.collection("appConfig").document("latestRelease")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(AppReleaseInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFlowErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun publishAppRelease(
        versionCode: Long,
        versionName: String,
        downloadUrl: String,
        releaseNotes: String,
        isForceUpdate: Boolean
    ): Result<Unit> {
        val docPath = "appConfig/latestRelease"
        return try {
            val uid = requireUserId()
            val safeVersionName = versionName.trim().take(40)
            val safeUrl = downloadUrl.trim().take(500)
            val safeNotes = releaseNotes.trim().take(2000)
            require(versionCode in 1L..1_000_000L) { "Version code must be between 1 and 1,000,000." }
            require(safeVersionName.isNotEmpty()) { "Please enter a version name (e.g., 1.2.0)." }
            require(safeUrl.startsWith("https://") && safeUrl.length >= 8) { "Download URL must start with https://" }

            val payload = mapOf(
                "versionCode" to versionCode,
                "versionName" to safeVersionName,
                "downloadUrl" to safeUrl,
                "releaseNotes" to safeNotes,
                "isForceUpdate" to isForceUpdate,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("appConfig").document("latestRelease").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
