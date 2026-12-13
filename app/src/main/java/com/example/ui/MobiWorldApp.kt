package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.MobiWorldRepository
import com.example.data.model.DeviceLockStatus
import com.example.data.model.FinancedDevice
import com.example.data.model.PaymentStatus
import com.example.data.model.UiState
import com.example.enterprise.DeviceRoleLockStore
import com.example.enterprise.EmiSyncForegroundService
import com.example.enterprise.EnterpriseDeviceController
import com.example.enterprise.LaunchedAppEntry
import com.example.ui.auth.findActivity
import com.example.ui.auth.signOut
import com.example.ui.customer.CustomerHomeScreen
import com.example.ui.customer.CustomerLockedScreen
import com.example.ui.customer.CustomerNotificationsAndSupportScreen
import com.example.ui.customer.CustomerPrivacyAndConsentScreen
import com.example.ui.customer.CustomerWallpaperScreen
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.GoldContainerDark
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SilverSecondary
import com.example.ui.viewmodel.MobiWorldViewModel
import com.google.firebase.firestore.FirebaseFirestore

private enum class CustomerTab(val label: String, val icon: ImageVector) {
    HOME("My EMI", Icons.Filled.PhoneAndroid),
    WALLPAPER("Wallpaper", Icons.Filled.Wallpaper),
    NOTIFICATIONS("Alerts & Care", Icons.Filled.Notifications),
    PRIVACY("Privacy", Icons.Filled.PrivacyTip)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobiWorldApp(
    launchedEntry: LaunchedAppEntry = LaunchedAppEntry.CUSTOMER_APP,
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val roleStore = remember(context) { DeviceRoleLockStore(context) }

    val viewModel: MobiWorldViewModel = viewModel(
        key = "$currentUserId-CUSTOMER_APP",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MobiWorldViewModel(
                    appContext = app.applicationContext,
                    launchedEntry = LaunchedAppEntry.CUSTOMER_APP,
                    repository = MobiWorldRepository(db),
                    enterpriseController = EnterpriseDeviceController(app.applicationContext),
                    roleLockStore = DeviceRoleLockStore(app.applicationContext),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserName = currentUserName
                )
            }
        }
    )

    val bindingInfo by viewModel.bindingInfo.collectAsStateWithLifecycle()
    val enterpriseCaps by viewModel.enterpriseCaps.collectAsStateWithLifecycle()
    val customerDevicesUi by viewModel.customerDevicesState.collectAsStateWithLifecycle()
    val selectedDevice by viewModel.selectedDeviceState.collectAsStateWithLifecycle()
    val installmentsUi by viewModel.selectedDeviceInstallments.collectAsStateWithLifecycle()
    val notificationsUi by viewModel.selectedDeviceNotifications.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var customerTab by remember { mutableStateOf(CustomerTab.HOME) }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshEnterpriseCapabilities()
        selectedDevice?.let { dev ->
            viewModel.syncCustomerEnrollment(dev, context.findActivity())
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(Unit) {
        roleStore.ensureCustomerMode()
        roleStore.saveCustomerEmail(currentUserEmail)
        EmiSyncForegroundService.startOrEnsureRunning(context)
    }

    val customerDevices = (customerDevicesUi as? UiState.Success)?.data.orEmpty()
    val lockedDevice = customerDevices.firstOrNull { it.lockStatusEnum == DeviceLockStatus.LOCKED }
    val isOfflineGuardLocked = lockedDevice == null &&
        customerDevicesUi !is UiState.Success &&
        roleStore.isLocallyLocked()
    val isLockActive = lockedDevice != null || isOfflineGuardLocked

    LaunchedEffect(lockedDevice?.id, isOfflineGuardLocked) {
        val lockKey = lockedDevice?.id ?: if (isOfflineGuardLocked) "LOCAL_LOCK_GUARD" else null
        viewModel.syncOsLockState(lockKey, context.findActivity())
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isLockActive) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEnterpriseCapabilities()
                viewModel.ensureLockPinningOnResume(context.findActivity(), isLockActive)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (isLockActive) {
        val displayLockedDevice = lockedDevice ?: FinancedDevice(
            id = "cached_lock_guard",
            brand = "Financed",
            model = "Smartphone",
            customerName = currentUserName.ifBlank { currentUserEmail },
            customerEmail = currentUserEmail,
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
            device = displayLockedDevice,
            enterpriseCaps = enterpriseCaps,
            isOwnerTestingSameDevice = false,
            isScreenPinnedOrLocked = viewModel.isScreenLockedOrPinned(),
            allowSignOut = false,
            onCallSupport = {
                EmiSyncForegroundService.allowSupportCallGrace()
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:9088220753")))
                }.onFailure {
                    viewModel.setFeedback("Call Mobi World Helpline: 9088220753")
                }
            },
            onRefreshSync = {
                viewModel.refreshEnterpriseCapabilities()
                EmiSyncForegroundService.startOrEnsureRunning(context)
                viewModel.setFeedback("Syncing latest EMI unlock status...")
            },
            onPinLockScreen = {
                viewModel.enforceCustomerDeviceLock(context.findActivity())
            },
            onActivateDeviceAdmin = {
                deviceAdminLauncher.launch(viewModel.createDeviceAdminIntent())
            },
            onOwnerTestExitToAdmin = {},
            onSignOut = {}
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = ObsidianBlack,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MatteCharcoal,
                        titleContentColor = MetallicGold
                    ),
                    title = {
                        Column {
                            Text(
                                text = "MOBI CARE",
                                style = MaterialTheme.typography.titleLarge,
                                color = MetallicGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Customer EMI Status & Protection",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Sign out",
                                tint = SilverSecondary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MatteCharcoal,
                        contentColor = MetallicGold
                    ) {
                        CustomerTab.entries.forEach { tab ->
                            val selected = customerTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { customerTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MetallicGold,
                                    selectedTextColor = BrushedGoldLight,
                                    indicatorColor = GoldContainerDark,
                                    unselectedIconColor = SilverSecondary,
                                    unselectedTextColor = SilverSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MatteCharcoal,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        CustomerTab.entries.forEach { tab ->
                            val selected = customerTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { customerTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MetallicGold,
                                    selectedTextColor = BrushedGoldLight,
                                    indicatorColor = GoldContainerDark,
                                    unselectedIconColor = SilverSecondary,
                                    unselectedTextColor = SilverSecondary
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        when (customerTab) {
                            CustomerTab.HOME -> CustomerHomeScreen(
                                customerEmail = currentUserEmail,
                                customerDevicesState = customerDevicesUi,
                                selectedDevice = selectedDevice,
                                installmentsState = installmentsUi,
                                enterpriseCaps = enterpriseCaps,
                                boundShopEmail = bindingInfo.boundShopEmail,
                                isCustomerOnlyLocked = true,
                                onSelectDevice = { viewModel.selectDevice(it) },
                                onScanCustomerQrResult = { shopEmail, agreementId ->
                                    viewModel.bindAsCustomerOnly(shopEmail, agreementId)
                                },
                                onActivateDeviceAdmin = {
                                    deviceAdminLauncher.launch(viewModel.createDeviceAdminIntent())
                                },
                                onDeactivateDeviceAdmin = null
                            )

                            CustomerTab.WALLPAPER -> CustomerWallpaperScreen(
                                selectedDevice = selectedDevice,
                                isBusy = isBusy,
                                onApplyVoluntaryWallpaper = { ctx, dev, theme ->
                                    viewModel.applyCustomerWallpaperVoluntarily(ctx, dev, theme)
                                }
                            )

                            CustomerTab.NOTIFICATIONS -> CustomerNotificationsAndSupportScreen(
                                selectedDevice = selectedDevice,
                                notificationsState = notificationsUi,
                                isBusy = isBusy,
                                onMarkRead = { devId, notifId ->
                                    viewModel.markNotificationRead(devId, notifId)
                                },
                                onSendSupportMessage = { dev, subject, msg ->
                                    viewModel.sendNotification(
                                        device = dev,
                                        title = subject,
                                        message = msg,
                                        category = com.example.data.model.NotificationCategory.SUPPORT,
                                        isCustomerSupport = true
                                    )
                                }
                            )

                            CustomerTab.PRIVACY -> CustomerPrivacyAndConsentScreen(
                                selectedDevice = selectedDevice,
                                isBusy = isBusy,
                                onUpdateConsent = { dev, loc, notif, city ->
                                    viewModel.updateCustomerConsent(dev, loc, notif, city)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
