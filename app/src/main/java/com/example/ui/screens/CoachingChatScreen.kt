package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.EncodedAudioResult
import com.example.data.EncodedImageResult
import com.example.data.FileExportHelper
import com.example.data.VoiceNoteRecorder
import com.example.data.VoicePlaybackController
import com.example.data.createPresenceAvatarThumbnail
import com.example.data.formatAudioDuration
import com.example.model.AnnouncementCategory
import com.example.model.AnnouncementPriority
import com.example.model.ChatBackgroundPreset
import com.example.model.ChatMessage
import com.example.model.ChatPresence
import com.example.model.ChatSettings
import com.example.model.TrackFilter
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.Base64ImageView
import com.example.ui.components.ChatWallpaperPickerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.chatPresetBrush
import com.example.ui.components.isDarkWallpaper
import com.example.ui.theme.CrestGold
import com.example.ui.theme.CrestGoldContainer
import com.example.ui.theme.MissionEmerald
import com.example.ui.theme.MissionEmeraldContainer
import com.example.ui.theme.MissionEmeraldDark
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyContainer
import com.example.ui.theme.SaffronAmber
import com.example.ui.theme.SaffronAmberContainer
import com.example.ui.theme.SaffronAmberDark
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val MAX_CHAT_IMAGE_BASE64_CHARS = 450_000

@Composable
fun CoachingChatScreen(
    profile: UserProfile,
    messages: List<ChatMessage>,
    isLoading: Boolean,
    errorMessage: String?,
    presenceList: List<ChatPresence> = emptyList(),
    chatSettings: ChatSettings = ChatSettings(),
    allUsers: List<UserProfile> = emptyList(),
    onSendMessage: suspend (text: String, image: EncodedImageResult?, audio: EncodedAudioResult?) -> Result<Unit>,
    onDeleteMessage: (ChatMessage) -> Unit,
    onUpdatePresence: (isOnline: Boolean, isTyping: Boolean, avatarThumbnailBase64: String?) -> Unit = { _, _, _ -> },
    onUpdateChatBackground: (preset: ChatBackgroundPreset, customImageBase64: String?) -> Unit = { _, _ -> },
    onPostAnnouncement: (
        title: String,
        body: String,
        category: AnnouncementCategory,
        track: TrackFilter,
        priority: AnnouncementPriority,
        shareToChat: Boolean
    ) -> Unit = { _, _, _, _, _, _ -> },
    onOpenProfile: () -> Unit = {},
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isStaff = profile.roleEnum == UserRole.ADMIN || profile.roleEnum == UserRole.TEACHER
    val isAdmin = profile.roleEnum == UserRole.ADMIN
    val hasAccess = isStaff || profile.trackEnum.includesCoaching

    if (!hasAccess) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.Lock,
                title = "Coaching Center Chat Only",
                message = "This discussion room is for Coaching Center students, dual-enrolled (Both) students, teachers, and Admin. Add Coaching Center in your profile to join the chat.",
                action = {
                    Button(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("chat_locked_edit_profile_button")
                    ) {
                        Text("Open My Profile")
                    }
                }
            )
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var draftText by remember { mutableStateOf("") }
    var pendingImage by remember { mutableStateOf<EncodedImageResult?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }

    var previewMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var messageToDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var imageBytesToSave by remember { mutableStateOf<ByteArray?>(null) }

    // Voice recorder & playback controller
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember(context) { VoicePlaybackController(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var audioPosMs by remember { mutableIntStateOf(0) }
    var audioDurMs by remember { mutableIntStateOf(0) }

    // Avatar lookup maps
    var myAvatarThumb by remember(profile.photoBase64) { mutableStateOf<String?>(null) }
    val presenceMap = remember(presenceList) {
        presenceList.associateBy { it.userId.ifBlank { it.id } }
    }
    val userPhotoMap = remember(allUsers) {
        allUsers.associate { it.userId to it.photoBase64 }
    }

    // Periodic clock for online/typing freshness
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(5_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val onlineMembers = remember(presenceList, nowMillis) {
        presenceList.filter { it.isEffectivelyOnline(nowMillis) }
    }
    val typingOthers = remember(presenceList, nowMillis, profile.userId) {
        presenceList.filter {
            it.userId != profile.userId && it.isEffectivelyTyping(nowMillis)
        }
    }

    // Compress avatar thumbnail once when profile photo changes
    LaunchedEffect(profile.photoBase64) {
        myAvatarThumb = createPresenceAvatarThumbnail(profile.photoBase64)
        onUpdatePresence(true, draftText.isNotBlank(), myAvatarThumb)
    }

    // Presence online/offline lifecycle + heartbeat every 20s
    DisposableEffect(profile.userId) {
        onUpdatePresence(true, false, myAvatarThumb)
        onDispose {
            onUpdatePresence(false, false, null)
            voiceRecorder.stopAndDiscard()
            voicePlayer.stop()
        }
    }
    LaunchedEffect(profile.userId, myAvatarThumb) {
        while (isActive) {
            delay(20_000L)
            onUpdatePresence(true, draftText.isNotBlank(), myAvatarThumb)
        }
    }

    // Typing indicator debounced updates
    LaunchedEffect(draftText) {
        if (draftText.isNotBlank()) {
            onUpdatePresence(true, true, myAvatarThumb)
            delay(4_000L)
            onUpdatePresence(true, false, null)
        } else {
            onUpdatePresence(true, false, null)
        }
    }

    // Voice recording timer (caps at 60s and auto-sends)
    LaunchedEffect(isRecordingVoice) {
        if (!isRecordingVoice) {
            recordingSeconds = 0L
            return@LaunchedEffect
        }
        recordingSeconds = 0L
        while (isActive && isRecordingVoice) {
            delay(1_000L)
            recordingSeconds += 1L
            if (recordingSeconds >= 60L) {
                isRecordingVoice = false
                scope.launch {
                    isSending = true
                    val res = voiceRecorder.stopAndEncode()
                    res.onSuccess { audio ->
                        onSendMessage("", null, audio)
                    }.onFailure { err ->
                        onMessage(err.localizedMessage ?: "Failed to save voice note.")
                    }
                    isSending = false
                }
            }
        }
    }

    // Poll playback progress while audio is playing
    LaunchedEffect(playingMsgId, isAudioPlaying) {
        while (isActive && playingMsgId != null && isAudioPlaying) {
            audioPosMs = voicePlayer.currentPositionMs()
            val d = voicePlayer.currentDurationMs()
            if (d > 0) audioDurMs = d
            delay(250L)
        }
    }

    val startVoiceRecording: () -> Unit = {
        voicePlayer.stop()
        playingMsgId = null
        isAudioPlaying = false
        voiceRecorder.startRecording()
            .onSuccess { isRecordingVoice = true }
            .onFailure { err ->
                isRecordingVoice = false
                onMessage(err.localizedMessage ?: "Unable to start microphone.")
            }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            onMessage("Microphone permission is required to send voice messages.")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingImage = true
            val result = withContext(Dispatchers.IO) {
                FileExportHelper.encodeImageUriForCloud(
                    context = context,
                    uri = uri,
                    subfolder = "chat_uploads",
                    maxDimension = 1280,
                    initialQuality = 78,
                    maxBase64Chars = MAX_CHAT_IMAGE_BASE64_CHARS
                )
            }
            isProcessingImage = false
            result.onSuccess { encoded ->
                pendingImage = encoded
            }.onFailure { err ->
                onMessage(err.localizedMessage ?: "Could not load selected image.")
            }
        }
    }

    val saveImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { destUri: Uri? ->
        val bytes = imageBytesToSave
        imageBytesToSave = null
        if (destUri == null || bytes == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                FileExportHelper.writeBytesToUri(context, destUri, bytes)
            }
            res.onSuccess { onMessage("Image saved to device.") }
                .onFailure { onMessage(it.localizedMessage ?: "Failed to save image.") }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val isDarkBg = chatSettings.isDarkWallpaper()
    val defaultBg = MaterialTheme.colorScheme.background

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(defaultBg)
    ) {
        // Coaching Chat Header Strip with Online Count, Typing Status & Admin Wallpaper Button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                SaffronAmberContainer.copy(alpha = 0.65f),
                                RoyalNavyContainer.copy(alpha = 0.45f)
                            )
                        )
                    )
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SaffronAmber),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = "Coaching group chat",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Coaching Center Chat",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val typingText = when {
                            typingOthers.size == 1 -> "${typingOthers.first().displayName} is typing…"
                            typingOthers.size > 1 -> "${typingOthers.size} people typing…"
                            else -> null
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (onlineMembers.isNotEmpty()) MissionEmerald else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(8.dp)
                            ) {}
                            Text(
                                text = typingText ?: "${onlineMembers.size.coerceAtLeast(1)} online • ${messages.size} messages",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (typingText != null) FontWeight.Bold else FontWeight.Normal,
                                color = if (typingText != null) MissionEmeraldDark else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { showWallpaperDialog = true },
                            modifier = Modifier.testTag("chat_wallpaper_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = "Change chat background",
                                tint = RoyalNavy
                            )
                        }
                    } else {
                        StatusPill(
                            text = when (profile.roleEnum) {
                                UserRole.TEACHER -> "TEACHER"
                                else -> if (profile.trackEnum.includesComputer) "BOTH" else "COACHING"
                            },
                            containerColor = when (profile.roleEnum) {
                                UserRole.TEACHER -> MissionEmeraldContainer
                                else -> SaffronAmberContainer
                            },
                            contentColor = when (profile.roleEnum) {
                                UserRole.TEACHER -> MissionEmeraldDark
                                else -> SaffronAmberDark
                            }
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                }

                // Online Members Avatar Strip
                if (onlineMembers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        onlineMembers.take(15).forEach { member ->
                            val photo = member.photoBase64.ifBlank { userPhotoMap[member.userId].orEmpty() }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, MissionEmerald.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 3.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    ChatAvatar(
                                        name = member.displayName,
                                        role = member.roleEnum,
                                        photoBase64 = photo,
                                        isOnline = true,
                                        sizeDp = 22
                                    )
                                    Text(
                                        text = if (member.userId == profile.userId) "You" else member.displayName.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Message List with Live Wallpaper Background
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(chatPresetBrush(chatSettings.preset, defaultBg))
        ) {
            if (chatSettings.preset == ChatBackgroundPreset.CUSTOM_IMAGE &&
                chatSettings.backgroundImageBase64.isNotBlank()
            ) {
                Base64ImageView(
                    base64 = chatSettings.backgroundImageBase64,
                    contentDescription = "Chat background wallpaper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                )
            }

            when {
                isLoading && messages.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                errorMessage != null && messages.isEmpty() -> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Forum,
                            title = "Chat unavailable",
                            message = errorMessage
                        )
                    }
                }
                messages.isEmpty() -> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Forum,
                            title = "Start the conversation",
                            message = "Coaching Center students and Admin can chat, share photos, and send voice notes here."
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_message_list"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = messages,
                            key = { index, msg -> msg.id.ifBlank { "tmp_$index" } }
                        ) { index, msg ->
                            val currentDay = formatDayKey(msg.createdAt?.toDate())
                            val prevDay = if (index > 0) formatDayKey(messages[index - 1].createdAt?.toDate()) else null
                            if (currentDay != prevDay) {
                                DaySeparatorChip(label = formatDayLabel(msg.createdAt?.toDate()))
                                Spacer(Modifier.height(4.dp))
                            }

                            val isMine = msg.senderUid == profile.userId
                            val canDelete = isMine || isAdmin
                            val senderPresence = presenceMap[msg.senderUid]
                            val senderPhoto = when {
                                isMine && profile.photoBase64.isNotBlank() -> profile.photoBase64
                                !senderPresence?.photoBase64.isNullOrBlank() -> senderPresence!!.photoBase64
                                else -> userPhotoMap[msg.senderUid].orEmpty()
                            }
                            val senderOnline = senderPresence?.isEffectivelyOnline(nowMillis) == true
                            val showSenderHeader = !isMine && (
                                index == 0 ||
                                    messages[index - 1].senderUid != msg.senderUid ||
                                    currentDay != prevDay
                                )

                            if (msg.isAnnouncement) {
                                ChatAnnouncementCard(
                                    message = msg,
                                    canDelete = canDelete,
                                    onDeleteClick = { if (canDelete) messageToDelete = msg }
                                )
                            } else {
                                ChatMessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    isDarkWallpaper = isDarkBg,
                                    senderPhotoBase64 = senderPhoto,
                                    senderIsOnline = senderOnline,
                                    showSenderHeader = showSenderHeader,
                                    canDelete = canDelete,
                                    showAdminDeleteButton = isAdmin,
                                    isThisPlaying = playingMsgId == msg.id && isAudioPlaying,
                                    playbackProgress = if (playingMsgId == msg.id && audioDurMs > 0) {
                                        (audioPosMs.toFloat() / audioDurMs.toFloat()).coerceIn(0f, 1f)
                                    } else 0f,
                                    onToggleVoicePlay = {
                                        voicePlayer.togglePlay(
                                            messageId = msg.id,
                                            audioBase64 = msg.audioBase64,
                                            onStateChanged = { activeId, playing, posMs, durMs ->
                                                playingMsgId = activeId
                                                isAudioPlaying = playing
                                                audioPosMs = posMs
                                                audioDurMs = durMs
                                            },
                                            onError = onMessage
                                        )
                                    },
                                    onImageClick = { previewMessage = msg },
                                    onDeleteClick = { if (canDelete) messageToDelete = msg }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pending Image Preview Strip
        AnimatedVisibility(visible = pendingImage != null || isProcessingImage) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val img = pendingImage
                    if (isProcessingImage) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = "Preparing photo…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (img != null) {
                        Base64ImageView(
                            base64 = img.base64,
                            contentDescription = "Selected photo preview",
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = img.fileName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${FileExportHelper.formatFileSize(img.byteSize)} • Ready to send",
                                style = MaterialTheme.typography.labelSmall,
                                color = MissionEmeraldDark
                            )
                        }
                        IconButton(
                            onClick = { pendingImage = null },
                            modifier = Modifier.testTag("chat_remove_pending_image")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove selected image",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Composer Bar (Text / Image / Voice Note Recording)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp
        ) {
            if (isRecordingVoice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = {
                            isRecordingVoice = false
                            voiceRecorder.stopAndDiscard()
                        },
                        modifier = Modifier.testTag("chat_cancel_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Cancel voice recording",
                            tint = StatusError
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StatusErrorContainer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = StatusError,
                                modifier = Modifier.size(10.dp)
                            ) {}
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = StatusError,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Recording ${formatAudioDuration(recordingSeconds)} / 1:00",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusError
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            isRecordingVoice = false
                            scope.launch {
                                isSending = true
                                val encoded = voiceRecorder.stopAndEncode()
                                encoded.onSuccess { audio ->
                                    onSendMessage("", null, audio)
                                }.onFailure { err ->
                                    onMessage(err.localizedMessage ?: "Voice note failed.")
                                }
                                isSending = false
                            }
                        },
                        shape = CircleShape,
                        color = MissionEmerald,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_voice_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send voice message",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isStaff) {
                        IconButton(
                            onClick = { showAnnouncementDialog = true },
                            enabled = !isSending,
                            modifier = Modifier.testTag("chat_announce_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = "Post official announcement",
                                tint = RoyalNavy,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isSending && !isProcessingImage,
                        modifier = Modifier.testTag("chat_pick_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Share image",
                            tint = SaffronAmber,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { if (it.length <= 2000) draftText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        placeholder = {
                            Text(
                                text = if (pendingImage != null) "Add a caption (optional)…"
                                else "Message coaching group…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 4,
                        enabled = !isSending,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RoyalNavy,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        )
                    )

                    val hasTextOrImage = draftText.isNotBlank() || pendingImage != null
                    if (hasTextOrImage) {
                        Surface(
                            onClick = {
                                if (isSending || isProcessingImage) return@Surface
                                val textToSend = draftText
                                val imageToSend = pendingImage
                                scope.launch {
                                    isSending = true
                                    val result = onSendMessage(textToSend, imageToSend, null)
                                    isSending = false
                                    result.onSuccess {
                                        draftText = ""
                                        pendingImage = null
                                        onUpdatePresence(true, false, null)
                                    }
                                }
                            },
                            enabled = !isSending && !isProcessingImage,
                            shape = CircleShape,
                            color = RoyalNavy,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                if (isSending) return@Surface
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    startVoiceRecording()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !isSending,
                            shape = CircleShape,
                            color = SaffronAmber,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_record_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Record voice message",
                                        tint = Color.White,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Delete confirmation dialog
    val toDelete = messageToDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = StatusError) },
            title = { Text("Delete message?") },
            text = {
                Text(
                    when {
                        toDelete.hasVoice -> "This voice message will be permanently deleted for everyone in Coaching Chat."
                        toDelete.hasImage && toDelete.text.isBlank() -> "This shared image will be removed for everyone in Coaching Chat."
                        else -> "This message will be permanently deleted for everyone in Coaching Chat."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (playingMsgId == toDelete.id) {
                            voicePlayer.stop()
                            playingMsgId = null
                            isAudioPlaying = false
                        }
                        onDeleteMessage(toDelete)
                        if (previewMessage?.id == toDelete.id) previewMessage = null
                        messageToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.testTag("chat_confirm_delete_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Full-screen zoomable image preview dialog
    val viewing = previewMessage
    if (viewing != null && viewing.hasImage) {
        ChatImageViewerDialog(
            message = viewing,
            canDelete = viewing.senderUid == profile.userId || isAdmin,
            onDismiss = { previewMessage = null },
            onSave = {
                val bytes = runCatching { Base64.decode(viewing.imageBase64, Base64.DEFAULT) }.getOrNull()
                if (bytes != null) {
                    imageBytesToSave = bytes
                    val fileName = viewing.imageFileName.ifBlank { "nyclm_chat_${System.currentTimeMillis()}.jpg" }
                    saveImageLauncher.launch(fileName)
                } else {
                    onMessage("Unable to prepare image for saving.")
                }
            },
            onDelete = { messageToDelete = viewing }
        )
    }

    if (showAnnouncementDialog) {
        PostAnnouncementDialog(
            onDismiss = { showAnnouncementDialog = false },
            onPost = { title, body, category, track, priority, shareToChat ->
                onPostAnnouncement(title, body, category, track, priority, shareToChat)
                showAnnouncementDialog = false
            },
            defaultShareToChat = true
        )
    }

    if (showWallpaperDialog && isAdmin) {
        ChatWallpaperPickerDialog(
            currentSettings = chatSettings,
            onSelectPreset = { preset -> onUpdateChatBackground(preset, null) },
            onSelectCustomImage = { base64 ->
                onUpdateChatBackground(ChatBackgroundPreset.CUSTOM_IMAGE, base64)
            },
            onDismiss = { showWallpaperDialog = false },
            onMessage = onMessage
        )
    }
}

@Composable
private fun ChatAvatar(
    name: String,
    role: UserRole,
    photoBase64: String,
    isOnline: Boolean,
    sizeDp: Int = 34
) {
    val avatarBg = when (role) {
        UserRole.ADMIN -> CrestGoldContainer
        UserRole.TEACHER -> MissionEmeraldContainer
        UserRole.STUDENT -> SaffronAmberContainer
    }
    val avatarFg = when (role) {
        UserRole.ADMIN -> Color(0xFF5A3E00)
        UserRole.TEACHER -> MissionEmeraldDark
        UserRole.STUDENT -> SaffronAmberDark
    }
    Box(modifier = Modifier.size(sizeDp.dp)) {
        if (photoBase64.isNotBlank()) {
            Base64ImageView(
                base64 = photoBase64,
                contentDescription = "$name profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = CircleShape,
                color = avatarBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val initials = name.split(" ").filter { it.isNotBlank() }
                        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "NY" }
                    Text(
                        text = initials,
                        style = if (sizeDp <= 24) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        color = avatarFg,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (isOnline && sizeDp >= 28) {
            Surface(
                shape = CircleShape,
                color = MissionEmerald,
                border = BorderStroke(1.5.dp, Color.White),
                modifier = Modifier
                    .size(10.dp)
                    .align(Alignment.BottomEnd)
            ) {}
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatAnnouncementCard(
    message: ChatMessage,
    canDelete: Boolean,
    onDeleteClick: () -> Unit
) {
    val isUrgent = message.announcementPriority.equals("URGENT", ignoreCase = true)
    val accent = if (isUrgent) StatusError else RoyalNavy
    val container = if (isUrgent) StatusErrorContainer.copy(alpha = 0.85f)
    else RoyalNavyContainer.copy(alpha = 0.9f)
    val categoryLabel = message.announcementCategory.takeIf { it.isNotBlank() }?.let {
        AnnouncementCategory.fromRaw(it).label
    } ?: "Notice"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = {},
                onLongClick = { if (canDelete) onDeleteClick() }
            ),
        shape = RoundedCornerShape(18.dp),
        color = container,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isUrgent) Icons.Rounded.NotificationsActive else Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    StatusPill(
                        text = if (isUrgent) "URGENT" else "ANNOUNCEMENT",
                        containerColor = accent,
                        contentColor = Color.White
                    )
                    StatusPill(
                        text = categoryLabel,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = accent
                    )
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("chat_delete_announcement_${message.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete announcement",
                            tint = StatusError,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            if (message.announcementTitle.isNotBlank()) {
                Text(
                    text = message.announcementTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (message.text.isNotBlank()) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Posted by ${message.senderName} (${message.senderRoleEnum.label})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatMessageTime(message.createdAt?.toDate()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isDarkWallpaper: Boolean,
    senderPhotoBase64: String,
    senderIsOnline: Boolean,
    showSenderHeader: Boolean,
    canDelete: Boolean,
    showAdminDeleteButton: Boolean,
    isThisPlaying: Boolean,
    playbackProgress: Float,
    onToggleVoicePlay: () -> Unit,
    onImageClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val role = message.senderRoleEnum
    val isSenderAdmin = role == UserRole.ADMIN
    val isSenderTeacher = role == UserRole.TEACHER

    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    }

    val bubbleColor = when {
        isMine -> RoyalNavy
        else -> MaterialTheme.colorScheme.surface
    }
    val bubbleBorder = when {
        isMine -> null
        isSenderAdmin -> BorderStroke(1.25.dp, CrestGold.copy(alpha = 0.85f))
        isSenderTeacher -> BorderStroke(1.dp, MissionEmerald.copy(alpha = 0.65f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        // Delete button positioned neatly beside my message for Admin
        if (isMine && canDelete && showAdminDeleteButton) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("chat_delete_msg_${message.id}")
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete message",
                    tint = if (isDarkWallpaper) Color(0xFFFFB4AB) else StatusError.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (!isMine) {
            // Always show sender profile picture next to their messages
            ChatAvatar(
                name = message.senderName,
                role = role,
                photoBase64 = senderPhotoBase64,
                isOnline = senderIsOnline,
                sizeDp = 34
            )
            Spacer(Modifier.width(7.dp))
        }

        Column(
            modifier = Modifier.widthIn(max = 264.dp),
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
        ) {
            if (showSenderHeader && !isMine) {
                Row(
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkWallpaper) Color.White else MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    when (role) {
                        UserRole.ADMIN -> StatusPill(
                            text = "ADMIN",
                            containerColor = CrestGoldContainer,
                            contentColor = Color(0xFF5A3E00),
                            icon = Icons.Rounded.AdminPanelSettings
                        )
                        UserRole.TEACHER -> StatusPill(
                            text = "TEACHER",
                            containerColor = MissionEmeraldContainer,
                            contentColor = MissionEmeraldDark,
                            icon = Icons.Rounded.School
                        )
                        UserRole.STUDENT -> if (message.senderCourse.isNotBlank()) {
                            Text(
                                text = message.senderCourse,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkWallpaper) Color(0xFFD6E2FF) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Surface(
                shape = bubbleShape,
                color = bubbleColor,
                border = bubbleBorder,
                tonalElevation = if (isMine) 0.dp else 1.dp,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = { if (message.hasImage) onImageClick() },
                        onLongClick = { if (canDelete) onDeleteClick() }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (message.hasImage && message.text.isBlank() && !message.hasVoice) 4.dp else 10.dp,
                        vertical = if (message.hasImage && message.text.isBlank() && !message.hasVoice) 4.dp else 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.hasImage) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 250.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onImageClick() }
                        ) {
                            Base64ImageView(
                                base64 = message.imageBase64,
                                contentDescription = "Shared photo by ${message.senderName}",
                                modifier = Modifier.fillMaxWidth(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    if (message.hasVoice) {
                        Row(
                            modifier = Modifier
                                .widthIn(min = 190.dp)
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = onToggleVoicePlay,
                                shape = CircleShape,
                                color = if (isMine) Color.White.copy(alpha = 0.2f) else RoyalNavy.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .testTag("chat_voice_play_${message.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isThisPlaying) "Pause voice message" else "Play voice message",
                                        tint = if (isMine) Color.White else RoyalNavy,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LinearProgressIndicator(
                                    progress = { if (isThisPlaying || playbackProgress > 0f) playbackProgress else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (isMine) SaffronAmber else RoyalNavy,
                                    trackColor = if (isMine) Color.White.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Voice note",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) Color(0xFFD5E1FF) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatAudioDuration(message.audioDurationSec),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) Color.White else RoyalNavy
                                    )
                                }
                            }
                        }
                    }

                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = if (message.hasImage) Modifier.padding(horizontal = 2.dp) else Modifier
                        )
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(
                                end = if (message.hasImage && message.text.isBlank() && !message.hasVoice) 6.dp else 0.dp,
                                bottom = if (message.hasImage && message.text.isBlank() && !message.hasVoice) 2.dp else 0.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = formatMessageTime(message.createdAt?.toDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMine) Color(0xFFD5E1FF) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Visible Admin delete icon on every other user's message, voice note, or image
        if (!isMine && canDelete && showAdminDeleteButton) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("chat_delete_msg_${message.id}")
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete message",
                    tint = if (isDarkWallpaper) Color(0xFFFFB4AB) else StatusError.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Show my own profile picture on the right side too
        if (isMine) {
            Spacer(Modifier.width(7.dp))
            ChatAvatar(
                name = message.senderName,
                role = role,
                photoBase64 = senderPhotoBase64,
                isOnline = true,
                sizeDp = 30
            )
        }
    }
}

@Composable
private fun DaySeparatorChip(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ChatImageViewerDialog(
    message: ChatMessage,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit
) {
    val imageBitmap = remember(message.imageBase64) {
        FileExportHelper.decodeBase64ToBitmap(message.imageBase64)?.asImageBitmap()
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Full-size photo by ${message.senderName}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                if (newScale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("chat_image_viewer_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close photo viewer",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatDayLabel(message.createdAt?.toDate())} • ${formatMessageTime(message.createdAt?.toDate())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD5E1FF)
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete image message",
                            tint = Color(0xFFFFB4AB)
                        )
                    }
                }
                IconButton(
                    onClick = onSave,
                    modifier = Modifier.testTag("chat_image_viewer_save")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Save image to device",
                        tint = Color.White
                    )
                }
            }

            if (message.text.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    color = Color.Black.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

private fun formatMessageTime(date: Date?): String {
    if (date == null) return "Sending…"
    return SimpleDateFormat("hh:mm a", Locale.US).format(date)
}

private fun formatDayKey(date: Date?): String {
    if (date == null) return "pending"
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
}

private fun formatDayLabel(date: Date?): String {
    if (date == null) return "Today"
    val cal = Calendar.getInstance()
    val todayKey = formatDayKey(cal.time)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = formatDayKey(cal.time)
    val key = formatDayKey(date)
    return when (key) {
        todayKey -> "Today"
        yesterdayKey -> "Yesterday"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.US).format(date)
    }
}
