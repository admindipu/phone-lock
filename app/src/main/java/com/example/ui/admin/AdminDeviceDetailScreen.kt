package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.ContentCopy
import com.example.data.model.EnrollmentStatus
import com.example.data.model.FinancedDevice
import com.example.data.model.InstallmentRecord
import com.example.data.model.InstallmentStatus
import com.example.data.model.ManagementLog
import com.example.data.model.NotificationCategory
import com.example.data.model.RemoteCommandType
import com.example.data.model.StaffMemberRole
import com.example.data.model.UiState
import com.example.data.model.WallpaperTheme
import com.example.enterprise.EnterpriseCapabilities
import com.example.enterprise.QrProvisionerUtils
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LockStatusPill
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianSecondaryButton
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateMillis
import com.example.ui.components.formatDateTimeMillis
import com.example.ui.theme.AmberDueSoon
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.CrimsonOverdue
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDeviceDetailScreen(
    device: FinancedDevice,
    installmentsState: UiState<List<InstallmentRecord>>,
    logsState: UiState<List<ManagementLog>>,
    enterpriseCaps: EnterpriseCapabilities,
    activeRole: StaffMemberRole,
    isBusy: Boolean,
    zeroTouchQrJson: String,
    adbDeviceOwnerCommand: String,
    onBack: () -> Unit,
    onExecuteCommand: (RemoteCommandType) -> Unit,
    onToggleFrp: (Boolean) -> Unit,
    onReleaseProtection: () -> Unit = {},
    onVerifyPayment: (InstallmentRecord, String) -> Unit,
    onFlagOverdue: (InstallmentRecord) -> Unit,
    onSendReminder: (String, String, NotificationCategory) -> Unit,
    onDispatchWallpaper: (String, WallpaperTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var paymentTarget by remember { mutableStateOf<InstallmentRecord?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showReleaseConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to fleet",
                    tint = MetallicGold
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${device.brand} ${device.model}",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${device.customerName}  •  ${device.emiAgreementId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            }
            PaymentStatusPill(status = device.paymentStatusEnum)
        }

        // Device Identity Summary
        LuxuryCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("DEVICE & ENROLLMENT", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                LockStatusPill(status = device.lockStatusEnum)
            }
            Spacer(modifier = Modifier.height(10.dp))
            DetailRow("IMEI 1 (Identifier)", device.imei1)
            if (!device.imei2.isNullOrBlank()) {
                DetailRow("IMEI 2 (Identifier)", device.imei2)
            }
            if (!device.serialNumber.isNullOrBlank()) {
                DetailRow("Serial / Device ID", device.serialNumber)
            }
            DetailRow("Enrollment", device.enrollmentStatusEnum.label)
            DetailRow("Integration", device.oemIntegrationEnum.label)
            DetailRow("Customer Consent", "Location: ${if (device.consentLocation) "Opted-In (${device.lastKnownCity ?: "Coarse"})" else "Off"} • Alerts: ${if (device.consentNotifications) "On" else "Off"}")
            DetailRow("Last Sync", device.lastSyncAt?.toDate()?.time?.let { formatDateTimeMillis(it) } ?: "Pending")
        }

        // Tabs
        val tabs = listOf("Controls", "EMI Ledger", "Wallpaper", "History")
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MatteCharcoal,
            contentColor = MetallicGold
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> ControlsAndFrpTab(
                device = device,
                installmentsState = installmentsState,
                enterpriseCaps = enterpriseCaps,
                activeRole = activeRole,
                isBusy = isBusy,
                adbDeviceOwnerCommand = adbDeviceOwnerCommand,
                onExecuteCommand = onExecuteCommand,
                onFlagOverdue = onFlagOverdue,
                onToggleFrp = onToggleFrp,
                onReleaseProtection = { showReleaseConfirm = true },
                onSendReminder = onSendReminder,
                onShowQr = { showQrDialog = true }
            )
            1 -> EmiLedgerTab(
                device = device,
                installmentsState = installmentsState,
                activeRole = activeRole,
                isBusy = isBusy,
                onOpenVerifyDialog = { paymentTarget = it },
                onFlagOverdue = onFlagOverdue
            )
            2 -> AdminWallpaperTab(
                device = device,
                isBusy = isBusy,
                onDispatchWallpaper = onDispatchWallpaper
            )
            3 -> AuditHistoryTab(logsState = logsState)
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Payment Verification Dialog
    val target = paymentTarget
    if (target != null) {
        var selectedMethod by remember { mutableStateOf("UPI") }
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            containerColor = MatteCharcoal,
            title = { Text("Verify Installment #${target.installmentNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Confirm receipt of ₹${target.amount}. An official receipt will be issued and any active lock eligibility will automatically unlock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UPI", "Cash", "Card", "Bank").forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                label = { Text(method) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onVerifyPayment(target, selectedMethod)
                        paymentTarget = null
                    }
                ) {
                    Text("Verify & Issue Receipt", color = MetallicGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentTarget = null }) {
                    Text("Cancel", color = SilverSecondary)
                }
            }
        )
    }

    // Zero-Touch / QR Provisioning Dialog
    if (showQrDialog) {
        val clipboard = LocalClipboardManager.current
        val qrBitmap = remember(zeroTouchQrJson) { QrProvisionerUtils.generateQrBitmap(zeroTouchQrJson, 560) }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            containerColor = MatteCharcoal,
            title = { Text("Android Enterprise Provisioning QR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Scan this QR on a factory-reset phone (tap 6 times on Welcome screen) to install Mobi World as Android Enterprise Device Owner in Customer-Only mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverSecondary
                    )
                    if (qrBitmap != null) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(2.dp, MetallicGold)
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Enterprise Device Owner QR",
                                    modifier = Modifier
                                        .size(190.dp)
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        color = GraphiteSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Text(
                            text = zeroTouchQrJson,
                            style = MaterialTheme.typography.labelSmall,
                            color = BrushedGoldLight,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(zeroTouchQrJson))
                        showQrDialog = false
                    }
                ) {
                    Text("Copy JSON", color = MetallicGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQrDialog = false }) {
                    Text("Close", color = SilverSecondary)
                }
            }
        )
    }
    // Release Device Owner & Admin Protection Confirmation Dialog
    if (showReleaseConfirm) {
        AlertDialog(
            onDismissRequest = { showReleaseConfirm = false },
            containerColor = MatteCharcoal,
            title = { Text("Turn Off FRP & Release Admin Access?") },
            text = {
                Text(
                    text = "This Shop Admin action disables Factory Reset Protection, removes uninstall blocks, and releases Device Owner / Admin control on ${device.brand} ${device.model}. The customer will then be able to reset or uninstall the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReleaseConfirm = false
                        onReleaseProtection()
                    }
                ) {
                    Text("Release Protection", color = CrimsonOverdue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReleaseConfirm = false }) {
                    Text("Keep Locked", color = MetallicGold)
                }
            }
        )
    }
}

@Composable
private fun ControlsAndFrpTab(
    device: FinancedDevice,
    installmentsState: UiState<List<InstallmentRecord>>,
    enterpriseCaps: EnterpriseCapabilities,
    activeRole: StaffMemberRole,
    isBusy: Boolean,
    adbDeviceOwnerCommand: String,
    onExecuteCommand: (RemoteCommandType) -> Unit,
    onFlagOverdue: (InstallmentRecord) -> Unit,
    onToggleFrp: (Boolean) -> Unit,
    onReleaseProtection: () -> Unit,
    onSendReminder: (String, String, NotificationCategory) -> Unit,
    onShowQr: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val customerDeviceOwnerActive = device.enrollmentStatusEnum == EnrollmentStatus.DEVICE_OWNER_ACTIVE
    val customerDeviceAdminActive = device.enrollmentStatusEnum == EnrollmentStatus.DEVICE_ADMIN_ACTIVE
    val customerCanEnforceOsLock = customerDeviceOwnerActive || customerDeviceAdminActive
    val nextUnverifiedInstallment = (installmentsState as? UiState.Success)
        ?.data
        ?.firstOrNull { it.statusEnum != InstallmentStatus.VERIFIED }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Authorized Lock Eligibility Check
        LuxuryCard(
            borderColor = if (device.isLockEligible) AmberDueSoon.copy(alpha = 0.6f) else SubtleBorder
        ) {
            Text("AUTHORIZED LOCK ELIGIBILITY", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
            Spacer(modifier = Modifier.height(8.dp))
            EligibilityCheckLine(
                label = "Overdue Installment Status",
                passed = device.isLockEligible,
                detail = if (device.isLockEligible) "Eligible (Payment OVERDUE with ₹${device.outstandingBalance} balance)" else "Not eligible (${device.paymentStatusEnum.label}) — flag an unpaid EMI overdue below to authorize lock"
            )
            EligibilityCheckLine(
                label = "Staff Role Authorization",
                passed = activeRole.canIssueLock,
                detail = if (activeRole.canIssueLock) "${activeRole.label} authorized" else "${activeRole.label} restricted (read/support only)"
            )
            EligibilityCheckLine(
                label = "Customer Device Policy Status",
                passed = customerCanEnforceOsLock,
                detail = when {
                    customerDeviceOwnerActive -> "Customer handset has Android Enterprise Device Owner active"
                    customerDeviceAdminActive -> "Customer handset has Device Admin active (OS lockNow() ready)"
                    else -> "Cloud sync ready • Activate Device Admin or Device Owner QR on customer's Mobi Care app"
                }
            )

            if (!device.isLockEligible && nextUnverifiedInstallment != null && activeRole.canIssueLock) {
                Spacer(modifier = Modifier.height(10.dp))
                ObsidianSecondaryButton(
                    text = "Flag EMI #${nextUnverifiedInstallment.installmentNumber} Overdue to Authorize Lock",
                    accentColor = AmberDueSoon,
                    enabled = !isBusy,
                    onClick = { onFlagOverdue(nextUnverifiedInstallment) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_flag_overdue_button")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ObsidianSecondaryButton(
                    text = "Remote Lock",
                    icon = Icons.Filled.Lock,
                    accentColor = CrimsonOverdue,
                    enabled = !isBusy && activeRole.canIssueLock && device.isLockEligible,
                    onClick = { onExecuteCommand(RemoteCommandType.LOCK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_lock_button")
                )
                GoldPrimaryButton(
                    text = "Remote Unlock",
                    icon = Icons.Filled.LockOpen,
                    enabled = !isBusy && activeRole.canIssueLock,
                    onClick = { onExecuteCommand(RemoteCommandType.UNLOCK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_unlock_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ObsidianSecondaryButton(
                    text = "Sync Telemetry",
                    icon = Icons.Filled.Sync,
                    enabled = !isBusy,
                    onClick = { onExecuteCommand(RemoteCommandType.SYNC) },
                    modifier = Modifier.weight(1f)
                )
                ObsidianSecondaryButton(
                    text = "Send Reminder",
                    icon = Icons.Filled.NotificationsActive,
                    enabled = !isBusy,
                    onClick = {
                        onSendReminder(
                            "EMI Payment Reminder",
                            "Reminder for ${device.brand} ${device.model}: Monthly EMI ₹${device.monthlyInstallment} due on ${formatDateMillis(device.nextDueDateMillis)}.",
                            NotificationCategory.EMI_REMINDER
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Factory Reset Protection (Honest Policy Matrix & Device Owner Provisioning)
        LuxuryCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (customerDeviceOwnerActive && device.frpPolicyActive) EmeraldVerified else MetallicGold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Admin-Controlled FRP & Tamper Lock", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = when {
                                customerDeviceOwnerActive && device.frpPolicyActive ->
                                    "LOCKED: Admin, Uninstall, Account Removal & Factory Reset blocked until Admin turns OFF"
                                customerDeviceOwnerActive ->
                                    "Device Owner enrolled — switch ON to block Reset, Uninstall & Account Bypass"
                                device.enrollmentStatusEnum == EnrollmentStatus.DEVICE_ADMIN_ACTIVE ->
                                    "WARNING: Customer phone uses Standard Device Admin only (user can deactivate in Settings!). Enroll Device Owner below."
                                else ->
                                    "Not yet enrolled as Device Owner on customer phone — enroll via QR or USB ADB"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                customerDeviceOwnerActive && device.frpPolicyActive -> EmeraldVerified
                                device.enrollmentStatusEnum == EnrollmentStatus.DEVICE_ADMIN_ACTIVE -> AmberDueSoon
                                else -> SilverSecondary
                            }
                        )
                    }
                }
                Switch(
                    checked = device.frpPolicyActive,
                    onCheckedChange = { onToggleFrp(it) },
                    enabled = !isBusy && activeRole.canIssueLock,
                    colors = SwitchDefaults.colors(checkedThumbColor = MetallicGold)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = SubtleBorder)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "• When Customer Handset = Device Owner: Only this Admin Panel can release Device Admin, uninstall block, Google account modification (`DISALLOW_MODIFY_ACCOUNTS`), or Factory Reset (`DISALLOW_FACTORY_RESET`).\n• Why Standard Device Admin Can Be Turned Off: Android OS never allows a normal APK without Device Owner provisioning to lock the Settings -> Deactivate button or block Factory Reset.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            ObsidianSecondaryButton(
                text = "View QR / Zero-Touch Provisioning Payload",
                icon = Icons.Filled.QrCode2,
                onClick = onShowQr,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("view_frp_qr_button")
            )
            Spacer(modifier = Modifier.height(8.dp))
            ObsidianSecondaryButton(
                text = "Copy USB Device Owner Command (ADB)",
                icon = Icons.Filled.ContentCopy,
                accentColor = CobaltInfo,
                onClick = { clipboard.setText(AnnotatedString(adbDeviceOwnerCommand)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copy_adb_device_owner_button")
            )
            if (activeRole.canIssueLock) {
                Spacer(modifier = Modifier.height(8.dp))
                ObsidianSecondaryButton(
                    text = "Turn Off & Release Admin + FRP Protection",
                    icon = Icons.Filled.LockOpen,
                    accentColor = CrimsonOverdue,
                    enabled = !isBusy,
                    onClick = onReleaseProtection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_protection_button")
                )
            }
        }
    }
}

@Composable
private fun EmiLedgerTab(
    device: FinancedDevice,
    installmentsState: UiState<List<InstallmentRecord>>,
    activeRole: StaffMemberRole,
    isBusy: Boolean,
    onOpenVerifyDialog: (InstallmentRecord) -> Unit,
    onFlagOverdue: (InstallmentRecord) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LuxuryCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("TOTAL FINANCED", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                    Text("₹${device.financedPrincipal}", style = MaterialTheme.typography.titleLarge, color = BrushedGoldLight)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("OUTSTANDING", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                    Text("₹${device.outstandingBalance}", style = MaterialTheme.typography.titleLarge, color = MetallicGold)
                }
            }
        }

        when (installmentsState) {
            is UiState.Loading -> Text("Loading EMI schedule...", color = SilverSecondary)
            is UiState.Error -> Text(installmentsState.message, color = CrimsonOverdue)
            is UiState.Success -> {
                installmentsState.data.forEach { inst ->
                    val status = inst.statusEnum
                    val (fg, bg) = when (status) {
                        InstallmentStatus.VERIFIED, InstallmentStatus.PAID -> EmeraldVerified to EmeraldSurface
                        InstallmentStatus.OVERDUE -> CrimsonOverdue to CrimsonSurface
                        InstallmentStatus.DUE_SOON -> AmberDueSoon to AmberSurface
                        InstallmentStatus.PENDING -> SilverSecondary to MatteCharcoal
                    }
                    LuxuryCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Installment #${inst.installmentNumber}  •  ₹${inst.amount}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Due: ${formatDateMillis(inst.dueDateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverSecondary
                                )
                                if (!inst.receiptNumber.isNullOrBlank()) {
                                    Text(
                                        text = "Receipt: ${inst.receiptNumber} (${inst.paymentMethod ?: "Verified"})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldVerified
                                    )
                                }
                            }
                            StatusPill(text = status.label.uppercase(), textColor = fg, bgColor = bg)
                        }
                        if (status != InstallmentStatus.VERIFIED) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GoldPrimaryButton(
                                    text = "Verify Payment",
                                    icon = Icons.Filled.ReceiptLong,
                                    enabled = !isBusy && activeRole.canVerifyPayments,
                                    onClick = { onOpenVerifyDialog(inst) },
                                    modifier = Modifier.weight(1f)
                                )
                                if (status != InstallmentStatus.OVERDUE) {
                                    ObsidianSecondaryButton(
                                        text = "Flag Overdue",
                                        accentColor = CrimsonOverdue,
                                        enabled = !isBusy,
                                        onClick = { onFlagOverdue(inst) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminWallpaperTab(
    device: FinancedDevice,
    isBusy: Boolean,
    onDispatchWallpaper: (String, WallpaperTheme) -> Unit
) {
    var message by remember(device.id) {
        mutableStateOf(
            device.wallpaperMessage
                ?: "Friendly EMI reminder for your ${device.brand} ${device.model}. Next installment of ₹${device.monthlyInstallment} is due ${formatDateMillis(device.nextDueDateMillis)}."
        )
    }
    var selectedTheme by remember(device.id) { mutableStateOf(device.wallpaperThemeEnum) }

    LuxuryCard {
        Text("BRANDED EMI REMINDER WALLPAPER", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Dispatched wallpapers are sent transparently to the Customer Portal for voluntary application—never forced silently.",
            style = MaterialTheme.typography.bodySmall,
            color = SilverSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WallpaperTheme.entries.forEach { theme ->
                FilterChip(
                    selected = selectedTheme == theme,
                    onClick = { selectedTheme = theme },
                    label = { Text(theme.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldContainerDark,
                        selectedLabelColor = BrushedGoldLight
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = message,
            onValueChange = { if (it.length <= 240) message = it },
            label = { Text("Custom Reminder Message") },
            minLines = 3,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MetallicGold,
                unfocusedBorderColor = SubtleBorder
            )
        )
        Spacer(modifier = Modifier.height(12.dp))
        GoldPrimaryButton(
            text = "Dispatch Branded Wallpaper",
            icon = Icons.Filled.Wallpaper,
            enabled = !isBusy && message.isNotBlank(),
            onClick = { onDispatchWallpaper(message, selectedTheme) },
            modifier = Modifier.fillMaxWidth()
        )
        if (device.wallpaperAppliedAtMillis != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Customer voluntarily applied wallpaper on ${formatDateTimeMillis(device.wallpaperAppliedAtMillis)}.",
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldVerified
            )
        }
    }
}

@Composable
private fun AuditHistoryTab(logsState: UiState<List<ManagementLog>>) {
    when (logsState) {
        is UiState.Loading -> Text("Loading audit trail...", color = SilverSecondary)
        is UiState.Error -> Text(logsState.message, color = CrimsonOverdue)
        is UiState.Success -> {
            if (logsState.data.isEmpty()) {
                LuxuryCard {
                    Text("No management events recorded yet.", color = SilverSecondary)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    logsState.data.forEach { log ->
                        LuxuryCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(log.action, style = MaterialTheme.typography.titleSmall, color = BrushedGoldLight)
                                StatusPill(
                                    text = log.enrollmentMode,
                                    textColor = if (log.enrollmentMode == "DEVICE_OWNER") EmeraldVerified else CobaltInfo,
                                    bgColor = MatteCharcoal
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Token: ${log.verificationToken}  •  Role: ${log.actorRole}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverSecondary
                            )
                            Text(
                                text = "${log.actorEmail}  •  ${log.createdAt?.toDate()?.time?.let { formatDateTimeMillis(it) } ?: "Just now"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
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

@Composable
private fun EligibilityCheckLine(label: String, passed: Boolean, detail: String) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (passed) EmeraldVerified else AmberDueSoon,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = SilverSecondary)
        }
    }
}
