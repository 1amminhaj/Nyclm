package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AppUpdateHelper
import com.example.data.AppUpdateStatus
import com.example.data.CopiedLocalFile
import com.example.data.EncodedAudioResult
import com.example.data.EncodedImageResult
import com.example.data.PortalRepository
import com.example.data.PreparedUploadFile
import com.example.data.friendlyFirestoreMessage
import com.example.model.Announcement
import com.example.model.AnnouncementCategory
import com.example.model.AnnouncementPriority
import com.example.model.AppReleaseInfo
import com.example.model.Assignment
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.CenterTrack
import com.example.model.CertificateRecord
import com.example.model.ChatBackgroundPreset
import com.example.model.ChatMessage
import com.example.model.ChatPresence
import com.example.model.ChatSettings
import com.example.model.DocStatus
import com.example.model.DocType
import com.example.model.FeePayment
import com.example.model.IdStatus
import com.example.model.MaterialAttachment
import com.example.model.PaymentMethod
import com.example.model.StudentDocument
import com.example.model.StudyMaterial
import com.example.model.Submission
import com.example.model.TrackFilter
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PortalViewModel(
    private val currentUserId: String,
    private val repository: PortalRepository
) : ViewModel() {

    private fun <T> Flow<T>.asUiStateFlow(
        fallbackError: String,
        started: SharingStarted = SharingStarted.WhileSubscribed(5000L)
    ): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(fsError ?: error, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = started,
                initialValue = UiState.Loading
            )

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedTrackFilter = MutableStateFlow(TrackFilter.ALL)
    val selectedTrackFilter: StateFlow<TrackFilter> = _selectedTrackFilter.asStateFlow()

    fun setTrackFilter(filter: TrackFilter) {
        _selectedTrackFilter.value = filter
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeMyProfile().asUiStateFlow("Unable to load profile.")

    private val roleFlow: Flow<UserRole> = profileState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data?.roleEnum ?: UserRole.STUDENT
                else -> UserRole.STUDENT
            }
        }
        .distinctUntilChanged()

    private val isStaffFlow: Flow<Boolean> = roleFlow
        .map { it == UserRole.ADMIN || it == UserRole.TEACHER }
        .distinctUntilChanged()

    val myDocumentsState: StateFlow<UiState<List<StudentDocument>>> =
        repository.observeDocuments(currentUserId).asUiStateFlow("Unable to load documents.")

    val materialsState: StateFlow<UiState<List<StudyMaterial>>> =
        repository.observeMaterials().asUiStateFlow("Unable to load study notes.")

    val assignmentsState: StateFlow<UiState<List<Assignment>>> =
        repository.observeAssignments().asUiStateFlow("Unable to load assignments.")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements().asUiStateFlow(
            fallbackError = "Unable to load announcements.",
            started = SharingStarted.Eagerly
        )

    val submissionsState: StateFlow<UiState<List<Submission>>> =
        isStaffFlow.flatMapLatest { isStaff ->
            repository.observeSubmissions(isStaff)
        }.asUiStateFlow("Unable to load submissions.")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        isStaffFlow.flatMapLatest { isStaff ->
            repository.observeAttendance(isStaff)
        }.asUiStateFlow("Unable to load attendance.")

    val feesState: StateFlow<UiState<List<FeePayment>>> =
        isStaffFlow.flatMapLatest { isStaff ->
            repository.observeFees(isStaff)
        }.asUiStateFlow("Unable to load fee records.")

    val certificatesState: StateFlow<UiState<List<CertificateRecord>>> =
        isStaffFlow.flatMapLatest { isStaff ->
            repository.observeCertificates(isStaff)
        }.asUiStateFlow("Unable to load certificates.")

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        isStaffFlow.flatMapLatest { isStaff ->
            if (isStaff) repository.observeAllUsers() else flowOf(emptyList())
        }.asUiStateFlow("Unable to load member roster.")

    private val hasCoachingChatAccessFlow: Flow<Boolean> = profileState
        .map { state ->
            when (state) {
                is UiState.Success -> {
                    val p = state.data
                    p != null && (p.roleEnum == UserRole.ADMIN || p.roleEnum == UserRole.TEACHER || p.trackEnum.includesCoaching)
                }
                else -> false
            }
        }
        .distinctUntilChanged()

    val coachingMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        hasCoachingChatAccessFlow.flatMapLatest { allowed ->
            if (allowed) repository.observeCoachingMessages() else flowOf(emptyList())
        }.asUiStateFlow("Unable to load coaching chat.")

    val chatPresenceState: StateFlow<UiState<List<ChatPresence>>> =
        hasCoachingChatAccessFlow.flatMapLatest { allowed ->
            if (allowed) repository.observeChatPresence() else flowOf(emptyList())
        }.asUiStateFlow("Unable to load online status.")

    val chatSettingsState: StateFlow<UiState<ChatSettings>> =
        hasCoachingChatAccessFlow.flatMapLatest { allowed ->
            if (allowed) repository.observeChatSettings() else flowOf(ChatSettings())
        }.asUiStateFlow("Unable to load chat wallpaper.")

    val latestReleaseState: StateFlow<AppReleaseInfo?> =
        repository.observeLatestAppRelease()
            .catch { emit(null) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = null
            )

    private val _updateStatus = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val updateStatus: StateFlow<AppUpdateStatus> = _updateStatus.asStateFlow()

    private val _needsInstallPermissionDialog = MutableStateFlow(false)
    val needsInstallPermissionDialog: StateFlow<Boolean> = _needsInstallPermissionDialog.asStateFlow()

    private var lastGithubRelease: AppReleaseInfo? = null
    private var pendingApkForInstall: File? = null
    private var pendingReleaseForInstall: AppReleaseInfo? = null
    private var hasRunInitialUpdateCheck = false

    init {
        viewModelScope.launch {
            latestReleaseState.collect { fsRelease ->
                val currentStatus = _updateStatus.value
                if (currentStatus is AppUpdateStatus.Downloading || currentStatus is AppUpdateStatus.ReadyToInstall) {
                    return@collect
                }
                if (fsRelease != null) {
                    val best = AppUpdateHelper.resolveBestRelease(fsRelease, lastGithubRelease)
                    if (best != null && best.first.versionCode > BuildConfig.VERSION_CODE.toLong()) {
                        _updateStatus.value = AppUpdateStatus.UpdateAvailable(best.first, best.second)
                    } else if (!hasRunInitialUpdateCheck) {
                        // Still check GitHub once below
                    } else if (currentStatus is AppUpdateStatus.UpdateAvailable) {
                        _updateStatus.value = AppUpdateStatus.UpToDate(
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE
                        )
                    }
                }
            }
        }
        checkForUpdates(manual = false)
    }

    // Admin/Teacher selected student document inspection
    private val _inspectedStudentUid = MutableStateFlow<String?>(null)
    val inspectedDocumentsState: StateFlow<UiState<List<StudentDocument>>> =
        _inspectedStudentUid.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeDocuments(uid)
        }.asUiStateFlow("Unable to load student documents.")

    fun inspectStudentDocuments(studentUid: String?) {
        _inspectedStudentUid.value = studentUid
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = block()
                res.onSuccess {
                    _messages.tryEmit(successMessage)
                }.onFailure { err ->
                    _messages.tryEmit(friendlyFirestoreMessage(err, err.localizedMessage ?: "Action failed."))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun completeOnboarding(
        displayName: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String
    ) {
        runMutation("Profile created with your Unique ID!") {
            repository.createInitialProfile(displayName, track, courseOrClass, batch, phone, guardianName)
                .onSuccess { _selectedTrackFilter.value = TrackFilter.fromRaw(track.name) }
        }
    }

    fun updateMyProfile(
        displayName: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String
    ) {
        runMutation("Profile updated.") {
            repository.updateMyProfile(displayName, track, courseOrClass, batch, phone, guardianName)
        }
    }

    fun updateMyProfilePhoto(encoded: EncodedImageResult) {
        runMutation("Profile photo updated & attached to your ID Card!") {
            repository.updateMyProfilePhoto(encoded)
        }
    }

    fun updateUserRoleAndTrack(
        targetUid: String,
        role: UserRole,
        track: CenterTrack,
        batch: String
    ) {
        runMutation("Updated role to ${role.label}.") {
            repository.updateUserRoleAndTrack(targetUid, role, track, batch)
        }
    }

    fun createStudentByAdmin(
        displayName: String,
        uniqueId: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String,
        email: String,
        photo: EncodedImageResult?
    ) {
        runMutation("Student ID $uniqueId created!") {
            repository.createStudentByAdmin(
                displayName, uniqueId, track, courseOrClass, batch, phone, guardianName, email, photo
            )
        }
    }

    fun updateUserIdByAdmin(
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
    ) {
        runMutation("Updated ID & details for ${displayName.trim()}.") {
            repository.updateUserIdAndDetailsByAdmin(
                target, displayName, uniqueId, email, role, track,
                courseOrClass, batch, phone, guardianName, idStatus, newPhoto, removePhoto
            )
        }
    }

    fun deleteUserByAdmin(target: UserProfile) {
        runMutation("Deleted student ID ${target.uniqueId}.") {
            repository.deleteUserByAdmin(target.userId)
        }
    }

    fun uploadDocument(
        profile: UserProfile,
        docType: DocType,
        rawIdNumber: String,
        copiedFile: CopiedLocalFile,
        notes: String
    ) {
        runMutation("${docType.label} uploaded for verification.") {
            repository.uploadStudentDocument(profile, docType, rawIdNumber, copiedFile, notes)
        }
    }

    fun reviewDocument(
        studentUid: String,
        docType: DocType,
        status: DocStatus,
        remarks: String
    ) {
        runMutation("${docType.label} marked ${status.label}.") {
            repository.reviewStudentDocument(studentUid, docType, status, remarks)
        }
    }

    fun publishMaterial(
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
    ) {
        runMutation(
            if (attachments.isEmpty()) "Study note published!"
            else "Study note & ${attachments.size} file(s) published!"
        ) {
            repository.publishMaterial(
                author, title, subject, track, courseOrClass, description, contentBody, fileName, externalUrl, attachments
            )
        }
    }

    suspend fun loadMaterialAttachments(materialId: String): Result<List<MaterialAttachment>> {
        return repository.loadMaterialAttachments(materialId)
    }

    fun updateMaterial(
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
    ) {
        runMutation("Study note updated!") {
            repository.updateMaterial(
                existing, title, subject, track, courseOrClass, description,
                contentBody, fileName, externalUrl, removedGroupIds, newAttachments, keptAttachments
            )
        }
    }

    fun deleteMaterial(material: StudyMaterial, onDeleted: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteMaterial(material.id)
                    .onSuccess {
                        onDeleted(material.id)
                        _messages.tryEmit("Deleted \"${material.title}\".")
                    }
                    .onFailure { err ->
                        _messages.tryEmit(friendlyFirestoreMessage(err, err.localizedMessage ?: "Failed to delete note."))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createAssignment(
        author: UserProfile,
        title: String,
        subject: String,
        track: TrackFilter,
        courseOrClass: String,
        instructions: String,
        dueDateText: String,
        maxMarks: Long
    ) {
        runMutation("Assignment published!") {
            repository.createAssignment(
                author, title, subject, track, courseOrClass, instructions, dueDateText, maxMarks
            )
        }
    }

    fun deleteAssignment(assignment: Assignment) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteAssignment(assignment.id)
                    .onSuccess { removedSubs ->
                        val msg = if (removedSubs > 0) {
                            "Deleted \"${assignment.title}\" ($removedSubs submission(s) removed)."
                        } else {
                            "Deleted \"${assignment.title}\"."
                        }
                        _messages.tryEmit(msg)
                    }
                    .onFailure { err ->
                        _messages.tryEmit(friendlyFirestoreMessage(err, err.localizedMessage ?: "Failed to delete assignment."))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitAssignment(
        student: UserProfile,
        assignment: Assignment,
        answerText: String,
        copiedFile: CopiedLocalFile?,
        externalLink: String
    ) {
        runMutation("Assignment submitted successfully!") {
            repository.submitAssignment(student, assignment, answerText, copiedFile, externalLink)
        }
    }

    fun gradeSubmission(
        submission: Submission,
        graderName: String,
        marksObtained: Long,
        feedback: String
    ) {
        runMutation("Grade saved for ${submission.studentName}.") {
            repository.gradeSubmission(submission, graderName, marksObtained, feedback)
        }
    }

    fun markAttendance(
        marker: UserProfile,
        student: UserProfile,
        dateKey: String,
        status: AttendanceStatus,
        remarks: String = ""
    ) {
        runMutation("${student.displayName}: ${status.label}") {
            repository.markAttendance(marker, student, dateKey, status, remarks)
        }
    }

    fun postAnnouncement(
        author: UserProfile,
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority,
        shareToChat: Boolean = true
    ) {
        runMutation(
            if (shareToChat) "Announcement sent to students & Chat!"
            else "Announcement posted!"
        ) {
            repository.postAnnouncement(author, title, body, category, track, priority, shareToChat)
        }
    }

    fun updateAnnouncement(
        announcement: Announcement,
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority
    ) {
        runMutation("Announcement updated!") {
            repository.updateAnnouncement(announcement.id, title, body, category, track, priority)
        }
    }

    fun deleteAnnouncement(announcement: Announcement) {
        runMutation("Deleted announcement \"${announcement.title}\".") {
            repository.deleteAnnouncement(announcement.id)
        }
    }

    fun submitFeePayment(
        student: UserProfile,
        existingDue: FeePayment?,
        title: String,
        monthLabel: String,
        amountInr: Long,
        method: PaymentMethod,
        transactionRef: String,
        screenshot: EncodedImageResult? = null
    ) {
        runMutation("Payment submitted for admin verification!") {
            repository.submitStudentFeePayment(
                student, existingDue, title, monthLabel, amountInr, method, transactionRef, screenshot
            )
        }
    }

    fun createFeeDue(
        student: UserProfile,
        title: String,
        monthLabel: String,
        amountInr: Long
    ) {
        runMutation("Fee due created for ${student.displayName}.") {
            repository.createFeeDue(student, title, monthLabel, amountInr)
        }
    }

    fun verifyFeePayment(fee: FeePayment, markPaid: Boolean) {
        runMutation(if (markPaid) "Payment verified & receipt issued." else "Marked back to Due (Unpaid).") {
            repository.verifyFeePayment(fee, markPaid)
        }
    }

    fun setFeeMonthStatus(
        student: UserProfile,
        existingFee: FeePayment?,
        title: String,
        monthLabel: String,
        amountInr: Long,
        markPaid: Boolean,
        method: PaymentMethod = if (markPaid) PaymentMethod.CASH else PaymentMethod.NONE
    ) {
        val statusText = when {
            markPaid && method == PaymentMethod.CASH -> "$monthLabel marked Paid (Cash)!"
            markPaid -> "$monthLabel marked Paid (${method.label})!"
            else -> "$monthLabel marked Unpaid (Due)."
        }
        runMutation(statusText) {
            repository.setFeeMonthStatus(student, existingFee, title, monthLabel, amountInr, markPaid, method)
        }
    }

    fun issueCertificate(
        student: UserProfile,
        courseName: String,
        duration: String,
        grade: String,
        percentage: Long,
        issueDate: String
    ) {
        runMutation("Certificate issued to ${student.displayName}!") {
            repository.issueCertificate(student, courseName, duration, grade, percentage, issueDate)
        }
    }

    suspend fun sendCoachingMessage(
        sender: UserProfile,
        text: String,
        image: EncodedImageResult?,
        audio: EncodedAudioResult? = null
    ): Result<Unit> {
        val result = repository.sendCoachingMessage(sender, text, image, audio)
        result.onFailure { err ->
            _messages.tryEmit(friendlyFirestoreMessage(err, err.localizedMessage ?: "Failed to send message."))
        }
        return result
    }

    fun deleteCoachingMessage(message: ChatMessage) {
        runMutation("Message deleted.") {
            repository.deleteCoachingMessage(message.id)
        }
    }

    fun updateMyChatPresence(
        profile: UserProfile,
        isOnline: Boolean,
        isTyping: Boolean,
        avatarThumbnailBase64: String? = null
    ) {
        viewModelScope.launch {
            repository.updateMyChatPresence(profile, isOnline, isTyping, avatarThumbnailBase64)
        }
    }

    fun updateChatBackground(preset: ChatBackgroundPreset, customImageBase64: String? = null) {
        runMutation(
            if (preset == ChatBackgroundPreset.CUSTOM_IMAGE) "Chat wallpaper photo updated!"
            else "Chat background set to ${preset.label}!"
        ) {
            repository.updateChatBackground(preset.key, customImageBase64)
        }
    }

    // --- IN-APP UPDATE CHECKER & SELF-UPDATER ---

    fun dismissInstallPermissionDialog() {
        _needsInstallPermissionDialog.value = false
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (_updateStatus.value is AppUpdateStatus.Downloading || _updateStatus.value is AppUpdateStatus.Checking) {
            return
        }
        hasRunInitialUpdateCheck = true
        viewModelScope.launch {
            _updateStatus.value = AppUpdateStatus.Checking
            val fsRelease = latestReleaseState.value
                ?: runCatching { repository.observeLatestAppRelease().first() }.getOrNull()
            val ghResult = AppUpdateHelper.fetchGitHubLatestRelease()
            val ghRelease = ghResult.getOrNull()
            if (ghRelease != null) {
                lastGithubRelease = ghRelease
            }

            val best = AppUpdateHelper.resolveBestRelease(fsRelease, lastGithubRelease)
            val currentCode = BuildConfig.VERSION_CODE.toLong()
            when {
                best != null && best.first.versionCode > currentCode -> {
                    _updateStatus.value = AppUpdateStatus.UpdateAvailable(best.first, best.second)
                    if (manual) {
                        _messages.tryEmit("Update available: v${best.first.versionName} (Build ${best.first.versionCode})")
                    }
                }
                best != null -> {
                    _updateStatus.value = AppUpdateStatus.UpToDate(
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE
                    )
                    if (manual) {
                        _messages.tryEmit("You're on the latest version (v${BuildConfig.VERSION_NAME}).")
                    }
                }
                ghResult.isFailure && manual -> {
                    val errMsg = ghResult.exceptionOrNull()?.localizedMessage ?: "Unable to reach update server."
                    _updateStatus.value = AppUpdateStatus.Error(errMsg)
                    _messages.tryEmit(errMsg)
                }
                else -> {
                    _updateStatus.value = AppUpdateStatus.UpToDate(
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE
                    )
                    if (manual) {
                        _messages.tryEmit("You're up to date (v${BuildConfig.VERSION_NAME}).")
                    }
                }
            }
        }
    }

    fun startInAppUpdate(context: Context, release: AppReleaseInfo) {
        if (_updateStatus.value is AppUpdateStatus.Downloading) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _updateStatus.value = AppUpdateStatus.Downloading(release, 0)
            val downloadResult = AppUpdateHelper.downloadApkWithProgress(
                context = appContext,
                downloadUrl = release.downloadUrl,
                onProgress = { pct ->
                    _updateStatus.value = AppUpdateStatus.Downloading(release, pct)
                }
            )
            downloadResult
                .onSuccess { apkFile ->
                    pendingApkForInstall = apkFile
                    pendingReleaseForInstall = release
                    _updateStatus.value = AppUpdateStatus.ReadyToInstall(release, apkFile)
                    installPendingApk(context, release, apkFile)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Download failed. Try Open in Browser."
                    _updateStatus.value = AppUpdateStatus.Error(msg, release)
                    _messages.tryEmit(msg)
                }
        }
    }

    fun installPendingApk(context: Context, release: AppReleaseInfo, apkFile: File) {
        if (!AppUpdateHelper.canInstallPackages(context)) {
            pendingApkForInstall = apkFile
            pendingReleaseForInstall = release
            _needsInstallPermissionDialog.value = true
            return
        }
        AppUpdateHelper.launchApkInstaller(context, apkFile)
            .onSuccess {
                _needsInstallPermissionDialog.value = false
                _messages.tryEmit("Opening installer. Your data stays safe!")
            }
            .onFailure { err ->
                val msg = err.localizedMessage ?: "Could not launch installer."
                _updateStatus.value = AppUpdateStatus.Error(msg, release)
                _messages.tryEmit(msg)
            }
    }

    fun onResumeAfterInstallPermission(context: Context) {
        val waitingFile = pendingApkForInstall
        val waitingRelease = pendingReleaseForInstall
        if (_needsInstallPermissionDialog.value && waitingFile != null && waitingRelease != null) {
            if (AppUpdateHelper.canInstallPackages(context)) {
                _needsInstallPermissionDialog.value = false
                installPendingApk(context, waitingRelease, waitingFile)
            }
        }
    }

    suspend fun fetchGitHubReleaseForAdmin(): Result<AppReleaseInfo?> {
        return AppUpdateHelper.fetchGitHubLatestRelease()
    }

    fun publishAppRelease(
        versionCode: Long,
        versionName: String,
        downloadUrl: String,
        releaseNotes: String,
        isForceUpdate: Boolean
    ) {
        runMutation("Published update v$versionName (Build $versionCode)!") {
            repository.publishAppRelease(versionCode, versionName, downloadUrl, releaseNotes, isForceUpdate)
        }
    }
}
