package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.FinancedDevice
import com.example.data.model.UiState
import com.example.enterprise.QrProvisionerUtils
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

private enum class ProvisionQrType(val label: String) {
    BIND_CUSTOMER("Customer-Only QR"),
    INSTALL_APK("Install APK QR"),
    ENTERPRISE_DPC("Device Owner QR")
}

@Composable
fun AdminProvisionScreen(
    shopOwnerEmail: String,
    savedApkUrl: String,
    devicesState: UiState<List<FinancedDevice>>,
    adbDeviceOwnerCommand: String,
    buildEnterpriseJson: (agreementId: String) -> String,
    onSaveApkUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    var selectedAgreementId by remember { mutableStateOf("") }
    var selectedQrType by remember { mutableStateOf(ProvisionQrType.BIND_CUSTOMER) }
    var apkUrlDraft by remember(savedApkUrl) { mutableStateOf(savedApkUrl) }

    val effectiveAgreement = selectedAgreementId.ifBlank {
        devices.firstOrNull()?.emiAgreementId ?: "MW-SHOP-ONBOARD"
    }

    val qrPayload = remember(selectedQrType, shopOwnerEmail, effectiveAgreement, savedApkUrl) {
        when (selectedQrType) {
            ProvisionQrType.BIND_CUSTOMER -> QrProvisionerUtils.buildCustomerBindDeepLink(
                shopOwnerEmail = shopOwnerEmail,
                agreementId = selectedAgreementId.takeIf { it.isNotBlank() }
            )
            ProvisionQrType.INSTALL_APK -> savedApkUrl.trim()
            ProvisionQrType.ENTERPRISE_DPC -> buildEnterpriseJson(effectiveAgreement)
        }
    }

    val qrBitmap = remember(qrPayload) {
        if (qrPayload.isNotBlank()) QrProvisionerUtils.generateQrBitmap(qrPayload, 720) else null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Customer App Provisioner", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Generate scannable QR codes or beam the Customer APK so the customer's phone installs & locks strictly to Customer-Only mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            }
        }

        // Separate Customer APK Reminder Card
        item {
            LuxuryCard(borderColor = MetallicGold.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.InstallMobile, contentDescription = null, tint = MetallicGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mobi Care Customer App", style = MaterialTheme.typography.titleMedium, color = BrushedGoldLight)
                    }
                    StatusPill(text = "CUSTOMER APK", textColor = EmeraldVerified, bgColor = EmeraldSurface)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Install the separate Mobi Care Customer APK on your customer's phone, then scan the QR code below inside Mobi Care (or use Device Owner QR on a factory-reset phone).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            }
        }

        // Optional Hosted APK URL for Camera QR Download
        item {
            LuxuryCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = CobaltInfo)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Hosted APK Download URL (For QR Install)", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Paste your hosted Mobi World APK link (Google Drive, Firebase App Distribution, or web URL) so scanning the Install QR downloads the APK on the customer's phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = apkUrlDraft,
                    onValueChange = { apkUrlDraft = it },
                    label = { Text("Customer APK HTTPS Link") },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apk_url_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MetallicGold,
                        unfocusedBorderColor = SubtleBorder,
                        focusedContainerColor = GraphiteSurface,
                        unfocusedContainerColor = GraphiteSurface
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ObsidianSecondaryButton(
                        text = "Save Link",
                        icon = Icons.Filled.Save,
                        onClick = { onSaveApkUrl(apkUrlDraft) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_apk_url_button")
                    )
                    ObsidianSecondaryButton(
                        text = "Share Link",
                        icon = Icons.Filled.Download,
                        onClick = { QrProvisionerUtils.shareInstallLink(context, apkUrlDraft, shopOwnerEmail) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Scannable QR Generator Card
        item {
            LuxuryCard(borderColor = MetallicGold.copy(alpha = 0.5f)) {
                Text("SCANNABLE PROVISIONING QR CODE", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                Spacer(modifier = Modifier.height(8.dp))

                // Mode selector chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProvisionQrType.entries.forEach { mode ->
                        val selected = mode == selectedQrType
                        FilterChip(
                            selected = selected,
                            onClick = { selectedQrType = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldContainerDark,
                                selectedLabelColor = BrushedGoldLight,
                                containerColor = GraphiteSurface,
                                labelColor = SilverSecondary
                            )
                        )
                    }
                }

                if (devices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Target Agreement (Optional)", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedAgreementId.isBlank(),
                            onClick = { selectedAgreementId = "" },
                            label = { Text("Any Customer") }
                        )
                        devices.forEach { dev ->
                            FilterChip(
                                selected = selectedAgreementId == dev.emiAgreementId,
                                onClick = { selectedAgreementId = dev.emiAgreementId },
                                label = { Text("${dev.customerName} (${dev.emiAgreementId})") }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (qrBitmap != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(3.dp, MetallicGold)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Customer Provisioning QR Code",
                                modifier = Modifier
                                    .size(240.dp)
                                    .padding(12.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when (selectedQrType) {
                            ProvisionQrType.BIND_CUSTOMER ->
                                "Customer scans this QR inside Mobi World Setup (or camera) to permanently lock their handset into Customer-Only Mode."
                            ProvisionQrType.INSTALL_APK ->
                                "Customer scans this QR with their normal phone camera or Google Lens to download & install the Customer App."
                            ProvisionQrType.ENTERPRISE_DPC ->
                                "On a factory-reset Android phone, tap the Welcome screen 6 times and scan this QR to install & enroll as Android Enterprise Device Owner."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ObsidianSecondaryButton(
                        text = "Copy QR Payload",
                        icon = Icons.Filled.ContentCopy,
                        onClick = {
                            clipboard.setText(AnnotatedString(qrPayload))
                            onShowMessage("QR payload copied to clipboard.")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Surface(
                        color = MatteCharcoal,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MetallicGold, modifier = Modifier.size(40.dp))
                            Text(
                                text = "Paste & save an HTTPS APK download URL above to generate an Install APK QR code, or use \"Share Customer APK\" directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // USB PC Device Owner Provisioning Helper (for FRP, non-removable Admin & Swipe-Up Kiosk Lock)
        item {
            LuxuryCard(borderColor = CobaltInfo.copy(alpha = 0.5f)) {
                Text("SHOP PC USB DEVICE OWNER SETUP (FRP + ANTI-UNINSTALL)", style = MaterialTheme.typography.labelSmall, color = CobaltInfo)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "If not using Factory Reset 6-tap QR provisioning, remove all Google/device accounts temporarily from the new handset, install Mobi World, and run this command once from your shop PC:",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MatteCharcoal,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = adbDeviceOwnerCommand,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrushedGoldLight,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                ObsidianSecondaryButton(
                    text = "Copy USB ADB Command",
                    icon = Icons.Filled.ContentCopy,
                    accentColor = CobaltInfo,
                    onClick = {
                        clipboard.setText(AnnotatedString(adbDeviceOwnerCommand))
                        onShowMessage("ADB Device Owner command copied.")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provision_copy_adb_button")
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
