package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DeviceLockStatus
import com.example.data.model.PaymentStatus
import com.example.enterprise.EnterpriseCapabilities
import com.example.ui.theme.AmberDueSoon
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.CobaltSurface
import com.example.ui.theme.CrimsonOverdue
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GoldMetallicBrush
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCardBrush
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = GraphiteSurface
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (enabled) GoldMetallicBrush
                    else Brush.linearGradient(listOf(ElevatedCarbon, ElevatedCarbon))
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) ObsidianBlack else SilverSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) ObsidianBlack else SilverSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ObsidianSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MetallicGold,
    icon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) accentColor.copy(alpha = 0.65f) else SubtleBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = GraphiteSurface,
            contentColor = accentColor
        )
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LuxuryCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SubtleBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = GraphiteSurface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianCardBrush)
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun EnterpriseModeBanner(
    caps: EnterpriseCapabilities,
    modifier: Modifier = Modifier,
    onActivateDeviceAdmin: (() -> Unit)? = null,
    onDeactivateDeviceAdmin: (() -> Unit)? = null,
    onOpenProvisionGuide: (() -> Unit)? = null
) {
    val bgColor = when {
        caps.isDeviceOwnerActive -> EmeraldSurface
        else -> AmberSurface
    }
    val iconTint = when {
        caps.isDeviceOwnerActive -> EmeraldVerified
        else -> AmberDueSoon
    }
    val borderColor = iconTint.copy(alpha = 0.55f)
    val icon = when {
        caps.isDeviceOwnerActive -> Icons.Filled.VerifiedUser
        caps.isAdminActive -> Icons.Filled.Security
        else -> Icons.Filled.AdminPanelSettings
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = icon,
                    contentDescription = caps.statusHeadline,
                    tint = iconTint,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = caps.statusHeadline,
                        style = MaterialTheme.typography.titleSmall,
                        color = iconTint
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = caps.statusDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                    )
                }
            }

            if (!caps.canEnforceOsLock && onActivateDeviceAdmin != null) {
                Spacer(modifier = Modifier.height(10.dp))
                GoldPrimaryButton(
                    text = "Activate Device Admin on This Phone",
                    icon = Icons.Filled.AdminPanelSettings,
                    onClick = onActivateDeviceAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activate_device_admin_button")
                )
            } else if (caps.isAdminActive && !caps.isDeviceOwnerActive && onDeactivateDeviceAdmin != null) {
                Spacer(modifier = Modifier.height(10.dp))
                ObsidianSecondaryButton(
                    text = "Deactivate Device Admin",
                    accentColor = SilverSecondary,
                    onClick = onDeactivateDeviceAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deactivate_device_admin_button")
                )
            }

            if (!caps.isDeviceOwnerActive && onOpenProvisionGuide != null) {
                Spacer(modifier = Modifier.height(8.dp))
                ObsidianSecondaryButton(
                    text = "Enroll Unbreakable Device Owner (QR / USB)",
                    icon = Icons.Filled.VerifiedUser,
                    accentColor = BrushedGoldLight,
                    onClick = onOpenProvisionGuide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_device_owner_setup_button")
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    textColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = bgColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PaymentStatusPill(status: PaymentStatus) {
    val (fg, bg) = when (status) {
        PaymentStatus.CURRENT -> EmeraldVerified to EmeraldSurface
        PaymentStatus.DUE_SOON -> AmberDueSoon to AmberSurface
        PaymentStatus.OVERDUE -> CrimsonOverdue to CrimsonSurface
        PaymentStatus.SETTLED -> BrushedGoldLight to GoldContainerDark
    }
    StatusPill(text = status.label.uppercase(), textColor = fg, bgColor = bg)
}

@Composable
fun LockStatusPill(status: DeviceLockStatus) {
    val (fg, bg) = when (status) {
        DeviceLockStatus.UNLOCKED, DeviceLockStatus.DEMO_PREVIEW -> EmeraldVerified to EmeraldSurface
        DeviceLockStatus.LOCKED -> CrimsonOverdue to CrimsonSurface
        DeviceLockStatus.LOCK_ELIGIBLE -> AmberDueSoon to AmberSurface
    }
    StatusPill(text = status.label.uppercase(), textColor = fg, bgColor = bg)
}

fun formatDateMillis(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
}

fun formatDateTimeMillis(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
}
