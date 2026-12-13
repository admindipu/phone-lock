package com.example.ui.customer

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.model.FinancedDevice
import com.example.data.model.InstallmentRecord
import com.example.data.model.InstallmentStatus
import com.example.data.model.UiState
import com.example.enterprise.EnterpriseCapabilities
import com.example.ui.components.EnterpriseModeBanner
import com.example.ui.components.LockStatusPill
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianSecondaryButton
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateMillis
import com.example.ui.theme.AmberDueSoon
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.BrushedGoldLight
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

import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import com.example.enterprise.QrProvisionerUtils
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.QrBarcodeScannerDialog

@Composable
fun CustomerHomeScreen(
    customerEmail: String,
    customerDevicesState: UiState<List<FinancedDevice>>,
    selectedDevice: FinancedDevice?,
    installmentsState: UiState<List<InstallmentRecord>>,
    enterpriseCaps: EnterpriseCapabilities,
    boundShopEmail: String? = null,
    isCustomerOnlyLocked: Boolean = false,
    onSelectDevice: (String) -> Unit,
    onConfirmCustomerDevice: () -> Unit = {},
    onScanCustomerQrResult: (shopEmail: String?, agreementId: String?) -> Unit = { _, _ -> },
    onActivateDeviceAdmin: () -> Unit = {},
    onDeactivateDeviceAdmin: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showQrScanner by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            EnterpriseModeBanner(
                caps = enterpriseCaps,
                onActivateDeviceAdmin = onActivateDeviceAdmin,
                onDeactivateDeviceAdmin = onDeactivateDeviceAdmin
            )
        }

        when (customerDevicesState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MetallicGold)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    LuxuryCard(borderColor = CrimsonOverdue.copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonOverdue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(customerDevicesState.message, color = CrimsonOverdue)
                        }
                    }
                }
            }

            is UiState.Success -> {
                val devices = customerDevicesState.data
                if (devices.isEmpty()) {
                    item {
                        LuxuryCard {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MetallicGold,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("No Financed Device Linked", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = buildString {
                                        append("No EMI agreement is currently registered under $customerEmail.")
                                        if (!boundShopEmail.isNullOrBlank()) {
                                            append(" Linked shop: $boundShopEmail.")
                                        }
                                        append(" Ask your Mobi World shop owner to register your IMEI with this Google email, or scan their Shop Onboarding QR below.")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverSecondary
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                GoldPrimaryButton(
                                    text = "Scan Shop Owner QR Code",
                                    icon = Icons.Filled.QrCodeScanner,
                                    onClick = {
                                        scanError = null
                                        showQrScanner = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("customer_scan_shop_qr_button")
                                )
                                if (scanError != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(scanError!!, style = MaterialTheme.typography.bodySmall, color = CrimsonOverdue)
                                }
                            }
                        }
                    }
                } else {
                    if (devices.size > 1) {
                        item {
                            Text("YOUR FINANCED DEVICES", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                devices.forEach { dev ->
                                    val isSel = dev.id == selectedDevice?.id
                                    Surface(
                                        color = if (isSel) GoldContainerDark else GraphiteSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (isSel) MetallicGold else SubtleBorder),
                                        modifier = Modifier.fillMaxWidth().clickable { onSelectDevice(dev.id) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("${dev.brand} ${dev.model}", style = MaterialTheme.typography.titleSmall)
                                                Text(dev.emiAgreementId, style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                                            }
                                            PaymentStatusPill(status = dev.paymentStatusEnum)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val active = selectedDevice ?: devices.first()
                    item {
                        LuxuryCard(borderColor = MetallicGold.copy(alpha = 0.45f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column {
                                    Text("MY EMI AGREEMENT", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("${active.brand} ${active.model}", style = MaterialTheme.typography.headlineSmall)
                                    Text(
                                        text = "Agreement: ${active.emiAgreementId}  •  IMEI: ${active.imei1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverSecondary
                                    )
                                }
                                PaymentStatusPill(status = active.paymentStatusEnum)
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            val progress = if (active.totalInstallments > 0L) {
                                (active.paidInstallments.toFloat() / active.totalInstallments.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = MetallicGold,
                                trackColor = MatteCharcoal
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("MONTHLY EMI", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                                    Text("₹${active.monthlyInstallment}", style = MaterialTheme.typography.titleLarge, color = BrushedGoldLight)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("NEXT DUE DATE", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                                    Text(formatDateMillis(active.nextDueDateMillis), style = MaterialTheme.typography.titleSmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("OUTSTANDING", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                                    Text("₹${active.outstandingBalance}", style = MaterialTheme.typography.titleLarge, color = MetallicGold)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${active.paidInstallments} of ${active.totalInstallments} installments paid",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverSecondary
                                )
                                LockStatusPill(status = active.lockStatusEnum)
                            }
                        }
                    }

                    item {
                        Text("INSTALLMENTS & RECEIPTS", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                    }

                    when (installmentsState) {
                        is UiState.Loading -> {
                            item { Text("Loading schedule...", color = SilverSecondary) }
                        }
                        is UiState.Error -> {
                            item { Text(installmentsState.message, color = CrimsonOverdue) }
                        }
                        is UiState.Success -> {
                            items(installmentsState.data, key = { it.id }) { inst ->
                                val (fg, bg) = when (inst.statusEnum) {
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
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.ReceiptLong,
                                                contentDescription = null,
                                                tint = if (inst.statusEnum == InstallmentStatus.VERIFIED) EmeraldVerified else MetallicGold
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text("EMI #${inst.installmentNumber}  •  ₹${inst.amount}", style = MaterialTheme.typography.titleSmall)
                                                Text("Due ${formatDateMillis(inst.dueDateMillis)}", style = MaterialTheme.typography.bodySmall, color = SilverSecondary)
                                                if (!inst.receiptNumber.isNullOrBlank()) {
                                                    Text(
                                                        text = "Receipt: ${inst.receiptNumber} (${inst.paymentMethod ?: "Verified"})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EmeraldVerified
                                                    )
                                                }
                                            }
                                        }
                                        StatusPill(text = inst.statusEnum.label.uppercase(), textColor = fg, bgColor = bg)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrScanner) {
        QrBarcodeScannerDialog(
            title = "Scan Shop Owner QR",
            subtitle = "Scan the Customer QR code from your Mobi World shop.",
            onScanned = { raw ->
                showQrScanner = false
                val parsed = QrProvisionerUtils.parseCustomerSetupScan(raw)
                if (parsed != null) {
                    onScanCustomerQrResult(parsed.shopEmail, parsed.agreementId)
                } else {
                    scanError = "Invalid Mobi World Customer QR code."
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }
}
