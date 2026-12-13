package com.example.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.FinancedDevice
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.SilverSecondary
import java.util.Locale

@Composable
fun CustomerPrivacyAndConsentScreen(
    selectedDevice: FinancedDevice?,
    isBusy: Boolean,
    onUpdateConsent: (FinancedDevice, Boolean, Boolean, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val device = selectedDevice ?: return@rememberLauncherForActivityResult
        if (granted) {
            val city = resolveCoarseCityLabel(context)
            onUpdateConsent(device, true, device.consentNotifications, city)
        } else {
            onUpdateConsent(device, false, device.consentNotifications, null)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val device = selectedDevice ?: return@rememberLauncherForActivityResult
        onUpdateConsent(device, device.consentLocation, granted, device.lastKnownCity)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxuryCard(borderColor = EmeraldVerified.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = EmeraldVerified)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mobi World Zero-Surveillance Charter", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                CharterLine("No hidden call-history collection or call logs.")
                CharterLine("No unauthorized SMS or message reading.")
                CharterLine("No covert background location or microphone surveillance.")
                CharterLine("IMEI 1 & 2 are stored solely as financing identifiers, never auth credentials.")
                CharterLine("Factory Reset Protection uses official Android Enterprise APIs when enrolled.")
            }
        }

        if (selectedDevice == null) {
            item {
                LuxuryCard {
                    Text(
                        text = "Sign in with a customer email linked to a Mobi World agreement to manage device consent controls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverSecondary
                    )
                }
            }
        } else {
            item {
                LuxuryCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = MetallicGold)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("EMI Payment Alerts", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Receive transparent payment due reminders and verified receipt notices.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverSecondary
                                )
                            }
                        }
                        Switch(
                            checked = selectedDevice.consentNotifications,
                            enabled = !isBusy,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onUpdateConsent(selectedDevice, selectedDevice.consentLocation, true, selectedDevice.lastKnownCity)
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onUpdateConsent(selectedDevice, selectedDevice.consentLocation, enable, selectedDevice.lastKnownCity)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = MetallicGold),
                            modifier = Modifier.testTag("consent_notifications_switch")
                        )
                    }
                }
            }

            item {
                LuxuryCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CobaltInfo)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Transparent Coarse Location Check-In", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Optional: Share city-level coarse location only when enabled for branch support.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverSecondary
                                )
                                if (selectedDevice.consentLocation && !selectedDevice.lastKnownCity.isNullOrBlank()) {
                                    Text(
                                        text = "Shared City: ${selectedDevice.lastKnownCity}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CobaltInfo
                                    )
                                }
                            }
                        }
                        Switch(
                            checked = selectedDevice.consentLocation,
                            enabled = !isBusy,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        val city = resolveCoarseCityLabel(context)
                                        onUpdateConsent(selectedDevice, true, selectedDevice.consentNotifications, city)
                                    } else {
                                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    }
                                } else {
                                    onUpdateConsent(selectedDevice, false, selectedDevice.consentNotifications, null)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = CobaltInfo),
                            modifier = Modifier.testTag("consent_location_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CharterLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
    Spacer(modifier = Modifier.height(6.dp))
}

@SuppressLint("MissingPermission")
private fun resolveCoarseCityLabel(context: Context): String {
    return try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        if (loc != null) {
            @Suppress("DEPRECATION")
            val addresses = Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)
            val city = addresses?.firstOrNull()?.locality ?: addresses?.firstOrNull()?.adminArea
            city ?: "%.2f, %.2f".format(loc.latitude, loc.longitude)
        } else {
            "Consented (No cached coarse fix)"
        }
    } catch (_: Exception) {
        "Consented (Coarse check-in)"
    }
}
