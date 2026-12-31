package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Announcement
import com.example.model.AnnouncementPriority
import com.example.model.Assignment
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.CenterTrack
import com.example.model.DocStatus
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.StudentDocument
import com.example.model.Submission
import com.example.model.SubmissionStatus
import com.example.model.TrackFilter
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.data.AppUpdateStatus
import com.example.model.AppReleaseInfo
import com.example.ui.components.AppUpdateBannerCard
import com.example.ui.components.EmptyStateCard
import java.io.File
import com.example.ui.components.MetricCard
import com.example.ui.components.NyclmLogoEmblem
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TrackBadge
import com.example.ui.components.UniqueIdBadge
import com.example.ui.theme.CrestGold
import com.example.ui.theme.CrestGoldContainer
import com.example.ui.theme.MissionEmerald
import com.example.ui.theme.MissionEmeraldContainer
import com.example.ui.theme.MissionEmeraldDark
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyContainer
import com.example.ui.theme.RoyalNavyDark
import com.example.ui.theme.SaffronAmber
import com.example.ui.theme.SaffronAmberContainer
import com.example.ui.theme.SaffronAmberDark
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer

@Composable
fun HomeScreen(
    profile: UserProfile,
    documents: List<StudentDocument>,
    assignments: List<Assignment>,
    submissions: List<Submission>,
    attendance: List<AttendanceRecord>,
    fees: List<FeePayment>,
    announcements: List<Announcement>,
    selectedTrackFilter: TrackFilter,
    onSelectTrackFilter: (TrackFilter) -> Unit,
    onCopiedId: () -> Unit,
    onNavigateToStudy: (TrackFilter?) -> Unit,
    onNavigateToDocs: () -> Unit,
    onNavigateToCampus: (Int) -> Unit,
    onNavigateToAdmin: () -> Unit,
    coachingMessageCount: Int = 0,
    latestCoachingPreview: String = "",
    onNavigateToChat: () -> Unit = {},
    updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
    onStartAppUpdate: (AppReleaseInfo) -> Unit = {},
    onInstallAppUpdate: (AppReleaseInfo, File) -> Unit = { _, _ -> },
    onOpenUpdateInBrowser: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isStaff = profile.roleEnum == UserRole.ADMIN || profile.roleEnum == UserRole.TEACHER
    val hasCoachingChat = isStaff || profile.trackEnum.includesCoaching

    val myAttendance = if (isStaff) attendance else attendance.filter { it.studentUid == profile.userId }
    val presentCount = myAttendance.count { it.statusEnum == AttendanceStatus.PRESENT || it.statusEnum == AttendanceStatus.LATE }
    val attendancePct = if (myAttendance.isEmpty()) 0 else (presentCount * 100) / myAttendance.size

    val mySubmissions = if (isStaff) submissions else submissions.filter { it.studentUid == profile.userId }
    val gradedSubmissions = mySubmissions.filter { it.statusEnum == SubmissionStatus.GRADED && it.marksObtained != null }
    val avgScorePct = if (gradedSubmissions.isEmpty()) 0 else {
        val total = gradedSubmissions.sumOf { it.marksObtained ?: 0L }
        val max = gradedSubmissions.sumOf { it.maxMarks }.coerceAtLeast(1L)
        ((total * 100) / max).toInt()
    }

    val docsUploaded = documents.size
    val docsVerified = documents.count { it.statusEnum == DocStatus.VERIFIED }
    val dueTotal = fees.filter { it.statusEnum == FeeStatus.DUE }.sumOf { it.amountInr }

    val filteredNotices = announcements
        .filter { selectedTrackFilter.matches(it.track) }
        .take(5)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Branded Hero Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(RoyalNavyDark, RoyalNavy, Color(0xFF1A43A6))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            NyclmLogoEmblem(size = 60.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Welcome back,",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD5E1FF)
                                )
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${profile.courseOrClass} • ${profile.batch}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE6EEFF),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            UniqueIdBadge(
                                uniqueId = profile.uniqueId,
                                onCopied = onCopiedId,
                                darkBackground = true,
                                modifier = Modifier.testTag("home_unique_id_chip")
                            )
                            StatusPill(
                                text = profile.roleEnum.label.uppercase(),
                                containerColor = CrestGoldContainer,
                                contentColor = Color(0xFF5A3E00)
                            )
                        }
                    }
                }
            }
        }

        // In-App Update Available Banner
        if (updateStatus is AppUpdateStatus.UpdateAvailable ||
            updateStatus is AppUpdateStatus.Downloading ||
            updateStatus is AppUpdateStatus.ReadyToInstall ||
            (updateStatus is AppUpdateStatus.Error && updateStatus.lastKnownRelease != null)
        ) {
            item {
                AppUpdateBannerCard(
                    status = updateStatus,
                    onStartDownload = onStartAppUpdate,
                    onInstallApk = onInstallAppUpdate,
                    onOpenBrowser = onOpenUpdateInBrowser
                )
            }
        }

        // Coaching Center Group Chat Banner (prominent above the fold)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onNavigateToChat() }
                    .testTag("home_coaching_chat_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, SaffronAmber.copy(alpha = 0.7f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    SaffronAmberContainer.copy(alpha = 0.7f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SaffronAmber),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = "Open Coaching Group Chat",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Coaching Group Chat",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasCoachingChat && coachingMessageCount > 0) {
                                StatusPill(
                                    text = "$coachingMessageCount",
                                    containerColor = SaffronAmber,
                                    contentColor = Color.White
                                )
                            }
                        }
                        Text(
                            text = if (hasCoachingChat) {
                                latestCoachingPreview.ifBlank { "Chat with students & Admin • Share photos" }
                            } else {
                                "For Coaching & dual-enrolled students — tap for info"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open chat",
                        tint = SaffronAmberDark,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Separate Computer Center & Coaching Center Entry Cards
        item {
            SectionHeader(
                title = "Center Sections",
                subtitle = "Switch between Computer & Coaching tracks"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CenterSectionCard(
                    track = CenterTrack.COMPUTER,
                    active = selectedTrackFilter == TrackFilter.COMPUTER,
                    countLabel = "${assignments.count { it.track == "COMPUTER" || it.track == "ALL" }} Tasks",
                    subLabel = "ID Card & Certificates",
                    onClick = {
                        onSelectTrackFilter(TrackFilter.COMPUTER)
                        onNavigateToStudy(TrackFilter.COMPUTER)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_computer_section_card")
                )
                CenterSectionCard(
                    track = CenterTrack.COACHING,
                    active = selectedTrackFilter == TrackFilter.COACHING,
                    countLabel = "${assignments.count { it.track == "COACHING" || it.track == "ALL" }} Tasks",
                    subLabel = "Notes & Mock Tests",
                    onClick = {
                        onSelectTrackFilter(TrackFilter.COACHING)
                        onNavigateToStudy(TrackFilter.COACHING)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_coaching_section_card")
                )
            }
        }

        // Live KPI Overview
        item {
            SectionHeader(title = if (isStaff) "Institute Snapshot" else "My Performance")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        label = "Attendance",
                        value = if (myAttendance.isEmpty()) "—" else "$attendancePct%",
                        subtitle = if (myAttendance.isEmpty()) "No records yet" else "$presentCount/${myAttendance.size} present",
                        icon = Icons.Rounded.EventAvailable,
                        accentColor = MissionEmerald,
                        containerColor = MissionEmeraldContainer,
                        onClick = { onNavigateToCampus(0) },
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Assignment Score",
                        value = if (gradedSubmissions.isEmpty()) "—" else "$avgScorePct%",
                        subtitle = "${mySubmissions.size} submitted",
                        icon = Icons.Rounded.Assignment,
                        accentColor = RoyalNavy,
                        containerColor = RoyalNavyContainer,
                        onClick = { onNavigateToStudy(null) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        label = "Documents Vault",
                        value = "$docsUploaded/4",
                        subtitle = "$docsVerified verified",
                        icon = Icons.Rounded.FolderShared,
                        accentColor = CrestGold,
                        containerColor = CrestGoldContainer,
                        onClick = onNavigateToDocs,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Fees Due",
                        value = "₹$dueTotal",
                        subtitle = if (dueTotal == 0L) "All clear" else "Tap to pay",
                        icon = Icons.Rounded.Payments,
                        accentColor = SaffronAmber,
                        containerColor = SaffronAmberContainer,
                        onClick = { onNavigateToCampus(1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Action Grid
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Description,
                    label = "Notes",
                    accent = RoyalNavy,
                    onClick = { onNavigateToStudy(null) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.FolderShared,
                    label = "Documents",
                    accent = SaffronAmber,
                    onClick = onNavigateToDocs,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.WorkspacePremium,
                    label = "ID & Cert",
                    accent = MissionEmerald,
                    onClick = onNavigateToDocs,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = if (isStaff) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Payments,
                    label = if (isStaff) "Manage" else "Fees",
                    accent = CrestGold,
                    onClick = { if (isStaff) onNavigateToAdmin() else onNavigateToCampus(1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Announcements & Notifications
        item {
            SectionHeader(
                title = "Announcements",
                subtitle = "Updates from your Computer & Coaching Center",
                trailing = {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onNavigateToCampus(2) },
                        color = RoyalNavyContainer
                    ) {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = RoyalNavyDark,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            )
        }

        if (filteredNotices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Campaign,
                    title = "No announcements yet",
                    message = "Important exam dates, batch updates, and fee notices will appear here."
                )
            }
        } else {
            items(filteredNotices, key = { it.id }) { notice ->
                AnnouncementRowCard(
                    notice = notice,
                    onClick = { onNavigateToCampus(2) }
                )
            }
        }
    }
}

@Composable
private fun CenterSectionCard(
    track: CenterTrack,
    active: Boolean,
    countLabel: String,
    subLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isComputer = track == CenterTrack.COMPUTER
    val accent = if (isComputer) MissionEmerald else SaffronAmber
    val bg = if (isComputer) MissionEmeraldContainer else SaffronAmberContainer
    val darkText = if (isComputer) MissionEmeraldDark else SaffronAmberDark
    val icon = if (isComputer) Icons.Rounded.Computer else Icons.Rounded.MenuBook

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (active) bg.copy(alpha = 0.75f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) accent else MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = track.label, tint = accent, modifier = Modifier.size(22.dp))
            }
            Text(
                text = track.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            StatusPill(text = countLabel, containerColor = bg, contentColor = darkText)
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AnnouncementRowCard(
    notice: Announcement,
    onClick: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isUrgent = notice.priorityEnum == AnnouncementPriority.URGENT
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(16.dp)).clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isUrgent) StatusError.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TrackBadge(trackRaw = notice.track)
                    if (isUrgent) {
                        StatusPill(
                            text = "URGENT",
                            containerColor = StatusErrorContainer,
                            contentColor = StatusError,
                            icon = Icons.Rounded.NotificationsActive
                        )
                    } else {
                        StatusPill(
                            text = notice.categoryEnum.label,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (onEdit != null || onDelete != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEdit != null) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("edit_announcement_${notice.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit announcement",
                                    tint = RoyalNavy,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("delete_announcement_${notice.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete announcement",
                                    tint = StatusError,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = notice.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = notice.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Posted by ${notice.authorName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
