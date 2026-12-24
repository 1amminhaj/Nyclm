package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.AttendanceRecord
import com.example.model.CenterTrack
import com.example.model.CertificateRecord
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.MaterialAttachment
import com.example.model.StudentDocument
import com.example.model.StudyMaterial
import com.example.model.Submission
import com.example.model.UserProfile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CopiedLocalFile(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localPath: String
)

data class PreparedUploadFile(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val sizeBytes: Long = bytes.size.toLong()
) {
    val isImage: Boolean get() = mimeType.startsWith("image/", ignoreCase = true)
    val isPdf: Boolean get() = mimeType.equals("application/pdf", ignoreCase = true) ||
        fileName.endsWith(".pdf", ignoreCase = true)
}

data class EncodedImageResult(
    val fileName: String,
    val mimeType: String,
    val base64: String,
    val byteSize: Long,
    val localPath: String
)

object FileExportHelper {

    fun copyUriToInternalVault(context: Context, uri: Uri, subfolder: String): Result<CopiedLocalFile> {
        return runCatching {
            val resolver = context.contentResolver
            var displayName = "upload_${System.currentTimeMillis()}"
            var sizeBytes = 0L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                        displayName = cursor.getString(nameIndex)
                    }
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        sizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            }

            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val sanitizedName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
            val targetDir = File(context.filesDir, "vault/$subfolder").apply { mkdirs() }
            val targetFile = File(targetDir, "${System.currentTimeMillis()}_$sanitizedName")

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val copied = input.copyTo(output)
                    if (sizeBytes <= 0L) sizeBytes = copied
                }
            } ?: error("Could not read selected file.")

            CopiedLocalFile(
                fileName = displayName.take(160),
                mimeType = mimeType,
                sizeBytes = sizeBytes.coerceAtMost(104857600L),
                localPath = targetFile.absolutePath
            )
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        return if (kb < 1024.0) String.format(Locale.US, "%.1f KB", kb)
        else String.format(Locale.US, "%.2f MB", kb / 1024.0)
    }

    private fun readDisplayName(context: Context, uri: Uri, fallback: String): String {
        var name = fallback
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    name = cursor.getString(nameIndex)
                }
            }
        }
        return name
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        while (largest / (sampleSize * 2) >= maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val maxSide = maxOf(raw.width, raw.height)
        if (maxSide <= maxDim) return raw
        val scale = maxDim.toFloat() / maxSide.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        val scaled = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }

    fun compressImageToJpegBytes(
        context: Context,
        uri: Uri,
        maxDimension: Int,
        initialQuality: Int,
        maxBytes: Int
    ): ByteArray {
        var dim = maxDimension
        var quality = initialQuality
        repeat(6) {
            val bmp = decodeSampledBitmap(context, uri, dim) ?: error("Unable to read image.")
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            bmp.recycle()
            val bytes = baos.toByteArray()
            if (bytes.size <= maxBytes) return bytes
            if (quality > 45) quality -= 12 else dim = (dim * 0.78f).toInt().coerceAtLeast(160)
        }
        error("Image is too large even after compression. Please pick a smaller image.")
    }

    fun encodeImageUriForCloud(
        context: Context,
        uri: Uri,
        subfolder: String,
        maxDimension: Int,
        initialQuality: Int,
        maxBase64Chars: Int
    ): Result<EncodedImageResult> {
        return runCatching {
            val rawName = readDisplayName(context, uri, "image_${System.currentTimeMillis()}.jpg")
            val baseName = rawName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9._-]"), "_").take(100)
            val jpegName = "${baseName.ifBlank { "photo" }}.jpg"
            val maxRawBytes = (maxBase64Chars * 3) / 4 - 64
            val bytes = compressImageToJpegBytes(context, uri, maxDimension, initialQuality, maxRawBytes)
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            require(b64.length <= maxBase64Chars) { "Image is too large to upload. Try a smaller photo." }

            val targetDir = File(context.filesDir, "vault/$subfolder").apply { mkdirs() }
            val targetFile = File(targetDir, "${System.currentTimeMillis()}_$jpegName")
            FileOutputStream(targetFile).use { it.write(bytes) }

            EncodedImageResult(
                fileName = jpegName,
                mimeType = "image/jpeg",
                base64 = b64,
                byteSize = bytes.size.toLong(),
                localPath = targetFile.absolutePath
            )
        }
    }

    fun prepareStudyAttachmentFromUri(context: Context, uri: Uri): Result<PreparedUploadFile> {
        return runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri) ?: "application/octet-stream"
            val displayName = readDisplayName(context, uri, "attachment_${System.currentTimeMillis()}")
            val isImage = rawMime.startsWith("image/", ignoreCase = true)
            val isPdf = rawMime.equals("application/pdf", ignoreCase = true) ||
                displayName.endsWith(".pdf", ignoreCase = true)

            require(isImage || isPdf) { "Please attach a PDF or image file (JPG, PNG, WebP)." }

            if (isImage) {
                val bytes = compressImageToJpegBytes(
                    context = context,
                    uri = uri,
                    maxDimension = 1280,
                    initialQuality = 76,
                    maxBytes = 420_000
                )
                val cleanBase = displayName.substringBeforeLast('.').ifBlank { "note_image" }.take(120)
                PreparedUploadFile(
                    fileName = "$cleanBase.jpg",
                    mimeType = "image/jpeg",
                    bytes = bytes
                )
            } else {
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read selected PDF file.")
                require(bytes.isNotEmpty()) { "Selected PDF file is empty." }
                require(bytes.size <= 2_400_000) {
                    "PDF is ${formatFileSize(bytes.size.toLong())}. Direct uploads support PDFs up to 2.3 MB — compress it or use a Drive link."
                }
                val cleanName = if (displayName.endsWith(".pdf", ignoreCase = true)) displayName else "$displayName.pdf"
                PreparedUploadFile(
                    fileName = cleanName.take(160),
                    mimeType = "application/pdf",
                    bytes = bytes
                )
            }
        }
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun openAttachmentWithSystemViewer(context: Context, attachment: MaterialAttachment): Result<Unit> {
        return runCatching {
            val safeName = attachment.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
            val cacheDir = File(context.cacheDir, "attachments").apply { mkdirs() }
            val file = File(cacheDir, "${attachment.groupId}_$safeName")
            FileOutputStream(file).use { it.write(attachment.bytes) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, attachment.mimeType.ifBlank { if (attachment.isPdf) "application/pdf" else "image/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${attachment.fileName}"))
        }
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
            } ?: error("Unable to open destination file.")
        }
    }

    fun writeStudyMaterialToUri(context: Context, uri: Uri, material: StudyMaterial): Result<Unit> {
        return runCatching {
            val content = buildString {
                appendLine("==================================================")
                appendLine("NATIONAL YOUTH COMPUTER LITERACY MISSION & COACHING")
                appendLine("==================================================")
                appendLine("Title      : ${material.title}")
                appendLine("Section    : ${material.track}")
                appendLine("Subject    : ${material.subject}")
                appendLine("Course     : ${material.courseOrClass}")
                appendLine("Author     : ${material.authorName}")
                appendLine("--------------------------------------------------")
                appendLine()
                appendLine("OVERVIEW")
                appendLine(material.description)
                appendLine()
                appendLine("STUDY NOTES")
                appendLine(material.contentBody)
                if (material.externalUrl.isNotBlank()) {
                    appendLine()
                    appendLine("REFERENCE LINK: ${material.externalUrl}")
                }
                appendLine()
                appendLine("Downloaded via NYCLM Portal on ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())}")
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file.")
        }
    }

    fun writeIdCardPdfToUri(
        context: Context,
        uri: Uri,
        profile: UserProfile,
        studentPhotoPath: String?
    ): Result<Unit> {
        return runCatching {
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(600, 380, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val primaryColor = AndroidColor.parseColor("#0F2D7A")
            val accentColor = AndroidColor.parseColor(
                when (profile.trackEnum) {
                    CenterTrack.COMPUTER -> "#1B7F37"
                    CenterTrack.COACHING -> "#D96114"
                    CenterTrack.BOTH -> "#0F2D7A"
                }
            )
            val goldColor = AndroidColor.parseColor("#C99110")

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            // Card background
            paint.color = AndroidColor.parseColor("#F8FAFF")
            canvas.drawRoundRect(RectF(10f, 10f, 590f, 370f), 20f, 20f, paint)

            // Header band
            paint.color = primaryColor
            canvas.drawRoundRect(RectF(10f, 10f, 590f, 106f), 20f, 20f, paint)
            canvas.drawRect(RectF(10f, 70f, 590f, 106f), paint)

            // Accent stripe
            paint.color = accentColor
            canvas.drawRect(RectF(10f, 106f, 590f, 114f), paint)

            // Border
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = primaryColor
            canvas.drawRoundRect(RectF(10f, 10f, 590f, 370f), 20f, 20f, paint)
            paint.style = Paint.Style.FILL

            // Emblem logo
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.nyclm_logo)
            if (logo != null) {
                val logoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
                canvas.drawCircle(64f, 58f, 34f, logoBg)
                val dest = Rect(34, 28, 94, 88)
                canvas.drawBitmap(logo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            }

            // Header titles
            paint.color = AndroidColor.WHITE
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 18f
            canvas.drawText("NATIONAL YOUTH COMPUTER", 112f, 48f, paint)
            paint.textSize = 14f
            paint.color = AndroidColor.parseColor("#FFE082")
            canvas.drawText("LITERACY MISSION & COACHING CENTER", 112f, 70f, paint)
            paint.textSize = 11f
            paint.color = AndroidColor.parseColor("#D5E0FF")
            paint.typeface = Typeface.DEFAULT
            canvas.drawText("OFFICIAL DIGITAL IDENTITY CARD • ${profile.trackEnum.label.uppercase(Locale.US)}", 112f, 92f, paint)

            // Student Photo Box (prefers cloud-synced photoBase64, falls back to local file)
            val photoRect = RectF(34f, 136f, 166f, 294f)
            paint.color = AndroidColor.parseColor("#E6ECF8")
            canvas.drawRoundRect(photoRect, 12f, 12f, paint)
            val studentBmp: Bitmap? = decodeBase64ToBitmap(profile.photoBase64)
                ?: studentPhotoPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let {
                    runCatching { BitmapFactory.decodeFile(it) }.getOrNull()
                }
            if (studentBmp != null) {
                val destRect = RectF(36f, 138f, 164f, 292f)
                val clipPath = Path().apply { addRoundRect(destRect, 10f, 10f, Path.Direction.CW) }
                // Center-crop source rect so the portrait is never stretched
                val srcRatio = studentBmp.width.toFloat() / studentBmp.height.toFloat().coerceAtLeast(1f)
                val dstRatio = destRect.width() / destRect.height()
                val srcRect = if (srcRatio > dstRatio) {
                    val newW = (studentBmp.height * dstRatio).toInt().coerceAtLeast(1)
                    val offsetX = (studentBmp.width - newW) / 2
                    Rect(offsetX, 0, offsetX + newW, studentBmp.height)
                } else {
                    val newH = (studentBmp.width / dstRatio).toInt().coerceAtLeast(1)
                    val offsetY = (studentBmp.height - newH) / 2
                    Rect(0, offsetY, studentBmp.width, offsetY + newH)
                }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawBitmap(studentBmp, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                paint.color = primaryColor
                paint.textSize = 36f
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                val initials = profile.displayName.split(" ").filter { it.isNotBlank() }
                    .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "NY" }
                canvas.drawText(initials, 100f, 226f, paint)
                paint.textAlign = Paint.Align.LEFT
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = accentColor
            canvas.drawRoundRect(photoRect, 12f, 12f, paint)
            paint.style = Paint.Style.FILL

            // Student Details
            var y = 160f
            paint.color = primaryColor
            paint.textSize = 22f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(profile.displayName.take(28), 194f, y, paint)

            y += 26f
            paint.color = accentColor
            paint.textSize = 13f
            paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("UNIQUE ID: ${profile.uniqueId}", 194f, y, paint)

            val rows = listOf(
                "SECTION" to profile.trackEnum.label,
                "COURSE / CLASS" to profile.courseOrClass.ifBlank { "General Track" },
                "BATCH" to profile.batch.ifBlank { "Regular" },
                "ROLE" to profile.roleEnum.label,
                "PHONE" to profile.phone.ifBlank { "Registered" },
                "GUARDIAN" to profile.guardianName.ifBlank { "—" }
            )
            y += 30f
            for ((label, value) in rows) {
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = AndroidColor.parseColor("#5B6580")
                paint.textSize = 10f
                canvas.drawText(label, 194f, y, paint)
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = AndroidColor.parseColor("#111936")
                paint.textSize = 13f
                canvas.drawText(value.take(30), 312f, y, paint)
                y += 23f
            }

            // Footer strip
            val isSuspended = profile.idStatus.equals("SUSPENDED", ignoreCase = true)
            paint.color = if (isSuspended) AndroidColor.parseColor("#B3261E") else goldColor
            canvas.drawRect(RectF(10f, 326f, 590f, 330f), paint)
            paint.color = if (isSuspended) AndroidColor.parseColor("#B3261E") else AndroidColor.parseColor("#3E4968")
            paint.textSize = 10f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(
                if (isSuspended) "STATUS: SUSPENDED • Contact Center Office for Reactivation"
                else "Verified via NYCLM Digital Portal • Valid for Academic Session 2026–2027",
                34f, 353f, paint
            )
            paint.textAlign = Paint.Align.RIGHT
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = primaryColor
            canvas.drawText("AUTHORISED SIGNATORY", 566f, 353f, paint)

            pdf.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                pdf.writeTo(out)
            } ?: error("Unable to save PDF file.")
            pdf.close()
        }
    }

    fun writeCertificatePdfToUri(
        context: Context,
        uri: Uri,
        cert: CertificateRecord
    ): Result<Unit> {
        return runCatching {
            val pdf = PdfDocument()
            // Landscape A4-like proportion
            val pageInfo = PdfDocument.PageInfo.Builder(842, 595, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val navy = AndroidColor.parseColor("#0F2D7A")
            val emerald = AndroidColor.parseColor("#1B7F37")
            val gold = AndroidColor.parseColor("#C99110")
            val saffron = AndroidColor.parseColor("#D96114")

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = AndroidColor.parseColor("#FFFDF7")
            canvas.drawRect(0f, 0f, 842f, 595f, paint)

            // Double ornate border
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 10f
            paint.color = navy
            canvas.drawRect(22f, 22f, 820f, 573f, paint)
            paint.strokeWidth = 3f
            paint.color = gold
            canvas.drawRect(36f, 36f, 806f, 559f, paint)
            paint.style = Paint.Style.FILL

            // Corner ribbons
            paint.color = saffron
            canvas.drawRect(36f, 36f, 160f, 44f, paint)
            paint.color = emerald
            canvas.drawRect(682f, 551f, 806f, 559f, paint)

            // Center emblem
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.nyclm_logo)
            if (logo != null) {
                canvas.drawBitmap(logo, null, Rect(371, 56, 471, 156), Paint(Paint.FILTER_BITMAP_FLAG))
            }

            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            paint.color = navy
            paint.textSize = 26f
            canvas.drawText("NATIONAL YOUTH COMPUTER LITERACY MISSION", 421f, 192f, paint)

            paint.textSize = 13f
            paint.color = emerald
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("COMPUTER CENTER & COACHING INSTITUTE • CERTIFICATE OF COMPLETION", 421f, 218f, paint)

            // Decorative divider
            paint.color = gold
            canvas.drawRect(210f, 234f, 632f, 237f, paint)

            paint.color = AndroidColor.parseColor("#3E475C")
            paint.textSize = 16f
            paint.typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            canvas.drawText("This is proudly presented to", 421f, 274f, paint)

            paint.color = navy
            paint.textSize = 36f
            paint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            canvas.drawText(cert.studentName.uppercase(Locale.US), 421f, 322f, paint)

            paint.color = saffron
            paint.textSize = 13f
            paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("UNIQUE STUDENT ID: ${cert.studentUniqueId}", 421f, 348f, paint)

            paint.color = AndroidColor.parseColor("#2A3248")
            paint.textSize = 16f
            paint.typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            canvas.drawText("for successfully completing the course", 421f, 386f, paint)

            paint.color = emerald
            paint.textSize = 24f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(cert.courseName, 421f, 420f, paint)

            paint.color = AndroidColor.parseColor("#2A3248")
            paint.textSize = 15f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(
                "Duration: ${cert.duration}   •   Score: ${cert.percentage}%   •   Grade: ${cert.grade}",
                421f, 452f, paint
            )

            // Footer metadata
            paint.textAlign = Paint.Align.LEFT
            paint.color = navy
            paint.textSize = 12f
            paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            canvas.drawText("Certificate No: ${cert.certificateNo}", 76f, 512f, paint)
            paint.typeface = Typeface.DEFAULT
            paint.color = AndroidColor.parseColor("#4B556D")
            canvas.drawText("Issue Date: ${cert.issueDate}", 76f, 532f, paint)

            paint.textAlign = Paint.Align.RIGHT
            paint.color = navy
            paint.strokeWidth = 1.5f
            canvas.drawLine(580f, 506f, 766f, 506f, paint)
            paint.textSize = 13f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Director / Centre Head", 766f, 526f, paint)
            paint.textSize = 10f
            paint.color = emerald
            canvas.drawText("NYCLM VERIFIED RECORD", 766f, 542f, paint)

            pdf.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                pdf.writeTo(out)
            } ?: error("Unable to save PDF certificate.")
            pdf.close()
        }
    }

    fun writeAdminReportCsvToUri(
        context: Context,
        uri: Uri,
        users: List<UserProfile>,
        attendance: List<AttendanceRecord>,
        submissions: List<Submission>,
        fees: List<FeePayment>,
        certificates: List<CertificateRecord>
    ): Result<Unit> {
        return runCatching {
            val csv = buildString {
                appendLine("NYCLM Portal Comprehensive Report")
                appendLine("Generated On,${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}")
                appendLine()
                appendLine("SECTION SUMMARY")
                appendLine("Metric,Value")
                appendLine("Total Accounts,${users.size}")
                appendLine("Computer Center Students,${users.count { it.roleEnum.name == "STUDENT" && it.trackEnum.includesComputer }}")
                appendLine("Coaching Center Students,${users.count { it.roleEnum.name == "STUDENT" && it.trackEnum.includesCoaching }}")
                appendLine("Dual-Enrolled (Both),${users.count { it.roleEnum.name == "STUDENT" && it.trackEnum == CenterTrack.BOTH }}")
                appendLine("Teachers,${users.count { it.roleEnum.name == "TEACHER" }}")
                appendLine("Admins,${users.count { it.roleEnum.name == "ADMIN" }}")
                appendLine("Total Attendance Entries,${attendance.size}")
                appendLine("Present Entries,${attendance.count { it.status == "PRESENT" }}")
                appendLine("Total Submissions,${submissions.size}")
                appendLine("Graded Submissions,${submissions.count { it.status == "GRADED" }}")
                appendLine("Fees Collected (INR),${fees.filter { it.statusEnum == FeeStatus.PAID }.sumOf { it.amountInr }}")
                appendLine("Fees Pending Verification (INR),${fees.filter { it.statusEnum == FeeStatus.PENDING_VERIFICATION }.sumOf { it.amountInr }}")
                appendLine("Fees Due (INR),${fees.filter { it.statusEnum == FeeStatus.DUE }.sumOf { it.amountInr }}")
                appendLine("Certificates Issued,${certificates.size}")
                appendLine()
                appendLine("USER ROSTER")
                appendLine("Unique ID,Name,Role,ID Status,Track,Course/Class,Batch,Phone,Email,Created By Admin")
                users.forEach { u ->
                    appendLine(
                        listOf(
                            u.uniqueId, u.displayName, u.role, u.idStatus, u.track,
                            u.courseOrClass, u.batch, u.phone, u.email.ifBlank { "None" },
                            if (u.createdByAdmin) "Yes" else "No"
                        ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
                    )
                }
                appendLine()
                appendLine("FEE LEDGER")
                appendLine("Unique ID,Student Name,Track,Title,Month,Amount INR,Status,Method,Ref,Receipt No")
                fees.forEach { f ->
                    appendLine(
                        listOf(
                            f.studentUniqueId, f.studentName, f.track, f.title, f.monthLabel,
                            f.amountInr.toString(), f.status, f.paymentMethod, f.transactionRef, f.receiptNo
                        ).joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }
                    )
                }
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to write CSV report.")
        }
    }
}
