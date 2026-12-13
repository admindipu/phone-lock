package com.example.ui.customer

import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.model.FinancedDevice
import com.example.enterprise.EmiSyncForegroundService
import com.example.enterprise.EnterpriseCapabilities
import com.example.ui.auth.findActivity
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateMillis
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.CrimsonOverdue
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder

@Composable
fun CustomerLockedScreen(
    device: FinancedDevice,
    enterpriseCaps: EnterpriseCapabilities,
    isOwnerTestingSameDevice: Boolean,
    isScreenPinnedOrLocked: Boolean = false,
    allowSignOut: Boolean = false,
    onCallSupport: () -> Unit,
    onRefreshSync: () -> Unit,
    onPinLockScreen: () -> Unit = {},
    onActivateDeviceAdmin: () -> Unit,
    onOwnerTestExitToAdmin: () -> Unit,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Consume system back navigation while the EMI payment lock is active
    BackHandler(enabled = true) {}

    val context = LocalContext.current
    val view = LocalView.current

    // Hide status & navigation bars (immersive sticky mode) and render above keyguard while locked
    DisposableEffect(view) {
        EmiSyncForegroundService.isLockScreenInForeground = true
        val activity = context.findActivity()
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        if (activity != null && window != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                activity.setShowWhenLocked(true)
                activity.setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        onDispose {
            EmiSyncForegroundService.isLockScreenInForeground = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (activity != null && window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    activity.setShowWhenLocked(false)
                    activity.setTurnScreenOn(false)
                } else {
                    @Suppress("DEPRECATION")
                    window.clearFlags(
                        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    )
                }
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = CrimsonSurface,
                shape = CircleShape,
                border = BorderStroke(2.dp, CrimsonOverdue.copy(alpha = 0.75f)),
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Device Locked",
                        tint = CrimsonOverdue,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            StatusPill(
                text = "MOBI WORLD EMI PAYMENT LOCK",
                textColor = CrimsonOverdue,
                bgColor = CrimsonSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Device Locked — Payment Overdue",
                style = MaterialTheme.typography.headlineMedium,
                color = BrushedGoldLight,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your financed ${device.brand} ${device.model} is locked until Mobi World verifies your overdue payment and unlocks it from Admin Panel.",
                style = MaterialTheme.typography.bodyMedium,
                color = SilverSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Prominent Due Amount & Mobi World Helpline Banner
            LuxuryCard(borderColor = CrimsonOverdue.copy(alpha = 0.75f)) {
                Text("TOTAL AMOUNT DUE", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "₹${device.outstandingBalance}",
                        style = MaterialTheme.typography.displaySmall,
                        color = CrimsonOverdue
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text("MONTHLY EMI", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                        Text("₹${device.monthlyInstallment}", style = MaterialTheme.typography.titleLarge, color = BrushedGoldLight)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = SubtleBorder)
                Spacer(modifier = Modifier.height(10.dp))

                LockDetailLine("Device", "${device.brand} ${device.model}")
                LockDetailLine("Agreement ID", device.emiAgreementId)
                LockDetailLine("IMEI 1", device.imei1)
                LockDetailLine("Customer", device.customerName)
                LockDetailLine("Remaining EMIs", "${device.remainingInstallments} of ${device.totalInstallments}")
                LockDetailLine("Due Date", formatDateMillis(device.nextDueDateMillis))
                LockDetailLine("Mobi World Helpline", "+91 9088220753")
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Transparent policy status card
            Surface(
                color = MatteCharcoal,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (enterpriseCaps.canEnforceOsLock) Icons.Filled.VerifiedUser else Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = when {
                            enterpriseCaps.isDeviceOwnerActive -> EmeraldVerified
                            enterpriseCaps.isAdminActive -> CobaltInfo
                            else -> MetallicGold
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = when {
                            enterpriseCaps.isDeviceOwnerActive ->
                                "Device Owner Kiosk Lock active — Home, Swipe-Up, Uninstall, and Factory Reset are blocked by Android OS."
                            isScreenPinnedOrLocked ->
                                "Android Screen Pinning + Device Admin lock active — Home & Swipe-Up exit are restricted."
                            enterpriseCaps.isAdminActive ->
                                "Device Admin OS lock active. Tap Pin Lock Screen below to restrict Home/Swipe-Up (full unbreakable Swipe-Up block requires Device Owner provisioning)."
                            else ->
                                "Cloud payment lock active. Activate Device Admin and Pin Screen to enforce OS lock."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            GoldPrimaryButton(
                text = "Call Mobi World Care (9088220753)",
                icon = Icons.Filled.Call,
                onClick = onCallSupport,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("locked_call_support_button")
            )

            Spacer(modifier = Modifier.height(10.dp))

            ObsidianSecondaryButton(
                text = "Sync & Check Unlock Status",
                icon = Icons.Filled.Refresh,
                onClick = onRefreshSync,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("locked_sync_status_button")
            )

            if (!enterpriseCaps.isDeviceOwnerActive && !isScreenPinnedOrLocked) {
                Spacer(modifier = Modifier.height(10.dp))
                ObsidianSecondaryButton(
                    text = "Pin Lock Screen (Block Home / Swipe-Up)",
                    icon = Icons.Filled.PhonelinkLock,
                    accentColor = CrimsonOverdue,
                    onClick = onPinLockScreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("locked_pin_screen_button")
                )
            }

            if (!enterpriseCaps.canEnforceOsLock) {
                Spacer(modifier = Modifier.height(10.dp))
                ObsidianSecondaryButton(
                    text = "Activate Android Device Admin",
                    icon = Icons.Filled.AdminPanelSettings,
                    accentColor = CobaltInfo,
                    onClick = onActivateDeviceAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("locked_activate_admin_button")
                )
            }

            if (isOwnerTestingSameDevice) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = GoldContainerDark.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Single-Device Shop Owner Testing Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrushedGoldLight
                        )
                        Text(
                            text = "You are signed in as the registering shop owner on this device. Switch back to Admin Console to verify a payment or issue Remote Unlock.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverSecondary
                        )
                        ObsidianSecondaryButton(
                            text = "Return to Admin Console",
                            onClick = onOwnerTestExitToAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("locked_owner_exit_button")
                        )
                    }
                }
            }

            if (allowSignOut) {
                Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("locked_sign_out_button")
                ) {
                    Text(
                        text = "Switch Google Account (Sign Out)",
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun LockDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SilverSecondary)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
