package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom
import java.util.Calendar

const val BOOTSTRAPPED_ADMIN_EMAIL = "sk.minhajul.8@gmail.com"
const val CENTER_UPI_ID = "minhajhdfc@ybl"
const val CENTER_UPI_NAME = "NYCLM Portal"
const val DEFAULT_GITHUB_REPO = "1amminhaj/Nyclm"
const val DEFAULT_APK_DOWNLOAD_URL = "https://github.com/$DEFAULT_GITHUB_REPO/releases/latest/download/NYCLM-Portal.apk"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val label: String) {
    STUDENT("Student"),
    TEACHER("Teacher"),
    ADMIN("Admin");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

enum class IdStatus(val label: String) {
    ACTIVE("Active"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): IdStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class CenterTrack(val label: String, val shortLabel: String, val prefix: String) {
    COMPUTER("Computer Center", "Computer", "NYC"),
    COACHING("Coaching Center", "Coaching", "CCH"),
    BOTH("Computer & Coaching", "Both", "NYB");

    val includesComputer: Boolean get() = this == COMPUTER || this == BOTH
    val includesCoaching: Boolean get() = this == COACHING || this == BOTH

    companion object {
        fun fromRaw(raw: String?): CenterTrack =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COMPUTER

        fun fromSelections(computer: Boolean, coaching: Boolean): CenterTrack = when {
            computer && coaching -> BOTH
            coaching -> COACHING
            else -> COMPUTER
        }
    }
}

enum class TrackFilter(val label: String) {
    ALL("All"),
    COMPUTER("Computer"),
    COACHING("Coaching");

    fun matches(trackRaw: String): Boolean {
        if (this == ALL) return true
        if (trackRaw.equals("ALL", ignoreCase = true)) return true
        if (trackRaw.equals("BOTH", ignoreCase = true)) return true
        return trackRaw.equals(name, ignoreCase = true)
    }

    companion object {
        fun fromRaw(raw: String?): TrackFilter =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ALL
    }
}

enum class DocType(val label: String, val subtitle: String, val requiresIdNumber: Boolean) {
    AADHAAR("Aadhaar Card", "Identity proof (masked last 4 digits stored)", true),
    APAAR("APAAR ID", "Academic Bank of Credits / One Nation One Student ID", true),
    PHOTO("Student Photo", "Passport-size photograph for ID card & certificate", false),
    RESULT("Latest Result", "Marksheet or previous qualification result", false);

    companion object {
        fun fromRaw(raw: String?): DocType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AADHAAR
    }
}

enum class DocStatus(val label: String) {
    PENDING("Pending Review"),
    VERIFIED("Verified"),
    REJECTED("Needs Re-upload");

    companion object {
        fun fromRaw(raw: String?): DocStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class SubmissionStatus(val label: String) {
    SUBMITTED("Submitted"),
    GRADED("Graded");

    companion object {
        fun fromRaw(raw: String?): SubmissionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SUBMITTED
    }
}

enum class AttendanceStatus(val label: String, val code: String) {
    PRESENT("Present", "P"),
    ABSENT("Absent", "A"),
    LATE("Late", "L");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRESENT
    }
}

enum class FeeStatus(val label: String) {
    DUE("Due"),
    PENDING_VERIFICATION("Pending Verification"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String?): FeeStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DUE
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CARD("Card"),
    NETBANKING("Net Banking"),
    CASH("Cash / Counter"),
    NONE("Not Selected");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPI
    }
}

enum class AnnouncementCategory(val label: String) {
    GENERAL("General"),
    EXAM("Exam"),
    HOLIDAY("Holiday"),
    FEE("Fee Notice"),
    BATCH("Batch Timing");

    companion object {
        fun fromRaw(raw: String?): AnnouncementCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GENERAL
    }
}

enum class AnnouncementPriority(val label: String) {
    NORMAL("Normal"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

fun generateUniqueInstituteId(track: CenterTrack, role: UserRole): String {
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val prefix = when (role) {
        UserRole.ADMIN -> "ADM"
        UserRole.TEACHER -> "TCH"
        UserRole.STUDENT -> track.prefix
    }
    val alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    val random = SecureRandom()
    val suffix = buildString {
        repeat(4) { append(alphabet[random.nextInt(alphabet.length)]) }
    }
    return "$prefix-$year-$suffix"
}

fun generateOfflineStudentDocId(): String {
    val alphabet = "23456789abcdefghjkmnpqrstuvwxyz"
    val random = SecureRandom()
    val suffix = buildString {
        repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
    }
    return "stu_${System.currentTimeMillis()}_$suffix"
}

fun generateReceiptNumber(): String {
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val num = 1000 + SecureRandom().nextInt(9000)
    return "RCP-$year-$num"
}

fun generateCertificateNumber(): String {
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    val random = SecureRandom()
    val suffix = buildString {
        repeat(5) { append(alphabet[random.nextInt(alphabet.length)]) }
    }
    return "NYCLM-$year-$suffix"
}

fun maskSensitiveNumber(raw: String, docType: DocType): String {
    val cleaned = raw.trim().replace(" ", "")
    if (cleaned.isBlank()) return ""
    return when (docType) {
        DocType.AADHAAR -> {
            val digits = cleaned.filter { it.isDigit() }
            if (digits.length >= 4) "XXXX-XXXX-${digits.takeLast(4)}" else "XXXX-XXXX-$cleaned"
        }
        DocType.APAAR -> {
            if (cleaned.length > 4) "XXXX-${cleaned.takeLast(4)}" else cleaned
        }
        else -> cleaned.take(36)
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val uniqueId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.STUDENT.name,
    val track: String = CenterTrack.COMPUTER.name,
    val courseOrClass: String = "",
    val batch: String = "",
    val phone: String = "",
    val guardianName: String = "",
    val photoLocalUri: String = "",
    val photoBase64: String = "",
    val idStatus: String = IdStatus.ACTIVE.name,
    val createdByAdmin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(role)
    val trackEnum: CenterTrack get() = CenterTrack.fromRaw(track)
    val idStatusEnum: IdStatus get() = IdStatus.fromRaw(idStatus)
}

@Keep
@IgnoreExtraProperties
data class StudentDocument(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentUniqueId: String = "",
    val docType: String = DocType.AADHAAR.name,
    val maskedIdNumber: String = "",
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val fileSizeBytes: Long = 0L,
    val localFilePath: String = "",
    val notes: String = "",
    val status: String = DocStatus.PENDING.name,
    val reviewerRemarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val docTypeEnum: DocType get() = DocType.fromRaw(docType)
    val statusEnum: DocStatus get() = DocStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class StudyMaterial(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val track: String = TrackFilter.COMPUTER.name,
    val courseOrClass: String = "",
    val description: String = "",
    val contentBody: String = "",
    val fileName: String = "",
    val externalUrl: String = "",
    val attachmentCount: Long = 0L,
    val attachmentSummary: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MaterialAttachmentChunk(
    @DocumentId val id: String = "",
    val materialId: String = "",
    val groupId: String = "",
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val chunkIndex: Long = 0L,
    val chunkCount: Long = 1L,
    val dataBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class MaterialAttachment(
    val groupId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val bytes: ByteArray
) {
    val isImage: Boolean get() = mimeType.startsWith("image/", ignoreCase = true)
    val isPdf: Boolean get() = mimeType.equals("application/pdf", ignoreCase = true) ||
        fileName.endsWith(".pdf", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class Assignment(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val track: String = TrackFilter.COMPUTER.name,
    val courseOrClass: String = "",
    val instructions: String = "",
    val dueDateText: String = "",
    val maxMarks: Long = 50L,
    val authorUid: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Submission(
    @DocumentId val id: String = "",
    val assignmentId: String = "",
    val assignmentTitle: String = "",
    val track: String = CenterTrack.COMPUTER.name,
    val studentUid: String = "",
    val studentUniqueId: String = "",
    val studentName: String = "",
    val answerText: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val fileSizeBytes: Long = 0L,
    val localFilePath: String = "",
    val externalLink: String = "",
    val status: String = SubmissionStatus.SUBMITTED.name,
    val marksObtained: Long? = null,
    val maxMarks: Long = 50L,
    val feedback: String = "",
    val gradedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: SubmissionStatus get() = SubmissionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentUniqueId: String = "",
    val studentName: String = "",
    val track: String = CenterTrack.COMPUTER.name,
    val batch: String = "",
    val dateKey: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val markedByUid: String = "",
    val markedByName: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: AttendanceStatus get() = AttendanceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = AnnouncementCategory.GENERAL.name,
    val track: String = TrackFilter.ALL.name,
    val priority: String = AnnouncementPriority.NORMAL.name,
    val authorUid: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AnnouncementCategory get() = AnnouncementCategory.fromRaw(category)
    val priorityEnum: AnnouncementPriority get() = AnnouncementPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class FeePayment(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentUniqueId: String = "",
    val studentName: String = "",
    val track: String = CenterTrack.COMPUTER.name,
    val title: String = "",
    val monthLabel: String = "",
    val amountInr: Long = 0L,
    val status: String = FeeStatus.DUE.name,
    val paymentMethod: String = PaymentMethod.NONE.name,
    val transactionRef: String = "",
    val receiptNo: String = "",
    val screenshotFileName: String = "",
    val screenshotMimeType: String = "",
    val screenshotBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: FeeStatus get() = FeeStatus.fromRaw(status)
    val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class CertificateRecord(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentUniqueId: String = "",
    val studentName: String = "",
    val track: String = CenterTrack.COMPUTER.name,
    val courseName: String = "",
    val duration: String = "",
    val grade: String = "A",
    val percentage: Long = 0L,
    val certificateNo: String = "",
    val issueDate: String = "",
    val issuedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "coaching",
    val senderUid: String = "",
    val senderName: String = "",
    val senderUniqueId: String = "",
    val senderRole: String = UserRole.STUDENT.name,
    val senderCourse: String = "",
    val text: String = "",
    val imageBase64: String = "",
    val imageFileName: String = "",
    val imageMimeType: String = "",
    val audioBase64: String = "",
    val audioDurationSec: Long = 0L,
    val audioMimeType: String = "",
    val messageType: String = "CHAT",
    val announcementTitle: String = "",
    val announcementPriority: String = "",
    val announcementCategory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val senderRoleEnum: UserRole get() = UserRole.fromRaw(senderRole)
    val hasImage: Boolean get() = imageBase64.isNotBlank()
    val hasVoice: Boolean get() = audioBase64.isNotBlank()
    val isAnnouncement: Boolean get() = messageType.equals("ANNOUNCEMENT", ignoreCase = true)
    val isVoice: Boolean get() = messageType.equals("VOICE", ignoreCase = true) || hasVoice
}

enum class ChatBackgroundPreset(val key: String, val label: String) {
    DEFAULT("DEFAULT", "Classic"),
    ROYAL_NAVY("ROYAL_NAVY", "Royal Navy"),
    WARM_SAND("WARM_SAND", "Warm Sand"),
    MINT_CALM("MINT_CALM", "Mint Calm"),
    SUNSET_SOFT("SUNSET_SOFT", "Sunset"),
    DARK_SLATE("DARK_SLATE", "Dark Slate"),
    CUSTOM_IMAGE("CUSTOM_IMAGE", "Custom Photo");

    companion object {
        fun fromKey(key: String?): ChatBackgroundPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

@Keep
@IgnoreExtraProperties
data class ChatPresence(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = UserRole.STUDENT.name,
    val photoBase64: String = "",
    val isOnline: Boolean = false,
    val isTyping: Boolean = false,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(role)

    /** Considers a user online only if isOnline is true and last heartbeat was within 90 seconds. */
    fun isEffectivelyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isOnline) return false
        val lastMs = lastSeenAt?.toDate()?.time ?: return false
        return (nowMillis - lastMs) in -30_000L..90_000L
    }

    /** Considers typing active only if isTyping is true and updated within 12 seconds. */
    fun isEffectivelyTyping(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isTyping) return false
        val updatedMs = updatedAt?.toDate()?.time ?: lastSeenAt?.toDate()?.time ?: return false
        return (nowMillis - updatedMs) in -15_000L..12_000L
    }
}

@Keep
@IgnoreExtraProperties
data class ChatSettings(
    @DocumentId val id: String = "coaching",
    val backgroundKey: String = ChatBackgroundPreset.DEFAULT.key,
    val backgroundImageBase64: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val preset: ChatBackgroundPreset get() = ChatBackgroundPreset.fromKey(backgroundKey)
}

@Keep
@IgnoreExtraProperties
data class AppReleaseInfo(
    @DocumentId val id: String = "latestRelease",
    val versionCode: Long = 0L,
    val versionName: String = "",
    val downloadUrl: String = DEFAULT_APK_DOWNLOAD_URL,
    val releaseNotes: String = "",
    val isForceUpdate: Boolean = false,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

val CALENDAR_MONTH_NAMES = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

fun formatFeeMonthLabel(monthIndex: Int, year: Int): String {
    val safeMonth = monthIndex.coerceIn(0, 11)
    return "${CALENDAR_MONTH_NAMES[safeMonth]} $year"
}

/** Matches labels like "Jan 2026", "January 2026", or "Jan-2026" to a (monthIndex 0..11, year) pair. */
fun parseFeeMonthYear(rawLabel: String): Pair<Int, Int>? {
    val normalized = rawLabel.trim().replace("-", " ").replace("/", " ")
    val parts = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (parts.size < 2) return null
    val year = parts.firstNotNullOfOrNull { p ->
        p.toIntOrNull()?.takeIf { it in 2000..2100 }
    } ?: return null
    val monthToken = parts.firstOrNull { p -> p.any { it.isLetter() } }?.take(3)?.lowercase() ?: return null
    val monthIndex = CALENDAR_MONTH_NAMES.indexOfFirst { it.lowercase() == monthToken }
    if (monthIndex !in 0..11) return null
    return monthIndex to year
}
