package com.example.ui.customer

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FinancedDevice
import com.example.data.model.WallpaperTheme
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.formatDateMillis
import com.example.ui.components.formatDateTimeMillis
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder

@Composable
fun CustomerWallpaperScreen(
    selectedDevice: FinancedDevice?,
    isBusy: Boolean,
    onApplyVoluntaryWallpaper: (Context, FinancedDevice, WallpaperTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var previewTheme by remember(selectedDevice?.id) {
        mutableStateOf(selectedDevice?.wallpaperThemeEnum ?: WallpaperTheme.OBSIDIAN_GOLD)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxuryCard {
                Text("VOLUNTARY EMI REMINDER WALLPAPER", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Preview branded Mobi World lock-screen reminder wallpapers sent by your store. Applying a wallpaper is completely voluntary and requires your tap.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            }
        }

        if (selectedDevice == null) {
            item {
                LuxuryCard {
                    Text(
                        text = "Link a financed device to preview and apply your personalized EMI reminder wallpaper.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverSecondary
                    )
                }
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WallpaperTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = previewTheme == theme,
                            onClick = { previewTheme = theme },
                            label = { Text(theme.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldContainerDark,
                                selectedLabelColor = BrushedGoldLight
                            )
                        )
                    }
                }
            }

            item {
                val accent = when (previewTheme) {
                    WallpaperTheme.OBSIDIAN_GOLD -> MetallicGold
                    WallpaperTheme.MATTE_CARBON -> BrushedGoldLight
                    WallpaperTheme.ROYAL_EMERALD -> EmeraldVerified
                }
                val tintOverlay = when (previewTheme) {
                    WallpaperTheme.OBSIDIAN_GOLD -> ObsidianBlack.copy(alpha = 0.45f)
                    WallpaperTheme.MATTE_CARBON -> MatteCharcoal.copy(alpha = 0.65f)
                    WallpaperTheme.ROYAL_EMERALD -> Color(0xFF0A241A).copy(alpha = 0.55f)
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
                    colors = CardDefaults.cardColors(containerColor = ObsidianBlack)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mobi_wallpaper_gold),
                            contentDescription = "Branded Mobi World wallpaper preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tintOverlay)
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                                .fillMaxWidth(),
                            color = MatteCharcoal.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text("MOBI WORLD", style = MaterialTheme.typography.titleLarge, color = accent)
                                Text("EMI CARE REMINDER", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "EMI ₹${selectedDevice.monthlyInstallment}/mo",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = "Due: ${formatDateMillis(selectedDevice.nextDueDateMillis)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = selectedDevice.wallpaperMessage?.takeIf { it.isNotBlank() }
                                        ?: "Friendly reminder for ${selectedDevice.brand} ${selectedDevice.model} (${selectedDevice.emiAgreementId}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            item {
                GoldPrimaryButton(
                    text = if (isBusy) "Applying Wallpaper..." else "Apply Wallpaper (Voluntary)",
                    icon = Icons.Filled.Wallpaper,
                    enabled = !isBusy,
                    onClick = { onApplyVoluntaryWallpaper(context, selectedDevice, previewTheme) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apply_wallpaper_button")
                )
                if (selectedDevice.wallpaperAppliedAtMillis != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Last voluntarily applied on ${formatDateTimeMillis(selectedDevice.wallpaperAppliedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldVerified
                    )
                }
            }
        }
    }
}
