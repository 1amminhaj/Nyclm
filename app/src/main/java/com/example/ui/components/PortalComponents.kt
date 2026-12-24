package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.FileExportHelper
import com.example.model.CenterTrack
import com.example.model.TrackFilter
import java.io.File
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

@Composable
fun NyclmLogoEmblem(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(2.dp, CrestGold.copy(alpha = 0.7f))
    ) {
        Image(
            painter = painterResource(id = R.drawable.nyclm_logo),
            contentDescription = "National Youth Computer Literacy Mission emblem",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .clip(CircleShape)
                .padding(3.dp)
        )
    }
}

@Composable
fun TrackBadge(
    trackRaw: String,
    modifier: Modifier = Modifier
) {
    val isComputer = trackRaw.equals("COMPUTER", ignoreCase = true)
    val isCoaching = trackRaw.equals("COACHING", ignoreCase = true)
    val bg = when {
        isComputer -> MissionEmeraldContainer
        isCoaching -> SaffronAmberContainer
        else -> RoyalNavyContainer
    }
    val fg = when {
        isComputer -> MissionEmeraldDark
        isCoaching -> SaffronAmberDark
        else -> RoyalNavyDark
    }
    val icon = when {
        isComputer -> Icons.Rounded.Computer
        isCoaching -> Icons.Rounded.MenuBook
        else -> Icons.Rounded.Public
    }
    val label = when {
        isComputer -> "Computer Center"
        isCoaching -> "Coaching Center"
        trackRaw.equals("BOTH", ignoreCase = true) -> "Computer & Coaching"
        else -> "Both Sections"
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun UniqueIdBadge(
    uniqueId: String,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier,
    darkBackground: Boolean = false
) {
    val clipboard = LocalClipboardManager.current
    val bg = if (darkBackground) Color.White.copy(alpha = 0.16f) else RoyalNavyContainer
    val fg = if (darkBackground) Color.White else RoyalNavyDark
    val borderColor = if (darkBackground) Color.White.copy(alpha = 0.35f) else RoyalNavy.copy(alpha = 0.25f)

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                clipboard.setText(AnnotatedString(uniqueId))
                onCopied()
            },
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Badge,
                contentDescription = "Unique ID badge",
                tint = if (darkBackground) CrestGoldContainer else RoyalNavy,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = uniqueId,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy Unique ID",
                tint = fg.copy(alpha = 0.8f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun TrackFilterBar(
    selected: TrackFilter,
    onSelected: (TrackFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TrackFilter.entries.forEach { filter ->
            val isSelected = selected == filter
            val activeBg = when (filter) {
                TrackFilter.ALL -> RoyalNavy
                TrackFilter.COMPUTER -> MissionEmerald
                TrackFilter.COACHING -> SaffronAmber
            }
            val icon = when (filter) {
                TrackFilter.ALL -> Icons.Rounded.Public
                TrackFilter.COMPUTER -> Icons.Rounded.Computer
                TrackFilter.COACHING -> Icons.Rounded.MenuBook
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelected(filter) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) activeBg else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) activeBg else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    } else modifier

    Card(
        modifier = cardModifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = MonoFontFamily,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(Modifier.height(6.dp))
                action()
            }
        }
    }
}

@Composable
fun TrackAccentColor(track: CenterTrack): Color = when (track) {
    CenterTrack.COMPUTER -> MissionEmerald
    CenterTrack.COACHING -> SaffronAmber
    CenterTrack.BOTH -> RoyalNavy
}

@Composable
fun CenterTrackMultiSelector(
    selectedTrack: CenterTrack,
    onTrackChanged: (CenterTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    val computerSelected = selectedTrack.includesComputer
    val coachingSelected = selectedTrack.includesCoaching

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Center Section (tap one or both)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (computerSelected && !coachingSelected) return@clickable
                        onTrackChanged(CenterTrack.fromSelections(!computerSelected, coachingSelected))
                    },
                shape = RoundedCornerShape(12.dp),
                color = if (computerSelected) MissionEmeraldContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (computerSelected) 1.5.dp else 1.dp,
                    color = if (computerSelected) MissionEmerald else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (computerSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Computer,
                        contentDescription = null,
                        tint = if (computerSelected) MissionEmeraldDark else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Computer",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (computerSelected) MissionEmeraldDark else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (coachingSelected && !computerSelected) return@clickable
                        onTrackChanged(CenterTrack.fromSelections(computerSelected, !coachingSelected))
                    },
                shape = RoundedCornerShape(12.dp),
                color = if (coachingSelected) SaffronAmberContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (coachingSelected) 1.5.dp else 1.dp,
                    color = if (coachingSelected) SaffronAmber else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (coachingSelected) Icons.Rounded.CheckCircle else Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = if (coachingSelected) SaffronAmberDark else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Coaching",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (coachingSelected) SaffronAmberDark else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        if (selectedTrack == CenterTrack.BOTH) {
            StatusPill(
                text = "Enrolled in Both: Computer & Coaching",
                containerColor = RoyalNavyContainer,
                contentColor = RoyalNavyDark,
                icon = Icons.Rounded.CheckCircle
            )
        }
    }
}

@Composable
fun VerifiedCheckMark() {
    Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = "Verified",
        tint = MissionEmerald,
        modifier = Modifier.size(16.dp)
    )
}

@Composable
fun Base64ImageView(
    base64: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val imageBitmap = remember(base64) {
        FileExportHelper.decodeBase64ToBitmap(base64)?.asImageBitmap()
    }
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
fun ProfilePhotoSurface(
    displayName: String,
    photoBase64: String,
    photoLocalPath: String?,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    borderColor: Color = CrestGold.copy(alpha = 0.8f)
) {
    val bitmap = remember(photoBase64) {
        FileExportHelper.decodeBase64ToBitmap(photoBase64)?.asImageBitmap()
    }
    val localFile = remember(photoLocalPath) {
        photoLocalPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = RoyalNavyContainer,
        border = BorderStroke(2.dp, borderColor),
        shadowElevation = 2.dp
    ) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = "$displayName profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            localFile != null -> AsyncImage(
                model = localFile,
                contentDescription = "$displayName profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(contentAlignment = Alignment.Center) {
                val initials = displayName.split(" ").filter { it.isNotBlank() }
                    .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "NY" }
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleLarge,
                    color = RoyalNavyDark,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
