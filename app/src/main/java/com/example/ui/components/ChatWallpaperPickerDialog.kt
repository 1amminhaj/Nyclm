package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.FileExportHelper
import com.example.model.ChatBackgroundPreset
import com.example.model.ChatSettings
import com.example.ui.theme.RoyalNavy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun chatPresetBrush(preset: ChatBackgroundPreset, defaultBg: Color): Brush = when (preset) {
    ChatBackgroundPreset.DEFAULT -> Brush.verticalGradient(listOf(defaultBg, defaultBg))
    ChatBackgroundPreset.ROYAL_NAVY -> Brush.verticalGradient(
        listOf(Color(0xFF0D1F3C), Color(0xFF1A3666), Color(0xFF10284D))
    )
    ChatBackgroundPreset.WARM_SAND -> Brush.verticalGradient(
        listOf(Color(0xFFFFF4E0), Color(0xFFF6E2BE), Color(0xFFEFD6AA))
    )
    ChatBackgroundPreset.MINT_CALM -> Brush.verticalGradient(
        listOf(Color(0xFFE3F7F0), Color(0xFFC8EDE0), Color(0xFFBCE6D7))
    )
    ChatBackgroundPreset.SUNSET_SOFT -> Brush.verticalGradient(
        listOf(Color(0xFFFFE7D6), Color(0xFFFFD0BA), Color(0xFFF5C1D0))
    )
    ChatBackgroundPreset.DARK_SLATE -> Brush.verticalGradient(
        listOf(Color(0xFF181C24), Color(0xFF232936), Color(0xFF141820))
    )
    ChatBackgroundPreset.CUSTOM_IMAGE -> Brush.verticalGradient(listOf(defaultBg, defaultBg))
}

fun ChatSettings.isDarkWallpaper(): Boolean =
    preset == ChatBackgroundPreset.ROYAL_NAVY ||
        preset == ChatBackgroundPreset.DARK_SLATE ||
        (preset == ChatBackgroundPreset.CUSTOM_IMAGE && backgroundImageBase64.isNotBlank())

@Composable
fun ChatWallpaperPickerDialog(
    currentSettings: ChatSettings,
    onSelectPreset: (ChatBackgroundPreset) -> Unit,
    onSelectCustomImage: (base64: String) -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isEncoding by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isEncoding = true
            val result = withContext(Dispatchers.IO) {
                FileExportHelper.encodeImageUriForCloud(
                    context = context,
                    uri = uri,
                    subfolder = "chat_wallpapers",
                    maxDimension = 1080,
                    initialQuality = 72,
                    maxBase64Chars = 420_000
                )
            }
            isEncoding = false
            result.onSuccess { encoded ->
                onSelectCustomImage(encoded.base64)
                onDismiss()
            }.onFailure { err ->
                onMessage(err.localizedMessage ?: "Failed to apply wallpaper photo.")
            }
        }
    }

    val presets = remember {
        ChatBackgroundPreset.entries.filter { it != ChatBackgroundPreset.CUSTOM_IMAGE }
    }
    val defaultBg = MaterialTheme.colorScheme.background

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = RoyalNavy) },
        title = { Text("Chat Background") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Changes the Coaching Chat wallpaper live for all students and staff.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(3).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val selected = currentSettings.preset == preset
                                val isDark = preset == ChatBackgroundPreset.ROYAL_NAVY ||
                                    preset == ChatBackgroundPreset.DARK_SLATE
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            onSelectPreset(preset)
                                            onDismiss()
                                        }
                                        .testTag("wallpaper_preset_${preset.key.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        if (selected) 2.5.dp else 1.dp,
                                        if (selected) RoyalNavy else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(chatPresetBrush(preset, defaultBg))
                                            .padding(6.dp)
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = if (isDark) Color.White else RoyalNavy,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .align(Alignment.TopEnd)
                                            )
                                        }
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) Color.White else Color(0xFF1A2230),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            modifier = Modifier.align(Alignment.BottomCenter)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentSettings.preset == ChatBackgroundPreset.CUSTOM_IMAGE &&
                    currentSettings.backgroundImageBase64.isNotBlank()
                ) {
                    Base64ImageView(
                        base64 = currentSettings.backgroundImageBase64,
                        contentDescription = "Current custom chat wallpaper",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !isEncoding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallpaper_pick_custom_image")
                ) {
                    if (isEncoding) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Applying photo…")
                    } else {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Custom Wallpaper Photo")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
