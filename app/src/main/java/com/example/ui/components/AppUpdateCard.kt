package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AppUpdateHelper
import com.example.data.AppUpdateStatus
import com.example.model.AppReleaseInfo
import com.example.model.DEFAULT_APK_DOWNLOAD_URL
import com.example.ui.theme.MissionEmerald
import com.example.ui.theme.MissionEmeraldContainer
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyContainer
import com.example.ui.theme.SaffronAmber
import com.example.ui.theme.SaffronAmberContainer
import com.example.ui.theme.SaffronAmberDark
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AppUpdateBannerCard(
    status: AppUpdateStatus,
    onStartDownload: (AppReleaseInfo) -> Unit,
    onInstallApk: (AppReleaseInfo, File) -> Unit,
    onOpenBrowser: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRelease = when (status) {
        is AppUpdateStatus.UpdateAvailable -> status.release
        is AppUpdateStatus.Downloading -> status.release
        is AppUpdateStatus.ReadyToInstall -> status.release
        is AppUpdateStatus.Error -> status.lastKnownRelease
        else -> null
    } ?: return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_update_banner_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MissionEmerald.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MissionEmeraldContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MissionEmerald),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = "App update available",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (status is AppUpdateStatus.ReadyToInstall) {
                            "Update Ready to Install"
                        } else {
                            "New Update Available"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → v${activeRelease.versionName} (Build ${activeRelease.versionCode})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MissionEmerald
                    )
                }
                if (activeRelease.isForceUpdate) {
                    StatusPill(
                        text = "REQUIRED",
                        containerColor = StatusErrorContainer,
                        contentColor = StatusError
                    )
                }
            }

            if (activeRelease.releaseNotes.isNotBlank()) {
                Text(
                    text = activeRelease.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3
                )
            }

            when (status) {
                is AppUpdateStatus.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { (status.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MissionEmerald,
                            trackColor = MissionEmeraldContainer
                        )
                        Text(
                            text = if (status.progressPercent > 0) {
                                "Downloading update... ${status.progressPercent}%"
                            } else {
                                "Starting download..."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MissionEmerald
                        )
                    }
                }
                is AppUpdateStatus.ReadyToInstall -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onInstallApk(status.release, status.apkFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_install_update_button")
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Install Now")
                        }
                        OutlinedButton(
                            onClick = { onOpenBrowser(status.release.downloadUrl) },
                            modifier = Modifier.testTag("home_update_browser_button")
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in browser", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                else -> {
                    if (status is AppUpdateStatus.Error) {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStartDownload(activeRelease) },
                            colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_update_now_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Update Now")
                        }
                        OutlinedButton(
                            onClick = { onOpenBrowser(activeRelease.downloadUrl) },
                            modifier = Modifier.testTag("home_update_browser_button")
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in browser", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppVersionSectionCard(
    status: AppUpdateStatus,
    latestRelease: AppReleaseInfo?,
    isAdmin: Boolean,
    onCheckForUpdates: () -> Unit,
    onStartDownload: (AppReleaseInfo) -> Unit,
    onInstallApk: (AppReleaseInfo, File) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onOpenAdminPublish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRelease = when (status) {
        is AppUpdateStatus.UpdateAvailable -> status.release
        is AppUpdateStatus.Downloading -> status.release
        is AppUpdateStatus.ReadyToInstall -> status.release
        is AppUpdateStatus.Error -> status.lastKnownRelease
        else -> null
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_app_version_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RoyalNavyContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = "App version and updates",
                            tint = RoyalNavy,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "App Version & Updates",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when (status) {
                    is AppUpdateStatus.UpToDate -> StatusPill(
                        text = "UP TO DATE",
                        containerColor = StatusSuccessContainer,
                        contentColor = MissionEmerald
                    )
                    is AppUpdateStatus.UpdateAvailable,
                    is AppUpdateStatus.Downloading,
                    is AppUpdateStatus.ReadyToInstall -> StatusPill(
                        text = "UPDATE",
                        containerColor = StatusWarningContainer,
                        contentColor = StatusWarning
                    )
                    is AppUpdateStatus.Checking -> StatusPill(
                        text = "CHECKING",
                        containerColor = RoyalNavyContainer,
                        contentColor = RoyalNavy
                    )
                    is AppUpdateStatus.Error -> StatusPill(
                        text = "RETRY",
                        containerColor = StatusErrorContainer,
                        contentColor = StatusError
                    )
                    is AppUpdateStatus.Idle -> Unit
                }
            }

            if (activeRelease != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MissionEmeraldContainer.copy(alpha = 0.45f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Latest: v${activeRelease.versionName} (Build ${activeRelease.versionCode})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MissionEmerald
                    )
                    if (activeRelease.releaseNotes.isNotBlank()) {
                        Text(
                            text = activeRelease.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Installs directly over your current app without deleting your data.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (status is AppUpdateStatus.UpToDate) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MissionEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "You have the latest version of NYCLM Portal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MissionEmerald
                    )
                }
            } else if (status is AppUpdateStatus.Error) {
                Text(
                    text = status.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusError
                )
            }

            if (status is AppUpdateStatus.Downloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { (status.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MissionEmerald,
                        trackColor = MissionEmeraldContainer
                    )
                    Text(
                        text = if (status.progressPercent > 0) "Downloading... ${status.progressPercent}%" else "Connecting...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MissionEmerald
                    )
                }
            }

            when (status) {
                is AppUpdateStatus.ReadyToInstall -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onInstallApk(status.release, status.apkFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_install_update_button")
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Install Update")
                        }
                        OutlinedButton(
                            onClick = { onOpenBrowser(status.release.downloadUrl) },
                            modifier = Modifier.testTag("profile_open_browser_button")
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in browser", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                is AppUpdateStatus.UpdateAvailable -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStartDownload(status.release) },
                            colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_download_update_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download & Install")
                        }
                        OutlinedButton(
                            onClick = { onOpenBrowser(status.release.downloadUrl) },
                            modifier = Modifier.testTag("profile_open_browser_button")
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in browser", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                is AppUpdateStatus.Downloading -> Unit
                else -> {
                    FilledTonalButton(
                        onClick = onCheckForUpdates,
                        enabled = status !is AppUpdateStatus.Checking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_updates_button")
                    ) {
                        if (status is AppUpdateStatus.Checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Checking for Updates...")
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check for Updates")
                        }
                    }
                }
            }

            if (isAdmin) {
                OutlinedButton(
                    onClick = onOpenAdminPublish,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_publish_update_button"),
                    border = BorderStroke(1.dp, SaffronAmber.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SaffronAmberDark)
                ) {
                    Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (latestRelease != null) "Manage Release Info (v${latestRelease.versionName})"
                        else "Publish Update Notice (Admin)"
                    )
                }
            }
        }
    }
}

@Composable
fun InstallUnknownSourcesDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = RoyalNavy
            )
        },
        title = { Text("Allow App Updates") },
        text = {
            Text(
                "To install updates directly inside NYCLM Portal without uninstalling the app, turn on \"Allow from this source\" in Settings. Your login and data stay completely safe."
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("allow_unknown_sources_button")
            ) {
                Text("Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not Now")
            }
        }
    )
}

@Composable
fun ForceUpdateDialog(
    status: AppUpdateStatus,
    onStartDownload: (AppReleaseInfo) -> Unit,
    onInstallApk: (AppReleaseInfo, File) -> Unit,
    onOpenBrowser: (String) -> Unit
) {
    val activeRelease = when (status) {
        is AppUpdateStatus.UpdateAvailable -> status.release
        is AppUpdateStatus.Downloading -> status.release
        is AppUpdateStatus.ReadyToInstall -> status.release
        is AppUpdateStatus.Error -> status.lastKnownRelease
        else -> null
    } ?: return

    if (!activeRelease.isForceUpdate) return

    AlertDialog(
        onDismissRequest = { /* Required update */ },
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MissionEmerald
            )
        },
        title = { Text("Update Required") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Please update to v${activeRelease.versionName} (Build ${activeRelease.versionCode}) to continue using NYCLM Portal. It installs directly over your current app.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (activeRelease.releaseNotes.isNotBlank()) {
                    Text(
                        activeRelease.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (status is AppUpdateStatus.Downloading) {
                    LinearProgressIndicator(
                        progress = { (status.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MissionEmerald,
                        trackColor = MissionEmeraldContainer
                    )
                    Text(
                        "Downloading... ${status.progressPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MissionEmerald
                    )
                }
                if (status is AppUpdateStatus.Error) {
                    Text(
                        status.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError
                    )
                }
            }
        },
        confirmButton = {
            when (status) {
                is AppUpdateStatus.Downloading -> {
                    Button(onClick = {}, enabled = false) {
                        Text("Downloading...")
                    }
                }
                is AppUpdateStatus.ReadyToInstall -> {
                    Button(
                        onClick = { onInstallApk(status.release, status.apkFile) },
                        colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald)
                    ) {
                        Text("Install Now")
                    }
                }
                else -> {
                    Button(
                        onClick = { onStartDownload(activeRelease) },
                        colors = ButtonDefaults.buttonColors(containerColor = MissionEmerald)
                    ) {
                        Text("Update Now")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { onOpenBrowser(activeRelease.downloadUrl) }) {
                Text("Open in Browser")
            }
        }
    )
}

@Composable
fun PublishAppUpdateDialog(
    currentRelease: AppReleaseInfo?,
    onFetchFromGitHub: suspend () -> Result<AppReleaseInfo?>,
    onPublish: (versionCode: Long, versionName: String, downloadUrl: String, notes: String, isForce: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var versionCodeText by remember {
        mutableStateOf((currentRelease?.versionCode ?: (BuildConfig.VERSION_CODE + 1).toLong()).toString())
    }
    var versionName by remember {
        mutableStateOf(currentRelease?.versionName?.ifBlank { BuildConfig.VERSION_NAME } ?: BuildConfig.VERSION_NAME)
    }
    var downloadUrl by remember {
        mutableStateOf(currentRelease?.downloadUrl?.ifBlank { DEFAULT_APK_DOWNLOAD_URL } ?: DEFAULT_APK_DOWNLOAD_URL)
    }
    var releaseNotes by remember {
        mutableStateOf(currentRelease?.releaseNotes.orEmpty())
    }
    var isForceUpdate by remember {
        mutableStateOf(currentRelease?.isForceUpdate ?: false)
    }
    var isSyncingGithub by remember { mutableStateOf(false) }

    val parsedCode = versionCodeText.trim().toLongOrNull()
    val isValid = parsedCode != null && parsedCode in 1L..1_000_000L &&
        versionName.trim().isNotEmpty() &&
        downloadUrl.trim().startsWith("https://") &&
        downloadUrl.trim().length >= 8

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish App Update") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Users with a lower build number will see an Update Now banner and can install directly inside the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            isSyncingGithub = true
                            onFetchFromGitHub()
                                .onSuccess { info ->
                                    if (info != null) {
                                        versionCodeText = info.versionCode.toString()
                                        versionName = info.versionName
                                        downloadUrl = info.downloadUrl
                                        releaseNotes = info.releaseNotes
                                        onMessage("Loaded v${info.versionName} (Build ${info.versionCode}) from GitHub!")
                                    } else {
                                        onMessage("No GitHub Release found yet. You can enter details manually.")
                                    }
                                }
                                .onFailure { err ->
                                    onMessage(err.localizedMessage ?: "Failed to load GitHub release.")
                                }
                            isSyncingGithub = false
                        }
                    },
                    enabled = !isSyncingGithub,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("load_github_release_button")
                ) {
                    if (isSyncingGithub) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Loading from GitHub...")
                    } else {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load Latest from GitHub")
                    }
                }
                OutlinedTextField(
                    value = versionName,
                    onValueChange = { versionName = it },
                    label = { Text("Version Name (e.g. 1.1.5)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = versionCodeText,
                    onValueChange = { versionCodeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Build / Version Code (must be higher)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    supportingText = { Text("This app is Build ${BuildConfig.VERSION_CODE}") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = downloadUrl,
                    onValueChange = { downloadUrl = it },
                    label = { Text("HTTPS APK Download URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = releaseNotes,
                    onValueChange = { releaseNotes = it },
                    label = { Text("What's New / Release Notes") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Required Update", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Prompt users with a blocking update dialog",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isForceUpdate,
                        onCheckedChange = { isForceUpdate = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val code = parsedCode ?: return@Button
                    onPublish(code, versionName.trim(), downloadUrl.trim(), releaseNotes.trim(), isForceUpdate)
                    onDismiss()
                },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_publish_update_button")
            ) {
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
