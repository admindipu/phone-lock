package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.enterprise.QrProvisionerUtils
import com.example.enterprise.SecurityCryptoUtils
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianSecondaryButton
import com.example.ui.components.QrBarcodeScannerDialog
import com.example.ui.components.formatDateMillis
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.CobaltSurface
import com.example.ui.theme.CrimsonOverdue
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder

@Composable
fun RegisterDeviceScreen(
    defaultOwnerEmail: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmit: (
        imei1: String,
        imei2: String,
        serialNumber: String,
        brand: String,
        model: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        purchaseDateMillis: Long,
        emiAgreementId: String,
        totalAmount: Long,
        downPayment: Long,
        totalInstallments: Long
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var imei1 by remember { mutableStateOf("") }
    var imei2 by remember { mutableStateOf("") }
    var serialNumber by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerEmail by remember { mutableStateOf("") }
    val purchaseDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var agreementId by remember {
        mutableStateOf("MW-EMI-${(1000..9999).random()}")
    }
    var totalAmountText by remember { mutableStateOf("45000") }
    var downPaymentText by remember { mutableStateOf("9000") }
    var selectedMonths by remember { mutableLongStateOf(12L) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var activeScanSlot by remember { mutableStateOf<Int?>(null) } // 1 = IMEI 1, 2 = IMEI 2

    val imei1FormatValid = SecurityCryptoUtils.isValidImeiFormat15(imei1)
    val imei1LuhnValid = SecurityCryptoUtils.isValidImei15(imei1)
    val imei2FormatValid = imei2.isBlank() || SecurityCryptoUtils.isValidImeiFormat15(imei2)

    val totalAmount = totalAmountText.toLongOrNull() ?: 0L
    val downPayment = downPaymentText.toLongOrNull() ?: 0L
    val financedPrincipal = (totalAmount - downPayment).coerceAtLeast(0L)
    val monthlyEmi = if (selectedMonths > 0L) financedPrincipal / selectedMonths else 0L

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("register_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MetallicGold
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text("Register Financed Device", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "IMEI 1 & 2, customer info, and EMI financing agreement",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverSecondary
                )
            }
        }

        // Security reminder about IMEI
        Surface(
            color = CobaltSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CobaltInfo.copy(alpha = 0.45f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = CobaltInfo, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Notice: IMEI 1 & 2 are hardware identifiers for agreement tracking only — never authentication credentials.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        LuxuryCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("HARDWARE IDENTIFIERS", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
                Text(
                    text = "Fill Luhn Sample IMEIs",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrushedGoldLight,
                    modifier = Modifier
                        .clickable {
                            imei1 = generateValidLuhnImei()
                            imei2 = generateValidLuhnImei()
                            if (serialNumber.isBlank()) serialNumber = "MW-SN-${(10000..99999).random()}"
                        }
                        .padding(4.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ObsidianSecondaryButton(
                    text = "Scan IMEI 1",
                    icon = Icons.Filled.QrCodeScanner,
                    onClick = { activeScanSlot = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_imei1_button")
                )
                ObsidianSecondaryButton(
                    text = "Scan IMEI 2",
                    icon = Icons.Filled.QrCodeScanner,
                    onClick = { activeScanSlot = 2 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_imei2_button")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            MobiTextField(
                value = imei1,
                onValueChange = { imei1 = it.filter(Char::isDigit).take(15) },
                label = "IMEI 1 (15 digits) *",
                keyboardType = KeyboardType.Number,
                isError = imei1.isNotEmpty() && !imei1FormatValid,
                supportingText = when {
                    imei1LuhnValid -> "15 digits • Luhn verified"
                    imei1FormatValid -> "15 digits entered (checksum advisory: double-check sticker)"
                    else -> "${imei1.length}/15 digits required"
                },
                modifier = Modifier.testTag("input_imei1")
            )
            Spacer(modifier = Modifier.height(10.dp))
            MobiTextField(
                value = imei2,
                onValueChange = { imei2 = it.filter(Char::isDigit).take(15) },
                label = "IMEI 2 (Optional, 15 digits)",
                keyboardType = KeyboardType.Number,
                isError = !imei2FormatValid,
                modifier = Modifier.testTag("input_imei2")
            )
            Spacer(modifier = Modifier.height(10.dp))
            MobiTextField(
                value = serialNumber,
                onValueChange = { serialNumber = it },
                label = "Unique Device / Serial ID",
                modifier = Modifier.testTag("input_serial")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MobiTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = "Brand *",
                    modifier = Modifier.weight(1f).testTag("input_brand")
                )
                MobiTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = "Model *",
                    modifier = Modifier.weight(1f).testTag("input_model")
                )
            }
        }

        LuxuryCard {
            Text("CUSTOMER INFORMATION", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
            Spacer(modifier = Modifier.height(10.dp))
            MobiTextField(
                value = customerName,
                onValueChange = { customerName = it },
                label = "Customer Full Name *",
                modifier = Modifier.testTag("input_customer_name")
            )
            Spacer(modifier = Modifier.height(10.dp))
            MobiTextField(
                value = customerPhone,
                onValueChange = { customerPhone = it },
                label = "Customer Phone *",
                keyboardType = KeyboardType.Phone,
                modifier = Modifier.testTag("input_customer_phone")
            )
            Spacer(modifier = Modifier.height(10.dp))
            MobiTextField(
                value = customerEmail,
                onValueChange = { customerEmail = it.trim() },
                label = "Customer Google Email (on customer phone) *",
                keyboardType = KeyboardType.Email,
                modifier = Modifier.testTag("input_customer_email")
            )
            if (defaultOwnerEmail.isNotBlank() && customerEmail != defaultOwnerEmail) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Fill my email for quick test ($defaultOwnerEmail)",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrushedGoldLight,
                    modifier = Modifier
                        .clickable { customerEmail = defaultOwnerEmail }
                        .padding(vertical = 4.dp)
                )
            }
        }

        LuxuryCard {
            Text("EMI AGREEMENT TERMS", style = MaterialTheme.typography.labelSmall, color = MetallicGold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Purchase Date: ${formatDateMillis(purchaseDateMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = SilverSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            MobiTextField(
                value = agreementId,
                onValueChange = { agreementId = it },
                label = "EMI Agreement ID *",
                modifier = Modifier.testTag("input_agreement_id")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MobiTextField(
                    value = totalAmountText,
                    onValueChange = { if (it.all(Char::isDigit)) totalAmountText = it },
                    label = "Device Price (₹) *",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f).testTag("input_total_amount")
                )
                MobiTextField(
                    value = downPaymentText,
                    onValueChange = { if (it.all(Char::isDigit)) downPaymentText = it },
                    label = "Down Payment (₹) *",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f).testTag("input_down_payment")
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text("Tenure (Months)", style = MaterialTheme.typography.bodySmall, color = SilverSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3L, 6L, 9L, 12L, 18L).forEach { months ->
                    val selected = months == selectedMonths
                    FilterChip(
                        selected = selected,
                        onClick = { selectedMonths = months },
                        label = { Text("${months}m") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainerDark,
                            selectedLabelColor = BrushedGoldLight,
                            containerColor = GraphiteSurface,
                            labelColor = SilverSecondary
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = GoldContainerDark,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("FINANCED PRINCIPAL", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                        Text("₹$financedPrincipal", style = MaterialTheme.typography.titleMedium, color = BrushedGoldLight)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("MONTHLY EMI", style = MaterialTheme.typography.labelSmall, color = SilverSecondary)
                        Text("₹$monthlyEmi / mo", style = MaterialTheme.typography.titleMedium, color = EmeraldVerified)
                    }
                }
            }
        }

        if (validationError != null) {
            Surface(
                color = CrimsonOverdue.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CrimsonOverdue.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = CrimsonOverdue,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        GoldPrimaryButton(
            text = if (isBusy) "Registering..." else "Confirm & Register Device",
            icon = Icons.Filled.CheckCircle,
            enabled = !isBusy,
            onClick = {
                when {
                    !imei1FormatValid -> validationError = "Please enter a valid 15-digit IMEI 1 (or tap 'Fill Luhn Sample IMEIs')."
                    !imei2FormatValid -> validationError = "IMEI 2 must be empty or 15 digits."
                    brand.isBlank() || model.isBlank() -> validationError = "Brand and model are required."
                    customerName.isBlank() -> validationError = "Customer full name is required."
                    customerPhone.trim().length < 5 -> validationError = "Customer phone must be at least 5 digits."
                    !customerEmail.contains("@") || customerEmail.trim().length < 5 -> validationError = "Customer's Google Email is required (must match Google Sign-In on customer's phone)."
                    agreementId.trim().length < 3 -> validationError = "Agreement ID must be at least 3 characters."
                    totalAmount <= 0L || downPayment > totalAmount -> validationError = "Check device price and down payment."
                    else -> {
                        validationError = null
                        onSubmit(
                            imei1, imei2, serialNumber, brand, model,
                            customerName, customerPhone, customerEmail,
                            purchaseDateMillis, agreementId, totalAmount,
                            downPayment, selectedMonths
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("submit_register_device")
        )
        Spacer(modifier = Modifier.height(24.dp))
    }

    val slot = activeScanSlot
    if (slot != null) {
        QrBarcodeScannerDialog(
            title = "Scan IMEI $slot Barcode",
            subtitle = "Point camera at the phone box sticker or *#06# barcode.",
            onScanned = { raw ->
                activeScanSlot = null
                val extracted = QrProvisionerUtils.extractImeiFromBarcode(raw)
                if (extracted != null) {
                    if (slot == 1) imei1 = extracted else imei2 = extracted
                    validationError = null
                } else {
                    validationError = "Could not detect a 15-digit IMEI in scanned barcode."
                }
            },
            onDismiss = { activeScanSlot = null }
        )
    }
}

@Composable
private fun MobiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    supportingText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MetallicGold,
            unfocusedBorderColor = SubtleBorder,
            focusedContainerColor = GraphiteSurface,
            unfocusedContainerColor = GraphiteSurface,
            focusedLabelColor = BrushedGoldLight
        )
    )
}

private fun generateValidLuhnImei(): String {
    val digits = IntArray(14) { if (it == 0) 3 else if (it == 1) 5 else (0..9).random() }
    var sum = 0
    for (i in 0 until 14) {
        var d = digits[i]
        if (i % 2 == 1) {
            d *= 2
            if (d > 9) d -= 9
        }
        sum += d
    }
    val check = (10 - (sum % 10)) % 10
    return digits.joinToString("") + check.toString()
}
