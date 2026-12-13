package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.StaffMemberRole
import com.example.data.model.StaffRole
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.enterprise.SecurityCryptoUtils
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.delay

@Composable
fun AdminSecurityScreen(
    userProfile: UserProfile?,
    totpSecret: String,
    activeRole: StaffMemberRole,
    staffRolesState: UiState<List<StaffRole>>,
    isBusy: Boolean,
    isCustomerLauncherEnabled: Boolean = true,
    onHideCustomerLauncher: () -> Unit = {},
    onRestoreBothLaunchers: () -> Unit = {},
    onBack: () -> Unit,
    onEnrollTwoFactor: (String) -> Unit,
    onLockAdminFor2fa: () -> Unit,
    onSelectActiveRole: (StaffMemberRole) -> Unit,
    onAddStaff: (String, String, StaffMemberRole, Boolean) -> Unit,
    onToggleStaffActive: (StaffRole) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val currentTotp = SecurityCryptoUtils.computeCurrentTotp(totpSecret, nowMillis)
    val secondsLeft = 30 - ((nowMillis / 1000L) % 30)

    var totpInput by remember { mutableStateOf("") }
    var staffName by remember { mutableStateOf("") }
    var staffEmail by remember { mutableStateOf("") }
    var staffRole by remember { mutableStateOf(StaffMemberRole.FINANCE_MANAGER) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MetallicGold)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text("Admin Security & Governance", style = MaterialTheme.typography.headlineSmall)
                Text("2FA, Role-Based Access, and Firebase Architecture", style = MaterialTheme.typography.bodySmall, color = SilverSecondary)
            }
        }

        // 2FA Card
        LuxuryCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MetallicGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Two-Factor Authentication (TOTP)", style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(
                    text = if (userProfile?.twoFactorEnabled == true) "ENABLED" else "SETUP",
                    textColor = if (userProfile?.twoFactorEnabled == true) EmeraldVerified else CobaltInfo,
                    bgColor = if (userProfile?.twoFactorEnabled == true) EmeraldSurface else MatteCharcoal
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Protects Admin Console actions with an RFC-6238 time-based 6-digit code. Secret hash is stored in Firestore without exposing raw secrets.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = GoldContainerDark,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text("AUTHENTICATOR SECRET & LIVE CODE", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Secret: $totpSecret", style = MaterialTheme.typography.labelMedium, color = BrushedGoldLight)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Current 6-digit Code: $currentTotp  (${secondsLeft}s)", style = MaterialTheme.typography.titleLarge, color = MetallicGold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (userProfile?.twoFactorEnabled != true) {
                OutlinedTextField(
                    value = totpInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) totpInput = it },
                    label = { Text("Enter 6-digit TOTP Code to Enable 2FA") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("enroll_totp_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MetallicGold,
                        unfocusedBorderColor = SubtleBorder
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                GoldPrimaryButton(
                    text = "Verify & Enable 2FA",
                    enabled = !isBusy && totpInput.length == 6,
                    onClick = { onEnrollTwoFactor(totpInput) },
                    modifier = Modifier.fillMaxWidth().testTag("enable_2fa_button")
                )
            } else {
                ObsidianSecondaryButton(
                    text = "Lock Admin Console & Test 2FA Challenge",
                    icon = Icons.Filled.LockReset,
                    onClick = onLockAdminFor2fa,
                    modifier = Modifier.fillMaxWidth().testTag("test_2fa_lock_button")
                )
            }
        }

        // RBAC Active Role Simulator & Staff Roster
        LuxuryCard {
            Text("ROLE-BASED ACCESS CONTROL (RBAC)", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Active Session Role controls command eligibility (e.g., Support Agents cannot issue Remote Lock or verify payments).",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StaffMemberRole.entries.forEach { role ->
                    FilterChip(
                        selected = activeRole == role,
                        onClick = { onSelectActiveRole(role) },
                        label = { Text(role.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainerDark,
                            selectedLabelColor = BrushedGoldLight
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("ADD AUTHORIZED STAFF MEMBER", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = staffName,
                onValueChange = { staffName = it },
                label = { Text("Staff Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MetallicGold, unfocusedBorderColor = SubtleBorder)
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = staffEmail,
                onValueChange = { staffEmail = it },
                label = { Text("Staff Google Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MetallicGold, unfocusedBorderColor = SubtleBorder)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StaffMemberRole.entries.forEach { r ->
                    FilterChip(
                        selected = staffRole == r,
                        onClick = { staffRole = r },
                        label = { Text(r.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            GoldPrimaryButton(
                text = "Assign Staff Role",
                icon = Icons.Filled.PersonAdd,
                enabled = !isBusy && staffName.isNotBlank() && staffEmail.contains("@"),
                onClick = {
                    onAddStaff(staffName, staffEmail, staffRole, true)
                    staffName = ""
                    staffEmail = ""
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))
            when (staffRolesState) {
                is UiState.Success -> {
                    staffRolesState.data.forEach { member ->
                        Surface(
                            color = GraphiteSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.memberName, style = MaterialTheme.typography.titleSmall)
                                    Text("${member.memberEmail} • ${member.roleEnum.label}", style = MaterialTheme.typography.bodySmall, color = SilverSecondary)
                                }
                                Switch(
                                    checked = member.active,
                                    onCheckedChange = { onToggleStaffActive(member) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MetallicGold)
                                )
                            }
                        }
                    }
                }
                else -> {}
            }
        }

        // Enterprise Cloud Architecture Status
        LuxuryCard {
            Text("CLOUD & PUSH INFRASTRUCTURE", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "• Firebase Authentication (Google Sign-In): Active\n• Cloud Firestore (Real-time Snapshot Sync & Rules): Active\n• FCM Wakeups & Cloud Functions Triggers: Configure server-side Cloud Functions and Firebase Cloud Messaging in the Firebase Console when deploying production DPC wake-up commands.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun TwoFactorChallengeOverlay(
    totpSecret: String,
    onVerify: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val currentCode = SecurityCryptoUtils.computeCurrentTotp(totpSecret, nowMillis)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LuxuryCard(borderColor = MetallicGold.copy(alpha = 0.6f)) {
            Text("ADMIN 2FA CHALLENGE", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Verify Two-Factor Code", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Enter the 6-digit TOTP code from your authenticator to unlock Mobi Admin.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Authenticator Demo Code: $currentCode",
                style = MaterialTheme.typography.labelMedium,
                color = BrushedGoldLight
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) code = it },
                label = { Text("6-Digit Code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("2fa_challenge_input"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MetallicGold, unfocusedBorderColor = SubtleBorder)
            )
            Spacer(modifier = Modifier.height(12.dp))
            GoldPrimaryButton(
                text = "Unlock Mobi Admin",
                enabled = code.length == 6,
                onClick = { onVerify(code) },
                modifier = Modifier.fillMaxWidth().testTag("2fa_unlock_button")
            )
            Spacer(modifier = Modifier.height(8.dp))
            ObsidianSecondaryButton(
                text = "Sign Out",
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
