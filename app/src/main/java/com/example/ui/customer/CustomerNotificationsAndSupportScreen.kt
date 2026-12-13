package com.example.ui.customer

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CustomerNotification
import com.example.data.model.FinancedDevice
import com.example.data.model.NotificationCategory
import com.example.data.model.UiState
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTimeMillis
import com.example.ui.theme.AmberDueSoon
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.CobaltSurface
import com.example.ui.theme.CrimsonOverdue
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder

@Composable
fun CustomerNotificationsAndSupportScreen(
    selectedDevice: FinancedDevice?,
    notificationsState: UiState<List<CustomerNotification>>,
    isBusy: Boolean,
    onMarkRead: (String, String) -> Unit,
    onSendSupportMessage: (FinancedDevice, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val supportPhone = stringResource(R.string.support_phone)
    val supportEmail = stringResource(R.string.support_email)
    val supportHours = stringResource(R.string.support_hours)

    var supportSubject by remember { mutableStateOf("") }
    var supportMessage by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxuryCard(borderColor = MetallicGold.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MetallicGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mobi World Customer Care", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Phone: $supportPhone  •  Email: $supportEmail\nHours: $supportHours",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ObsidianSecondaryButton(
                        text = "Call Care",
                        icon = Icons.Filled.Call,
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$supportPhone")))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ObsidianSecondaryButton(
                        text = "Email Care",
                        icon = Icons.Filled.Email,
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$supportEmail")).apply {
                                    putExtra(Intent.EXTRA_SUBJECT, "Mobi World EMI Support (${selectedDevice?.emiAgreementId ?: "General"})")
                                }
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (selectedDevice != null) {
            item {
                LuxuryCard {
                    Text("SEND IN-APP SUPPORT INQUIRY", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supportSubject,
                        onValueChange = { if (it.length <= 100) supportSubject = it },
                        label = { Text("Subject (e.g., Payment Receipt / EMI Extension)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("support_subject_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MetallicGold, unfocusedBorderColor = SubtleBorder)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supportMessage,
                        onValueChange = { if (it.length <= 500) supportMessage = it },
                        label = { Text("Message to Mobi World") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("support_message_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MetallicGold, unfocusedBorderColor = SubtleBorder)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GoldPrimaryButton(
                        text = "Submit Support Inquiry",
                        enabled = !isBusy && supportSubject.isNotBlank() && supportMessage.isNotBlank(),
                        onClick = {
                            onSendSupportMessage(selectedDevice, supportSubject, supportMessage)
                            supportSubject = ""
                            supportMessage = ""
                        },
                        modifier = Modifier.fillMaxWidth().testTag("submit_support_button")
                    )
                }
            }
        }

        item {
            Text("NOTIFICATIONS & EMI ALERTS", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
        }

        when (notificationsState) {
            is UiState.Loading -> item { Text("Loading notifications...", color = SilverSecondary) }
            is UiState.Error -> item { Text(notificationsState.message, color = CrimsonOverdue) }
            is UiState.Success -> {
                val list = notificationsState.data
                if (list.isEmpty()) {
                    item {
                        LuxuryCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MetallicGold)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("No notifications yet.", color = SilverSecondary)
                            }
                        }
                    }
                } else {
                    items(list, key = { it.id }) { notif ->
                        val (fg, bg) = when (notif.categoryEnum) {
                            NotificationCategory.EMI_REMINDER -> BrushedGoldLight to GoldContainerDark
                            NotificationCategory.PAYMENT_DUE -> CrimsonOverdue to CrimsonSurface
                            NotificationCategory.BALANCE_ALERT -> AmberDueSoon to AmberSurface
                            NotificationCategory.DEVICE_NOTICE -> CobaltInfo to CobaltSurface
                            NotificationCategory.SUPPORT -> EmeraldVerified to EmeraldSurface
                        }
                        LuxuryCard(
                            borderColor = if (!notif.read) MetallicGold.copy(alpha = 0.55f) else SubtleBorder,
                            modifier = Modifier.clickable {
                                if (!notif.read && selectedDevice != null) {
                                    onMarkRead(selectedDevice.id, notif.id)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(text = notif.categoryEnum.label.uppercase(), textColor = fg, bgColor = bg)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(notif.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = notif.createdAt?.toDate()?.time?.let { formatDateTimeMillis(it) } ?: "Just now",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverSecondary
                                )
                                if (!notif.read) {
                                    Text("TAP TO MARK READ", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
