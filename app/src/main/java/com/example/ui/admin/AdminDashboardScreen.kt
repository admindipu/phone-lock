package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FinancedDevice
import com.example.data.model.PaymentStatus
import com.example.data.model.StaffMemberRole
import com.example.data.model.UiState
import com.example.enterprise.EnterpriseCapabilities
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.ObsidianSecondaryButton
import com.example.ui.components.LockStatusPill
import com.example.ui.components.LuxuryCard
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateMillis
import com.example.ui.theme.AmberDueSoon
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.CrimsonOverdue
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder

private enum class FleetFilter(val label: String) {
    ALL("All Devices"),
    OVERDUE("Overdue"),
    CURRENT("Current"),
    SETTLED("Settled")
}

@Composable
fun AdminDashboardScreen(
    devicesState: UiState<List<FinancedDevice>>,
    enterpriseCaps: EnterpriseCapabilities,
    activeRole: StaffMemberRole,
    isCustomerLauncherEnabled: Boolean = true,
    onHideCustomerLauncher: () -> Unit = {},
    onRegisterDeviceClick: () -> Unit,
    onDeviceClick: (FinancedDevice) -> Unit,
    onOpenSecurityClick: () -> Unit,
    onOpenProvisionClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(FleetFilter.ALL) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxuryCard(borderColor = EmeraldVerified.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mobi Admin — Shop Owner Console",
                            style = MaterialTheme.typography.titleSmall,
                            color = BrushedGoldLight
                        )
                        Text(
                            text = "Register customer IMEIs, track EMIs, send remote locks, and generate Mobi Care QR codes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = "ADMIN APK",
                        textColor = EmeraldVerified,
                        bgColor = MatteCharcoal
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                ObsidianSecondaryButton(
                    text = "Open Customer QR Hub",
                    accentColor = CobaltInfo,
                    onClick = onOpenProvisionClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_open_qr_hub_button")
                )
            }
        }

        // Role & quick actions bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = GoldContainerDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clickable { onOpenSecurityClick() }
                        .testTag("admin_role_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Admin Security",
                            tint = MetallicGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Role: ${activeRole.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrushedGoldLight
                        )
                    }
                }

                GoldPrimaryButton(
                    text = "Register Device",
                    icon = Icons.Filled.Add,
                    onClick = onRegisterDeviceClick,
                    modifier = Modifier.testTag("register_device_button")
                )
            }
        }

        when (devicesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MetallicGold)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    LuxuryCard(borderColor = CrimsonOverdue.copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonOverdue)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = devicesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonOverdue
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                val allDevices = devicesState.data
                val overdueCount = allDevices.count { it.paymentStatusEnum == PaymentStatus.OVERDUE }
                val settledCount = allDevices.count { it.paymentStatusEnum == PaymentStatus.SETTLED }
                val totalOutstanding = allDevices.sumOf { it.outstandingBalance }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMiniCard(
                            label = "FLEET",
                            value = "${allDevices.size}",
                            accent = MetallicGold,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMiniCard(
                            label = "OVERDUE",
                            value = "$overdueCount",
                            accent = if (overdueCount > 0) CrimsonOverdue else EmeraldVerified,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMiniCard(
                            label = "SETTLED",
                            value = "$settledCount",
                            accent = CobaltInfo,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    LuxuryCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "ACTIVE RECEIVABLES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverSecondary
                                )
                                Text(
                                    text = "₹$totalOutstanding",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = BrushedGoldLight
                                )
                            }
                            val statusText = when {
                                enterpriseCaps.isDeviceOwnerActive -> "DPC ENROLLED"
                                enterpriseCaps.isAdminActive -> "ADMIN ACTIVE"
                                else -> "CLOUD SYNC"
                            }
                            val statusColor = when {
                                enterpriseCaps.isDeviceOwnerActive -> EmeraldVerified
                                enterpriseCaps.isAdminActive -> CobaltInfo
                                else -> BrushedGoldLight
                            }
                            StatusPill(
                                text = statusText,
                                textColor = statusColor,
                                bgColor = MatteCharcoal
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search customer, IMEI 1, model, or agreement ID") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = "Search", tint = MetallicGold)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_search_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MetallicGold,
                            unfocusedBorderColor = SubtleBorder,
                            focusedContainerColor = GraphiteSurface,
                            unfocusedContainerColor = GraphiteSurface
                        )
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FleetFilter.entries.forEach { filter ->
                            val selected = filter == selectedFilter
                            FilterChip(
                                selected = selected,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainerDark,
                                    selectedLabelColor = BrushedGoldLight,
                                    containerColor = GraphiteSurface,
                                    labelColor = SilverSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = SubtleBorder,
                                    selectedBorderColor = MetallicGold
                                )
                            )
                        }
                    }
                }

                val filtered = allDevices.filter { dev ->
                    val matchesFilter = when (selectedFilter) {
                        FleetFilter.ALL -> true
                        FleetFilter.OVERDUE -> dev.paymentStatusEnum == PaymentStatus.OVERDUE
                        FleetFilter.CURRENT -> dev.paymentStatusEnum == PaymentStatus.CURRENT || dev.paymentStatusEnum == PaymentStatus.DUE_SOON
                        FleetFilter.SETTLED -> dev.paymentStatusEnum == PaymentStatus.SETTLED
                    }
                    val q = searchQuery.trim().lowercase()
                    val matchesSearch = q.isEmpty() ||
                        dev.customerName.lowercase().contains(q) ||
                        dev.imei1.contains(q) ||
                        dev.brand.lowercase().contains(q) ||
                        dev.model.lowercase().contains(q) ||
                        dev.emiAgreementId.lowercase().contains(q)
                    matchesFilter && matchesSearch
                }

                if (filtered.isEmpty()) {
                    item {
                        LuxuryCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Devices,
                                    contentDescription = null,
                                    tint = MetallicGold,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (allDevices.isEmpty()) "No Financed Devices Registered" else "No Matching Devices",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (allDevices.isEmpty()) {
                                        "Tap \"Register Device\" to enroll IMEI 1 & 2, customer details, and an installment financing schedule."
                                    } else {
                                        "Adjust your search query or payment filter to view devices."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { device ->
                        DeviceFleetCard(
                            device = device,
                            onClick = { onDeviceClick(device) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    LuxuryCard(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, style = MaterialTheme.typography.headlineMedium, color = accent)
    }
}

@Composable
private fun DeviceFleetCard(
    device: FinancedDevice,
    onClick: () -> Unit
) {
    LuxuryCard(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("device_card_${device.id}"),
        borderColor = if (device.paymentStatusEnum == PaymentStatus.OVERDUE) {
            CrimsonOverdue.copy(alpha = 0.5f)
        } else {
            SubtleBorder
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${device.brand} ${device.model}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${device.customerName}  •  ${device.emiAgreementId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            PaymentStatusPill(status = device.paymentStatusEnum)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "IMEI 1: ${device.imei1}",
                style = MaterialTheme.typography.labelMedium,
                color = BrushedGoldLight
            )
            LockStatusPill(status = device.lockStatusEnum)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EMIs: ${device.paidInstallments}/${device.totalInstallments}  •  Bal: ₹${device.outstandingBalance}",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Sync,
                    contentDescription = null,
                    tint = SilverSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = device.lastSyncAt?.toDate()?.time?.let { formatDateMillis(it) } ?: "Synced",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            }
        }
    }
}
