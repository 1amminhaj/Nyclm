package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AnnouncementNotificationHelper
import com.example.data.AnnouncementSyncScheduler
import com.example.data.AppForegroundTracker
import com.example.data.AppUpdateHelper
import com.example.data.PortalRepository
import com.example.data.performSignOut
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ForceUpdateDialog
import com.example.ui.components.InstallUnknownSourcesDialog
import com.example.ui.components.NyclmLogoEmblem
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CampusScreen
import com.example.ui.screens.CoachingChatScreen
import com.example.ui.screens.DocumentsAndCardsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.theme.NyclmTheme
import com.example.viewmodel.PortalViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest

enum class PortalTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    STUDY("Study", Icons.Rounded.Assignment, Icons.Outlined.Assignment, "nav_study"),
    CHAT("Chat", Icons.Rounded.Forum, Icons.Outlined.Forum, "nav_chat"),
    VAULT("Vault", Icons.Rounded.FolderShared, Icons.Outlined.FolderShared, "nav_vault"),
    CAMPUS("Campus", Icons.Rounded.EventAvailable, Icons.Outlined.EventAvailable, "nav_campus"),
    ADMIN("Manage", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
}

class MainActivity : ComponentActivity() {
    private var openNoticesTrigger by mutableIntStateOf(0)
    private var openChatTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AnnouncementNotificationHelper.ensureChannel(this)
        AnnouncementSyncScheduler.ensureScheduled(this)
        handleNotificationIntent(intent)
        setContent {
            NyclmTheme {
                NyclmPortalRoot(
                    openNoticesTrigger = openNoticesTrigger,
                    openChatTrigger = openChatTrigger
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        when (intent?.getStringExtra(AnnouncementNotificationHelper.EXTRA_OPEN_TAB)) {
            AnnouncementNotificationHelper.TAB_NOTICES -> openNoticesTrigger++
            AnnouncementNotificationHelper.TAB_CHAT -> openChatTrigger++
        }
    }
}

@Composable
private fun NyclmPortalRoot(
    openNoticesTrigger: Int,
    openChatTrigger: Int
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val context = LocalContext.current
        key(uid) {
            val viewModel: PortalViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        PortalViewModel(
                            currentUserId = uid,
                            repository = PortalRepository(context.applicationContext)
                        )
                    }
                }
            )
            AuthenticatedPortalApp(
                viewModel = viewModel,
                fallbackName = user.displayName ?: "",
                fallbackEmail = user.email ?: "",
                openNoticesTrigger = openNoticesTrigger,
                openChatTrigger = openChatTrigger
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedPortalApp(
    viewModel: PortalViewModel,
    fallbackName: String,
    fallbackEmail: String,
    openNoticesTrigger: Int,
    openChatTrigger: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val selectedTrackFilter by viewModel.selectedTrackFilter.collectAsStateWithLifecycle()

    val materialsState by viewModel.materialsState.collectAsStateWithLifecycle()
    val assignmentsState by viewModel.assignmentsState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val documentsState by viewModel.myDocumentsState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val feesState by viewModel.feesState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val certificatesState by viewModel.certificatesState.collectAsStateWithLifecycle()
    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val inspectedDocsState by viewModel.inspectedDocumentsState.collectAsStateWithLifecycle()
    val coachingMessagesState by viewModel.coachingMessagesState.collectAsStateWithLifecycle()
    val chatPresenceState by viewModel.chatPresenceState.collectAsStateWithLifecycle()
    val chatSettingsState by viewModel.chatSettingsState.collectAsStateWithLifecycle()

    val onSignOut: () -> Unit = {
        AnnouncementSyncScheduler.cancelAll(context)
        AnnouncementNotificationHelper.clearCachedAlertProfile(context)
        performSignOut(credentialManager, scope)
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.Person,
                    title = "Could not load your profile",
                    message = state.message
                )
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                OnboardingScreen(
                    initialName = fallbackName,
                    userEmail = fallbackEmail,
                    isBusy = isBusy,
                    onSubmit = { name, track, course, batch, phone, guardian ->
                        viewModel.completeOnboarding(name, track, course, batch, phone, guardian)
                    },
                    onSignOut = onSignOut
                )
            } else {
                PortalScaffold(
                    profile = profile,
                    materials = (materialsState as? UiState.Success)?.data.orEmpty(),
                    assignments = (assignmentsState as? UiState.Success)?.data.orEmpty(),
                    submissions = (submissionsState as? UiState.Success)?.data.orEmpty(),
                    documents = (documentsState as? UiState.Success)?.data.orEmpty(),
                    attendance = (attendanceState as? UiState.Success)?.data.orEmpty(),
                    fees = (feesState as? UiState.Success)?.data.orEmpty(),
                    announcements = (announcementsState as? UiState.Success)?.data.orEmpty(),
                    certificates = (certificatesState as? UiState.Success)?.data.orEmpty(),
                    allUsers = (allUsersState as? UiState.Success)?.data.orEmpty(),
                    inspectedDocs = (inspectedDocsState as? UiState.Success)?.data.orEmpty(),
                    coachingMessagesState = coachingMessagesState,
                    chatPresenceState = chatPresenceState,
                    chatSettingsState = chatSettingsState,
                    selectedTrackFilter = selectedTrackFilter,
                    openNoticesTrigger = openNoticesTrigger,
                    openChatTrigger = openChatTrigger,
                    snackbarHostState = snackbarHostState,
                    viewModel = viewModel,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PortalScaffold(
    profile: UserProfile,
    materials: List<com.example.model.StudyMaterial>,
    assignments: List<com.example.model.Assignment>,
    submissions: List<com.example.model.Submission>,
    documents: List<com.example.model.StudentDocument>,
    attendance: List<com.example.model.AttendanceRecord>,
    fees: List<com.example.model.FeePayment>,
    announcements: List<com.example.model.Announcement>,
    certificates: List<com.example.model.CertificateRecord>,
    allUsers: List<UserProfile>,
    inspectedDocs: List<com.example.model.StudentDocument>,
    coachingMessagesState: UiState<List<com.example.model.ChatMessage>>,
    chatPresenceState: UiState<List<com.example.model.ChatPresence>>,
    chatSettingsState: UiState<com.example.model.ChatSettings>,
    selectedTrackFilter: com.example.model.TrackFilter,
    openNoticesTrigger: Int,
    openChatTrigger: Int,
    snackbarHostState: SnackbarHostState,
    viewModel: PortalViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val isStaff = profile.roleEnum == UserRole.ADMIN || profile.roleEnum == UserRole.TEACHER
    val tabs = remember(isStaff) {
        if (isStaff) listOf(PortalTab.HOME, PortalTab.STUDY, PortalTab.VAULT, PortalTab.CAMPUS, PortalTab.ADMIN)
        else listOf(PortalTab.HOME, PortalTab.STUDY, PortalTab.CHAT, PortalTab.VAULT, PortalTab.CAMPUS)
    }

    var currentTab by remember { mutableStateOf(PortalTab.HOME) }
    var showProfile by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var campusInitialTab by remember { mutableIntStateOf(0) }
    var notificationsEnabled by remember {
        mutableStateOf(AnnouncementNotificationHelper.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted && AnnouncementNotificationHelper.hasNotificationPermission(context)
        if (granted) {
            viewModel.emitMessage("Announcement phone notifications enabled!")
        } else {
            viewModel.emitMessage("Allow notifications in Settings to get Admin announcement alerts.")
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    AppForegroundTracker.isAppVisible = true
                    notificationsEnabled = AnnouncementNotificationHelper.hasNotificationPermission(context)
                    viewModel.onResumeAfterInstallPermission(context)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    AppForegroundTracker.isAppVisible = false
                }
                Lifecycle.Event.ON_STOP -> {
                    AppForegroundTracker.isAppVisible = false
                    // Queue a connected catch-up check so alerts fire when back online even if closed
                    AnnouncementSyncScheduler.ensureScheduled(context)
                    AnnouncementSyncScheduler.scheduleReconnectCatchUp(context, delaySeconds = 15L)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            AppForegroundTracker.isAppVisible = false
            AppForegroundTracker.isChatOpen = false
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(showChat) {
        AppForegroundTracker.isChatOpen = showChat
    }

    LaunchedEffect(profile.userId, profile.role, profile.track) {
        AnnouncementNotificationHelper.cacheUserAlertProfile(context, profile)
        AnnouncementSyncScheduler.ensureScheduled(context)
    }

    LaunchedEffect(profile.userId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !AnnouncementNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(openNoticesTrigger) {
        if (openNoticesTrigger > 0) {
            showChat = false
            showProfile = false
            campusInitialTab = 2
            currentTab = PortalTab.CAMPUS
        }
    }

    LaunchedEffect(openChatTrigger) {
        if (openChatTrigger > 0) {
            showProfile = false
            showChat = true
        }
    }

    LaunchedEffect(profile.userId, announcements, notificationsEnabled) {
        if (notificationsEnabled) {
            AnnouncementNotificationHelper.processAnnouncements(context, profile, announcements)
        }
    }

    val coachingMessages = (coachingMessagesState as? UiState.Success)?.data.orEmpty()
    val chatPresence = (chatPresenceState as? UiState.Success)?.data.orEmpty()
    val chatSettings = (chatSettingsState as? UiState.Success)?.data ?: com.example.model.ChatSettings()

    LaunchedEffect(profile.userId, coachingMessages, notificationsEnabled, showChat) {
        if (notificationsEnabled) {
            AnnouncementNotificationHelper.processChatMessages(
                context = context,
                profile = profile,
                messages = coachingMessages,
                suppressWhenChatVisible = showChat
            )
        }
    }
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    val latestRelease by viewModel.latestReleaseState.collectAsStateWithLifecycle()
    val needsInstallPermission by viewModel.needsInstallPermissionDialog.collectAsStateWithLifecycle()

    val openUpdateInBrowser: (String) -> Unit = { url ->
        AppUpdateHelper.openDownloadInBrowser(context, url)
            .onFailure { err -> viewModel.emitMessage(err.localizedMessage ?: "Could not open browser.") }
    }

    BackHandler(enabled = showChat || showProfile || currentTab != PortalTab.HOME) {
        when {
            showChat -> showChat = false
            showProfile -> showProfile = false
            else -> currentTab = PortalTab.HOME
        }
    }

    val screenTitle = when {
        showChat -> "Coaching Chat"
        showProfile -> "My Profile"
        else -> when (currentTab) {
            PortalTab.HOME -> "NYCLM Portal"
            PortalTab.STUDY -> "Notes & Tasks"
            PortalTab.CHAT -> "Coaching Chat"
            PortalTab.VAULT -> "Docs & ID Card"
            PortalTab.CAMPUS -> "Campus"
            PortalTab.ADMIN -> "Manage"
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    if (showChat || showProfile) {
                        IconButton(
                            onClick = {
                                if (showChat) showChat = false else showProfile = false
                            },
                            modifier = Modifier.testTag("top_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!showChat && !showProfile) {
                            NyclmLogoEmblem(size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = screenTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    if (!showChat) {
                        Surface(
                            onClick = {
                                showProfile = false
                                showChat = true
                            },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                            color = com.example.ui.theme.SaffronAmber,
                            contentColor = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .testTag("top_chat_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = "Open Chat",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Chat",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            showChat = false
                            showProfile = !showProfile
                        },
                        modifier = Modifier.testTag("top_profile_button")
                    ) {
                        Icon(
                            imageVector = if (showProfile) Icons.Rounded.Person else Icons.Outlined.Person,
                            contentDescription = "Open Profile",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (!showChat && !showProfile && currentTab == PortalTab.HOME) {
                ExtendedFloatingActionButton(
                    onClick = {
                        showProfile = false
                        showChat = true
                    },
                    icon = { Icon(Icons.Rounded.Forum, contentDescription = null) },
                    text = { Text("Coaching Chat", fontWeight = FontWeight.Bold) },
                    containerColor = com.example.ui.theme.SaffronAmber,
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.testTag("home_chat_fab")
                )
            }
        },
        bottomBar = {
            if (!showProfile && !showChat) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    tabs.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (tab == PortalTab.CHAT) {
                                    showChat = true
                                } else {
                                    currentTab = tab
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.tag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showChat) {
                CoachingChatScreen(
                    profile = profile,
                    messages = coachingMessages,
                    isLoading = coachingMessagesState is UiState.Loading,
                    errorMessage = (coachingMessagesState as? UiState.Error)?.message,
                    presenceList = chatPresence,
                    chatSettings = chatSettings,
                    allUsers = allUsers,
                    onSendMessage = { text, image, audio ->
                        viewModel.sendCoachingMessage(profile, text, image, audio)
                    },
                    onDeleteMessage = viewModel::deleteCoachingMessage,
                    onUpdatePresence = { isOnline, isTyping, avatarThumb ->
                        viewModel.updateMyChatPresence(profile, isOnline, isTyping, avatarThumb)
                    },
                    onUpdateChatBackground = viewModel::updateChatBackground,
                    onPostAnnouncement = { title, body, cat, track, prio, shareToChat ->
                        viewModel.postAnnouncement(profile, title, body, cat, track, prio, shareToChat)
                    },
                    onOpenProfile = {
                        showChat = false
                        showProfile = true
                    },
                    onMessage = viewModel::emitMessage
                )
            } else if (showProfile) {
                ProfileScreen(
                    profile = profile,
                    onUpdateProfile = { name, track, course, batch, phone, guardian ->
                        viewModel.updateMyProfile(name, track, course, batch, phone, guardian)
                    },
                    onUpdatePhoto = viewModel::updateMyProfilePhoto,
                    onCopiedId = { viewModel.emitMessage("Unique ID copied!") },
                    onOpenDocs = {
                        showProfile = false
                        currentTab = PortalTab.VAULT
                    },
                    onSignOut = onSignOut,
                    onMessage = viewModel::emitMessage,
                    updateStatus = updateStatus,
                    latestRelease = latestRelease,
                    onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                    onStartAppUpdate = { release -> viewModel.startInAppUpdate(context, release) },
                    onInstallAppUpdate = { release, file -> viewModel.installPendingApk(context, release, file) },
                    onOpenUpdateInBrowser = openUpdateInBrowser,
                    onFetchGitHubRelease = viewModel::fetchGitHubReleaseForAdmin,
                    onPublishAppRelease = viewModel::publishAppRelease
                )
            } else when (currentTab) {
                PortalTab.HOME -> {
                    val lastMsg = coachingMessages.lastOrNull()
                    val previewText = when {
                        lastMsg == null -> ""
                        lastMsg.isAnnouncement -> "Notice: ${lastMsg.announcementTitle.ifBlank { lastMsg.text }}"
                        lastMsg.hasVoice -> "${lastMsg.senderName}: Voice message (${com.example.data.formatAudioDuration(lastMsg.audioDurationSec)})"
                        lastMsg.hasImage && lastMsg.text.isNotBlank() -> "${lastMsg.senderName}: Photo • ${lastMsg.text}"
                        lastMsg.hasImage -> "${lastMsg.senderName}: Shared a photo"
                        else -> "${lastMsg.senderName}: ${lastMsg.text}"
                    }
                    HomeScreen(
                        profile = profile,
                        documents = documents,
                        assignments = assignments,
                        submissions = submissions,
                        attendance = attendance,
                        fees = fees,
                        announcements = announcements,
                        selectedTrackFilter = selectedTrackFilter,
                        onSelectTrackFilter = viewModel::setTrackFilter,
                        onCopiedId = { viewModel.emitMessage("Unique ID copied!") },
                        onNavigateToStudy = { track ->
                            if (track != null) viewModel.setTrackFilter(track)
                            currentTab = PortalTab.STUDY
                        },
                        onNavigateToDocs = { currentTab = PortalTab.VAULT },
                        onNavigateToCampus = { idx ->
                            campusInitialTab = idx
                            currentTab = PortalTab.CAMPUS
                        },
                        onNavigateToAdmin = {
                            if (isStaff) currentTab = PortalTab.ADMIN
                        },
                        coachingMessageCount = coachingMessages.size,
                        latestCoachingPreview = previewText,
                        onNavigateToChat = { showChat = true },
                        updateStatus = updateStatus,
                        onStartAppUpdate = { release -> viewModel.startInAppUpdate(context, release) },
                        onInstallAppUpdate = { release, file -> viewModel.installPendingApk(context, release, file) },
                        onOpenUpdateInBrowser = openUpdateInBrowser
                    )
                }

                PortalTab.STUDY -> StudyScreen(
                    profile = profile,
                    materials = materials,
                    assignments = assignments,
                    submissions = submissions,
                    selectedTrackFilter = selectedTrackFilter,
                    onSelectTrackFilter = viewModel::setTrackFilter,
                    onPublishMaterial = { title, subject, track, course, desc, content, fileName, extUrl, attachments ->
                        viewModel.publishMaterial(profile, title, subject, track, course, desc, content, fileName, extUrl, attachments)
                    },
                    onLoadAttachments = viewModel::loadMaterialAttachments,
                    onUpdateMaterial = { existing, title, subject, track, course, desc, content, fileName, extUrl, removedGroupIds, newAttachments, keptAttachments ->
                        viewModel.updateMaterial(
                            existing, title, subject, track, course, desc, content,
                            fileName, extUrl, removedGroupIds, newAttachments, keptAttachments
                        )
                    },
                    onDeleteMaterial = { mat, onDeleted ->
                        viewModel.deleteMaterial(mat, onDeleted)
                    },
                    onCreateAssignment = { title, subject, track, course, instructions, dueDate, maxMarks ->
                        viewModel.createAssignment(profile, title, subject, track, course, instructions, dueDate, maxMarks)
                    },
                    onDeleteAssignment = viewModel::deleteAssignment,
                    onSubmitAssignment = { asg, answer, file, link ->
                        viewModel.submitAssignment(profile, asg, answer, file, link)
                    },
                    onGradeSubmission = { sub, marks, feedback ->
                        viewModel.gradeSubmission(sub, profile.displayName, marks, feedback)
                    },
                    onMessage = viewModel::emitMessage
                )

                PortalTab.VAULT -> DocumentsAndCardsScreen(
                    profile = profile,
                    documents = documents,
                    certificates = certificates,
                    onUploadDocument = { docType, idNum, copied, notes ->
                        viewModel.uploadDocument(profile, docType, idNum, copied, notes)
                    },
                    onUpdatePhoto = viewModel::updateMyProfilePhoto,
                    onMessage = viewModel::emitMessage
                )

                PortalTab.CAMPUS -> CampusScreen(
                    initialTab = campusInitialTab,
                    profile = profile,
                    allUsers = allUsers,
                    attendance = attendance,
                    fees = fees,
                    announcements = announcements,
                    selectedTrackFilter = selectedTrackFilter,
                    onSelectTrackFilter = viewModel::setTrackFilter,
                    onMarkAttendance = { student, dateKey, status ->
                        viewModel.markAttendance(profile, student, dateKey, status)
                    },
                    onSubmitFeePayment = { due, title, month, amount, method, txRef, screenshot ->
                        viewModel.submitFeePayment(profile, due, title, month, amount, method, txRef, screenshot)
                    },
                    onPostAnnouncement = { title, body, cat, track, prio, shareToChat ->
                        viewModel.postAnnouncement(profile, title, body, cat, track, prio, shareToChat)
                    },
                    onUpdateAnnouncement = { target, title, body, cat, track, prio ->
                        viewModel.updateAnnouncement(target, title, body, cat, track, prio)
                    },
                    onDeleteAnnouncement = viewModel::deleteAnnouncement,
                    notificationsEnabled = notificationsEnabled,
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            AnnouncementNotificationHelper.openNotificationSettings(context)
                        }
                    },
                    onMessage = viewModel::emitMessage
                )

                PortalTab.ADMIN -> AdminScreen(
                    currentProfile = profile,
                    users = allUsers,
                    attendance = attendance,
                    submissions = submissions,
                    fees = fees,
                    certificates = certificates,
                    inspectedDocuments = inspectedDocs,
                    onInspectStudentDocs = viewModel::inspectStudentDocuments,
                    onReviewDocument = viewModel::reviewDocument,
                    onCreateStudentId = viewModel::createStudentByAdmin,
                    onUpdateUserId = viewModel::updateUserIdByAdmin,
                    onDeleteUser = viewModel::deleteUserByAdmin,
                    onVerifyFee = viewModel::verifyFeePayment,
                    onSetFeeMonthStatus = viewModel::setFeeMonthStatus,
                    onCreateFeeDue = viewModel::createFeeDue,
                    onIssueCertificate = viewModel::issueCertificate,
                    onMessage = viewModel::emitMessage
                )

                PortalTab.CHAT -> LaunchedEffect(Unit) {
                    currentTab = PortalTab.HOME
                    showChat = true
                }
            }
        }
    }

    if (needsInstallPermission) {
        InstallUnknownSourcesDialog(
            onOpenSettings = {
                AppUpdateHelper.openUnknownSourcesSettings(context)
                    .onFailure { viewModel.emitMessage("Open Settings → Apps → NYCLM Portal → Install unknown apps.") }
            },
            onDismiss = viewModel::dismissInstallPermissionDialog
        )
    } else {
        ForceUpdateDialog(
            status = updateStatus,
            onStartDownload = { release -> viewModel.startInAppUpdate(context, release) },
            onInstallApk = { release, file -> viewModel.installPendingApk(context, release, file) },
            onOpenBrowser = openUpdateInBrowser
        )
    }
}
