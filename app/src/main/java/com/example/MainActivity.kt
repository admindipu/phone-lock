package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DeviceLockStatus
import com.example.data.model.FinancedDevice
import com.example.data.model.PaymentStatus
import com.example.enterprise.AppLauncherSplitter
import com.example.enterprise.DeviceRoleLockStore
import com.example.enterprise.EmiSyncForegroundService
import com.example.enterprise.EnterpriseDeviceController
import com.example.enterprise.LaunchedAppEntry
import com.example.ui.MobiWorldApp
import com.example.ui.auth.AuthScreen
import com.example.ui.customer.CustomerLockedScreen
import com.example.ui.theme.MobiWorldTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    private var intentRefreshCounter by mutableIntStateOf(0)
    private var launchedEntry by mutableStateOf(LaunchedAppEntry.CUSTOMER_APP)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val roleStore = DeviceRoleLockStore(this)
        roleStore.ensureCustomerMode()
        roleStore.handleIncomingIntent(intent)
        if (!roleStore.readCustomerEmail().isNullOrBlank() || roleStore.isLocallyLocked()) {
            EmiSyncForegroundService.startOrEnsureRunning(this)
        }
        applyKeyguardLockFlagsIfNeeded(roleStore.isLocallyLocked())
        launchedEntry = AppLauncherSplitter.resolveEntryMode(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MobiWorldTheme {
                AppNavigation(
                    launchedEntry = launchedEntry,
                    intentRefreshToken = intentRefreshCounter
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val handled = DeviceRoleLockStore(this).handleIncomingIntent(intent)
        launchedEntry = AppLauncherSplitter.resolveEntryMode(this, intent)
        if (handled) {
            intentRefreshCounter++
        }
    }

    override fun onResume() {
        super.onResume()
        val roleStore = DeviceRoleLockStore(this)
        val isLocked = roleStore.isLocallyLocked()
        EmiSyncForegroundService.isLockScreenInForeground = isLocked
        applyKeyguardLockFlagsIfNeeded(isLocked)
        if (isLocked) {
            val controller = EnterpriseDeviceController(this)
            if (controller.inspectCapabilities().canEnforceOsLock && !controller.isScreenLockedOrPinned()) {
                controller.executeOfficialLock()
            }
            controller.enforceLockScreenAndPinning(this)
        }
    }

    override fun onPause() {
        EmiSyncForegroundService.isLockScreenInForeground = false
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val roleStore = DeviceRoleLockStore(this)
        if (!roleStore.isLocallyLocked()) return
        val controller = EnterpriseDeviceController(this)
        if (hasFocus) {
            controller.enforceLockScreenAndPinning(this)
        } else if (controller.inspectCapabilities().isDeviceOwnerActive) {
            controller.enforceLockScreenAndPinning(this)
        }
    }

    private fun applyKeyguardLockFlagsIfNeeded(locked: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(locked)
            setTurnScreenOn(locked)
        }
    }
}

@Composable
fun AppNavigation(
    launchedEntry: LaunchedAppEntry = LaunchedAppEntry.CUSTOMER_APP,
    intentRefreshToken: Int = 0,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val roleStore = remember(context) { DeviceRoleLockStore(context) }
    val controller = remember(context) { EnterpriseDeviceController(context) }
    var caps by remember { mutableStateOf(controller.inspectCapabilities()) }
    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        caps = controller.inspectCapabilities()
    }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        if (roleStore.isLocallyLocked()) {
            val cachedDevice = FinancedDevice(
                id = "cached_lock_guard",
                brand = "Financed",
                model = "Smartphone",
                customerName = roleStore.readCustomerEmail().orEmpty().ifBlank { "Customer" },
                customerEmail = roleStore.readCustomerEmail().orEmpty(),
                emiAgreementId = roleStore.readCachedAgreementId().ifBlank { "ACTIVE EMI" },
                totalAmount = roleStore.readCachedDueAmount().coerceAtLeast(1L),
                downPayment = 0L,
                monthlyInstallment = roleStore.readCachedMonthlyEmi(),
                totalInstallments = 1L,
                paidInstallments = 0L,
                paymentStatus = PaymentStatus.OVERDUE.name,
                deviceLockStatus = DeviceLockStatus.LOCKED.name
            )
            CustomerLockedScreen(
                device = cachedDevice,
                enterpriseCaps = caps,
                isOwnerTestingSameDevice = false,
                isScreenPinnedOrLocked = controller.isScreenLockedOrPinned(),
                allowSignOut = false,
                onCallSupport = {
                    EmiSyncForegroundService.allowSupportCallGrace()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:9088220753")))
                    }
                },
                onRefreshSync = {
                    caps = controller.inspectCapabilities()
                    EmiSyncForegroundService.startOrEnsureRunning(context)
                },
                onPinLockScreen = {
                    controller.enforceLockScreenAndPinning(context as? android.app.Activity)
                },
                onActivateDeviceAdmin = {
                    deviceAdminLauncher.launch(controller.createActivateDeviceAdminIntent())
                },
                onOwnerTestExitToAdmin = {},
                onSignOut = {}
            )
        } else {
            AuthScreen(
                launchedEntry = launchedEntry,
                onAuthSuccess = {}
            )
        }
    } else {
        key(user.uid, launchedEntry, intentRefreshToken) {
            MobiWorldApp(
                launchedEntry = launchedEntry,
                currentUserId = user.uid,
                currentUserEmail = user.email.orEmpty(),
                currentUserName = user.displayName.orEmpty(),
                onSignedOut = {}
            )
        }
    }
}
