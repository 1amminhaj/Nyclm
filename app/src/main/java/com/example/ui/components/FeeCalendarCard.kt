package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CALENDAR_MONTH_NAMES
import com.example.model.FeePayment
import com.example.model.FeeStatus
import com.example.model.PaymentMethod
import com.example.model.formatFeeMonthLabel
import com.example.model.parseFeeMonthYear
import com.example.ui.theme.CrestGold
import com.example.ui.theme.CrestGoldContainer
import com.example.ui.theme.MissionEmerald
import com.example.ui.theme.MissionEmeraldContainer
import com.example.ui.theme.MissionEmeraldDark
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer

@Composable
fun FeeCalendarCard(
    title: String,
    subtitle: String? = null,
    fees: List<FeePayment>,
    selectedYear: Int,
    onYearChange: (Int) -> Unit,
    onMonthClick: (monthIndex: Int, monthLabel: String, existingFee: FeePayment?) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthFeeMap = remember(fees, selectedYear) {
        val map = mutableMapOf<Int, FeePayment>()
        fees.forEach { fee ->
            val parsed = parseFeeMonthYear(fee.monthLabel) ?: return@forEach
            val (monthIdx, year) = parsed
            if (year == selectedYear) {
                val existing = map[monthIdx]
                // Prioritize PAID > PENDING_VERIFICATION > DUE if duplicates exist for same month
                if (existing == null || feePriority(fee.statusEnum) >= feePriority(existing.statusEnum)) {
                    map[monthIdx] = fee
                }
            }
        }
        map
    }

    val paidCount = monthFeeMap.values.count { it.statusEnum == FeeStatus.PAID }
    val pendingCount = monthFeeMap.values.count { it.statusEnum == FeeStatus.PENDING_VERIFICATION }
    val unpaidCount = monthFeeMap.values.count { it.statusEnum == FeeStatus.DUE }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + year switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoyalNavy.copy(alpha = 0.1f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = RoyalNavy,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onYearChange((selectedYear - 1).coerceAtLeast(2020)) },
                        modifier = Modifier.testTag("fee_calendar_prev_year")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous year",
                            tint = RoyalNavy
                        )
                    }
                    Text(
                        text = selectedYear.toString(),
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = RoyalNavy
                    )
                    IconButton(
                        onClick = { onYearChange((selectedYear + 1).coerceAtMost(2035)) },
                        modifier = Modifier.testTag("fee_calendar_next_year")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next year",
                            tint = RoyalNavy
                        )
                    }
                }
            }

            // Legend + counts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendChip(
                    color = MissionEmerald,
                    bg = MissionEmeraldContainer,
                    text = "Paid ($paidCount)",
                    modifier = Modifier.weight(1f)
                )
                CalendarLegendChip(
                    color = StatusError,
                    bg = StatusErrorContainer,
                    text = "Unpaid ($unpaidCount)",
                    modifier = Modifier.weight(1f)
                )
                CalendarLegendChip(
                    color = Color(0xFF9A6700),
                    bg = CrestGoldContainer,
                    text = "Pending ($pendingCount)",
                    modifier = Modifier.weight(1f)
                )
            }

            // 4 rows x 3 columns = 12 months
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (rowIdx in 0 until 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (colIdx in 0 until 3) {
                            val monthIdx = rowIdx * 3 + colIdx
                            val monthLabel = formatFeeMonthLabel(monthIdx, selectedYear)
                            val fee = monthFeeMap[monthIdx]
                            FeeMonthCell(
                                shortMonth = CALENDAR_MONTH_NAMES[monthIdx],
                                fee = fee,
                                onClick = { onMonthClick(monthIdx, monthLabel, fee) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fee_month_${CALENDAR_MONTH_NAMES[monthIdx].lowercase()}_$selectedYear")
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun feePriority(status: FeeStatus): Int = when (status) {
    FeeStatus.PAID -> 3
    FeeStatus.PENDING_VERIFICATION -> 2
    FeeStatus.DUE -> 1
}

@Composable
private fun CalendarLegendChip(
    color: Color,
    bg: Color,
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg.copy(alpha = 0.7f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = color,
                modifier = Modifier.size(8.dp)
            ) {}
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FeeMonthCell(
    shortMonth: String,
    fee: FeePayment?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor: Color
    val borderColor: Color
    val contentColor: Color
    val badgeText: String
    val statusIcon = when (fee?.statusEnum) {
        FeeStatus.PAID -> Icons.Rounded.CheckCircle
        FeeStatus.PENDING_VERIFICATION -> Icons.Rounded.Schedule
        FeeStatus.DUE -> Icons.Rounded.ErrorOutline
        null -> null
    }

    when (fee?.statusEnum) {
        FeeStatus.PAID -> {
            bgColor = MissionEmeraldContainer
            borderColor = MissionEmerald
            contentColor = MissionEmeraldDark
            badgeText = if (fee.methodEnum == PaymentMethod.CASH) "PAID • CASH" else "PAID"
        }
        FeeStatus.DUE -> {
            bgColor = StatusErrorContainer
            borderColor = StatusError
            contentColor = StatusError
            badgeText = "UNPAID"
        }
        FeeStatus.PENDING_VERIFICATION -> {
            bgColor = CrestGoldContainer
            borderColor = CrestGold
            contentColor = Color(0xFF6B4700)
            badgeText = if (fee.methodEnum == PaymentMethod.CASH) "CASH WAIT" else "PENDING"
        }
        null -> {
            bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            badgeText = "NO BILL"
        }
    }

    Surface(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (fee != null) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = shortMonth,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                if (statusIcon != null) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = badgeText,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (fee != null) "₹${fee.amountInr}" else "Tap",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
