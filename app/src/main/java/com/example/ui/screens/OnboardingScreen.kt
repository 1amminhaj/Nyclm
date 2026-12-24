package com.example.ui.screens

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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.model.CenterTrack
import com.example.ui.components.NyclmLogoEmblem
import com.example.ui.components.StatusPill
import com.example.ui.theme.MissionEmerald
import com.example.ui.theme.MissionEmeraldContainer
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyContainer
import com.example.ui.theme.RoyalNavyDark
import com.example.ui.theme.SaffronAmber
import com.example.ui.theme.SaffronAmberContainer

@Composable
fun OnboardingScreen(
    initialName: String,
    userEmail: String,
    isBusy: Boolean,
    onSubmit: (
        displayName: String,
        track: CenterTrack,
        courseOrClass: String,
        batch: String,
        phone: String,
        guardianName: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val isBootstrappedAdmin = remember(userEmail) {
        userEmail.trim().equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }
    var selectedTrack by remember { mutableStateOf(CenterTrack.COMPUTER) }
    var displayName by remember { mutableStateOf(initialName) }
    var courseOrClass by remember { mutableStateOf(if (isBootstrappedAdmin) "Center Administration" else "ADCA Diploma") }
    var batch by remember { mutableStateOf(if (isBootstrappedAdmin) "All Batches" else "Morning 8:00 AM") }
    var phone by remember { mutableStateOf("") }
    var guardianName by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NyclmLogoEmblem(size = 50.dp)
                    Column {
                        Text(
                            text = if (isBootstrappedAdmin) "Admin Setup" else "Complete Registration",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onSignOut) {
                    Text("Sign Out")
                }
            }

            if (isBootstrappedAdmin) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MissionEmeraldContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MissionEmerald)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = "Admin verified",
                            tint = MissionEmerald,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Center Admin Account Recognized",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "You will get full Admin access and the Manage tab immediately after setup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Choose your center section (tap one or both) to generate your Unique Institute ID.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val computerSelected = selectedTrack.includesComputer
                val coachingSelected = selectedTrack.includesCoaching

                // Dual Section Selection Cards (multi-select supported)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TrackChoiceCard(
                        track = CenterTrack.COMPUTER,
                        selected = computerSelected,
                        description = "DCA, ADCA, Tally, Typing, Python & Certificates",
                        onClick = {
                            if (computerSelected && !coachingSelected) return@TrackChoiceCard
                            val next = CenterTrack.fromSelections(!computerSelected, coachingSelected)
                            selectedTrack = next
                            courseOrClass = when (next) {
                                CenterTrack.COMPUTER -> if (courseOrClass.startsWith("Class") || courseOrClass.contains("+")) "ADCA Diploma" else courseOrClass
                                CenterTrack.COACHING -> if (courseOrClass.contains("ADCA")) "Class 10 Batch" else courseOrClass
                                CenterTrack.BOTH -> if (courseOrClass.isBlank() || courseOrClass == "ADCA Diploma" || courseOrClass == "Class 10 Batch") "ADCA + Class 10" else courseOrClass
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_track_computer")
                    )
                    TrackChoiceCard(
                        track = CenterTrack.COACHING,
                        selected = coachingSelected,
                        description = "Academic Classes, Mock Tests & Coaching Notes",
                        onClick = {
                            if (coachingSelected && !computerSelected) return@TrackChoiceCard
                            val next = CenterTrack.fromSelections(computerSelected, !coachingSelected)
                            selectedTrack = next
                            courseOrClass = when (next) {
                                CenterTrack.COMPUTER -> if (courseOrClass.startsWith("Class") || courseOrClass.contains("+")) "ADCA Diploma" else courseOrClass
                                CenterTrack.COACHING -> if (courseOrClass.contains("ADCA")) "Class 10 Batch" else courseOrClass
                                CenterTrack.BOTH -> if (courseOrClass.isBlank() || courseOrClass == "ADCA Diploma" || courseOrClass == "Class 10 Batch") "ADCA + Class 10" else courseOrClass
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_track_coaching")
                    )
                }

                if (selectedTrack == CenterTrack.BOTH) {
                    StatusPill(
                        text = "Both Selected: Computer & Coaching",
                        containerColor = RoyalNavyContainer,
                        contentColor = RoyalNavyDark,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text(if (isBootstrappedAdmin) "Admin Full Name *" else "Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )
                    if (!isBootstrappedAdmin) {
                        OutlinedTextField(
                            value = courseOrClass,
                            onValueChange = { courseOrClass = it },
                            label = {
                                Text(
                                    when (selectedTrack) {
                                        CenterTrack.COMPUTER -> "Course Name (e.g., DCA / ADCA) *"
                                        CenterTrack.COACHING -> "Class / Exam Target *"
                                        CenterTrack.BOTH -> "Course & Class (e.g., ADCA + Class 10) *"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_course_input")
                        )
                        OutlinedTextField(
                            value = batch,
                            onValueChange = { batch = it },
                            label = { Text("Batch Timing *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!isBootstrappedAdmin) {
                        OutlinedTextField(
                            value = guardianName,
                            onValueChange = { guardianName = it },
                            label = { Text("Guardian / Parent Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            if (displayName.trim().length < 2) {
                                validationError = "Please enter your full name."
                            } else if (!isBootstrappedAdmin && (courseOrClass.trim().isEmpty() || batch.trim().isEmpty())) {
                                validationError = "Please enter course/class and batch timing."
                            } else {
                                validationError = null
                                onSubmit(
                                    displayName,
                                    selectedTrack,
                                    if (isBootstrappedAdmin) "Center Administration" else courseOrClass,
                                    if (isBootstrappedAdmin) "All Batches" else batch,
                                    phone,
                                    if (isBootstrappedAdmin) "" else guardianName
                                )
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_submit_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalNavy)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (isBootstrappedAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Badge,
                                contentDescription = null
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = if (isBootstrappedAdmin) "Enter Admin Portal" else "Generate My Unique ID & Enter",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackChoiceCard(
    track: CenterTrack,
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isComputer = track == CenterTrack.COMPUTER
    val accent = if (isComputer) MissionEmerald else SaffronAmber
    val container = if (isComputer) MissionEmeraldContainer else SaffronAmberContainer
    val icon = if (isComputer) Icons.Rounded.Computer else Icons.Rounded.MenuBook

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) container.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(container, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                if (selected) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = accent)
                }
            }
            Text(
                text = track.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
