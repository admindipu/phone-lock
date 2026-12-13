package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.LockPerson
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.CrimsonOverdue
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldMetallicBrush
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder

@Composable
fun AuthScreen(
    launchedEntry: com.example.enterprise.LaunchedAppEntry = com.example.enterprise.LaunchedAppEntry.CUSTOMER_APP,
    onAuthSuccess: () -> Unit
) {
    val isAdminApp = launchedEntry == com.example.enterprise.LaunchedAppEntry.ADMIN_APP
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Hero artwork card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .height(210.dp),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, SubtleBorder),
                colors = CardDefaults.cardColors(containerColor = MatteCharcoal)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mobi_hero_banner),
                        contentDescription = "Mobi World enterprise architecture banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        ObsidianBlack.copy(alpha = 0.92f),
                                        ObsidianBlack.copy(alpha = 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = ObsidianBlack.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MetallicGold)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isAdminApp) "SHOP OWNER ADMIN APP" else "CUSTOMER CARE & EMI PROTECTION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrushedGoldLight
                                )
                            }
                        }

                        Column {
                            Text(
                                text = if (isAdminApp) "MOBI ADMIN" else "MOBI CARE",
                                style = MaterialTheme.typography.displaySmall,
                                color = MetallicGold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isAdminApp) {
                                    "Shop Owner Fleet, EMI & Remote Device Management"
                                } else {
                                    "Financed Device EMI Status, Receipts & Care"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Architecture Pillars
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isAdminApp) {
                    AuthFeatureRow(
                        icon = Icons.Filled.AdminPanelSettings,
                        tint = MetallicGold,
                        title = "Remote Device Lock & FRP Controls",
                        description = "Register IMEI 1 & 2, send payment reminders, and manage Android Enterprise locks remotely."
                    )
                    AuthFeatureRow(
                        icon = Icons.Filled.LockPerson,
                        tint = CobaltInfo,
                        title = "2FA & Role-Based Governance",
                        description = "Shop Owner, Finance Manager, and Support Agent roles with SHA-256 command audit tokens."
                    )
                    AuthFeatureRow(
                        icon = Icons.Filled.PhoneAndroid,
                        tint = BrushedGoldLight,
                        title = "Dedicated Mobi Admin Console",
                        description = "Strictly for Mobi World shop staff phones. Scan or share QR from QR Hub to provision customer handsets."
                    )
                } else {
                    AuthFeatureRow(
                        icon = Icons.Filled.PhoneAndroid,
                        tint = MetallicGold,
                        title = "Live EMI Schedule & Receipts",
                        description = "Track paid installments, next due dates, verified payment receipts, and overdue status."
                    )
                    AuthFeatureRow(
                        icon = Icons.Filled.VerifiedUser,
                        tint = EmeraldVerified,
                        title = "Zero-Surveillance Privacy Charter",
                        description = "Explicit customer consent for optional checks. Never collects call history, SMS, or covert data."
                    )
                    AuthFeatureRow(
                        icon = Icons.Filled.AdminPanelSettings,
                        tint = CobaltInfo,
                        title = "Mobi World Direct Care (9088220753)",
                        description = "Voluntary branded EMI wallpapers, billing reminders, and instant shop support contact."
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                    color = CrimsonSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CrimsonOverdue.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonOverdue,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Gold Metallic Google Sign-In CTA
            Button(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .height(56.dp)
                    .testTag("google_sign_in_button"),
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
                        .background(if (isLoading) Brush.linearGradient(listOf(GraphiteSurface, GraphiteSurface)) else GoldMetallicBrush),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MetallicGold,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = "Sign in with Google",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ObsidianBlack
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Protected by Firebase Authentication & Verified Google Identity",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    description: String
) {
    Surface(
        color = GraphiteSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            }
        }
    }
}
