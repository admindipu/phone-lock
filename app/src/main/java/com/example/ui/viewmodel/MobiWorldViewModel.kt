package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MobiWorldRepository
import com.example.data.model.CustomerNotification
import com.example.data.model.DeviceLockStatus
import com.example.data.model.EnrollmentStatus
import com.example.data.model.FinancedDevice
import com.example.data.model.InstallmentRecord
import com.example.data.model.ManagementLog
import com.example.data.model.NotificationCategory
import com.example.data.model.PortalRole
import com.example.data.model.RemoteCommandType
import com.example.data.model.StaffMemberRole
import com.example.data.model.StaffRole
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperTheme
import com.example.enterprise.AppLauncherSplitter
import com.example.enterprise.CustomerBindingInfo
import com.example.enterprise.DevicePortalMode
import com.example.enterprise.DeviceRoleLockStore
import com.example.enterprise.EnterpriseCapabilities
import com.example.enterprise.EnterpriseDeviceController
import com.example.enterprise.LaunchedAppEntry
import com.example.enterprise.SecurityCryptoUtils
import com.example.enterprise.WallpaperRenderer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MobiWorldViewModel(
    appContext: Context,
    private val launchedEntry: LaunchedAppEntry,
    private val repository: MobiWorldRepository,
    private val enterpriseController: EnterpriseDeviceController,
    private val roleLockStore: DeviceRoleLockStore,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private val appContext = appContext.applicationContext

    private val _enterpriseCaps = MutableStateFlow(enterpriseController.inspectCapabilities())
    val enterpriseCaps: StateFlow<EnterpriseCapabilities> = _enterpriseCaps.asStateFlow()

    private val _bindingInfo = MutableStateFlow(roleLockStore.readState())
    val bindingInfo: StateFlow<CustomerBindingInfo> = _bindingInfo.asStateFlow()

    private val _isAdminLauncherEnabled = MutableStateFlow(AppLauncherSplitter.isAdminLauncherEnabled(this.appContext))
    val isAdminLauncherEnabled: StateFlow<Boolean> = _isAdminLauncherEnabled.asStateFlow()

    private val _isCustomerLauncherEnabled = MutableStateFlow(AppLauncherSplitter.isCustomerLauncherEnabled(this.appContext))
    val isCustomerLauncherEnabled: StateFlow<Boolean> = _isCustomerLauncherEnabled.asStateFlow()

    private val _selectedPortal = MutableStateFlow(PortalRole.CUSTOMER)
    val selectedPortal: StateFlow<PortalRole> = _selectedPortal.asStateFlow()

    private val _activeStaffRole = MutableStateFlow(StaffMemberRole.SHOP_OWNER)
    val activeStaffRole: StateFlow<StaffMemberRole> = _activeStaffRole.asStateFlow()

    private val _twoFactorSessionUnlocked = MutableStateFlow(false)
    val twoFactorSessionUnlocked: StateFlow<Boolean> = _twoFactorSessionUnlocked.asStateFlow()

    private val _localTotpSecret = MutableStateFlow(SecurityCryptoUtils.generateTwoFactorSecret())
    val localTotpSecret: StateFlow<String> = _localTotpSecret.asStateFlow()

    private val _selectedDeviceId = MutableStateFlow<String?>(null)
    val selectedDeviceId: StateFlow<String?> = _selectedDeviceId.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .asUiState("Failed to observe profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val ownerDevicesState: StateFlow<UiState<List<FinancedDevice>>> = repository.observeOwnerDevices(currentUserId)
        .asUiState("Failed to load managed devices")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val customerDevicesState: StateFlow<UiState<List<FinancedDevice>>> =
        if (currentUserEmail.isBlank()) {
            MutableStateFlow(UiState.Success(emptyList()))
        } else {
            repository.observeCustomerDevices(currentUserEmail)
                .asUiState("Failed to load customer devices")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    val staffRolesState: StateFlow<UiState<List<StaffRole>>> = repository.observeStaffRoles(currentUserId)
        .asUiState("Failed to load staff roles")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val selectedDeviceState: StateFlow<FinancedDevice?> = combine(
        _selectedDeviceId,
        _selectedPortal,
        ownerDevicesState,
        customerDevicesState
    ) { selId, portal, ownerUi, customerUi ->
        val list = if (portal == PortalRole.ADMIN) {
            (ownerUi as? UiState.Success)?.data.orEmpty()
        } else {
            (customerUi as? UiState.Success)?.data.orEmpty()
        }
        list.firstOrNull { it.id == selId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val selectedDeviceInstallments: StateFlow<UiState<List<InstallmentRecord>>> =
        combine(selectedDeviceState, _selectedPortal) { device, portal -> device to portal }
            .flatMapLatest { (device, portal) ->
                if (device == null) {
                    flowOf<UiState<List<InstallmentRecord>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeInstallments(
                        deviceId = device.id,
                        ownerUid = device.ownerUid,
                        customerEmail = device.customerEmail,
                        asOwner = portal == PortalRole.ADMIN
                    ).asUiState("Failed to load installments")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val selectedDeviceLogs: StateFlow<UiState<List<ManagementLog>>> =
        combine(selectedDeviceState, _selectedPortal) { device, portal -> device to portal }
            .flatMapLatest { (device, portal) ->
                if (device == null) {
                    flowOf<UiState<List<ManagementLog>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeManagementLogs(
                        deviceId = device.id,
                        ownerUid = device.ownerUid,
                        customerEmail = device.customerEmail,
                        asOwner = portal == PortalRole.ADMIN
                    ).asUiState("Failed to load management history")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val selectedDeviceNotifications: StateFlow<UiState<List<CustomerNotification>>> =
        combine(selectedDeviceState, _selectedPortal) { device, portal -> device to portal }
            .flatMapLatest { (device, portal) ->
                if (device == null) {
                    flowOf<UiState<List<CustomerNotification>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeNotifications(
                        deviceId = device.id,
                        ownerUid = device.ownerUid,
                        customerEmail = device.customerEmail,
                        asOwner = portal == PortalRole.ADMIN
                    ).asUiState("Failed to load notifications")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    init {
        roleLockStore.ensureCustomerMode()
        roleLockStore.saveCustomerEmail(currentUserEmail)
        _bindingInfo.value = roleLockStore.readState()
        _selectedPortal.value = PortalRole.CUSTOMER
        _isAdminLauncherEnabled.value = false
        _isCustomerLauncherEnabled.value = true
        com.example.enterprise.EmiSyncForegroundService.startOrEnsureRunning(this.appContext)

        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUserId,
                email = currentUserEmail,
                displayName = currentUserName
            ).onSuccess { profile ->
                if (!profile.twoFactorEnabled) {
                    _twoFactorSessionUnlocked.value = true
                }
            }
        }

        viewModelScope.launch {
            customerDevicesState.collect { state ->
                val devices = (state as? UiState.Success)?.data ?: return@collect
                val locked = devices.firstOrNull { it.lockStatusEnum == DeviceLockStatus.LOCKED }
                if (locked != null) {
                    roleLockStore.setLockGuardState(
                        locked = true,
                        dueAmount = locked.outstandingBalance,
                        monthlyEmi = locked.monthlyInstallment,
                        agreementId = locked.emiAgreementId
                    )
                } else {
                    roleLockStore.setLockGuardState(locked = false)
                }

                val released = devices.firstOrNull {
                    it.enrollmentStatusEnum == EnrollmentStatus.DEMO_MODE_UNENROLLED && !it.frpPolicyActive
                }
                val caps = refreshEnterpriseCapabilities()
                if (released != null) {
                    if (caps.canEnforceOsLock) {
                        enterpriseController.releaseDeviceOwnerAndAdmin(null)
                        refreshEnterpriseCapabilities()
                    }
                } else if (devices.isNotEmpty()) {
                    val primary = devices.first()
                    if (caps.isDeviceOwnerActive) {
                        enterpriseController.applyDeviceOwnerHardening(
                            frpAdminAccount = roleLockStore.readState().boundShopEmail ?: currentUserEmail,
                            enableFrp = primary.frpPolicyActive
                        )
                    }
                    if (primary.enrollmentStatusEnum != caps.enrollmentStatus ||
                        primary.oemIntegrationEnum != caps.oemIntegration
                    ) {
                        repository.syncCustomerDeviceEnrollment(primary, caps)
                    }
                }
            }
        }
    }

    fun refreshBindingInfo(): CustomerBindingInfo {
        val state = roleLockStore.readState()
        _bindingInfo.value = state
        _isAdminLauncherEnabled.value = false
        _isCustomerLauncherEnabled.value = true
        _selectedPortal.value = PortalRole.CUSTOMER
        return state
    }

    fun bindAsCustomerOnly(shopEmail: String?, agreementId: String?) {
        AppLauncherSplitter.lockPhoneToCustomerAppOnly(
            context = appContext,
            shopEmail = shopEmail,
            agreementId = agreementId
        )
        refreshBindingInfo()
        viewModelScope.launch {
            repository.updateActivePortal(currentUserId, PortalRole.CUSTOMER)
        }
        _feedbackMessage.value = if (!shopEmail.isNullOrBlank()) {
            "Mobi Care linked to Mobi World shop ($shopEmail)."
        } else {
            "Mobi Care Customer protection active."
        }
    }

    fun lockPhoneToAdminAppOnly() {
        if (roleLockStore.readState().mode == DevicePortalMode.CUSTOMER_ONLY) {
            _feedbackMessage.value = "Customer handsets cannot enable Mobi Admin."
            return
        }
        AppLauncherSplitter.lockPhoneToAdminAppOnly(appContext)
        refreshBindingInfo()
        _feedbackMessage.value = "Mobi Care customer icon hidden. This shop phone shows Mobi Admin only."
    }

    fun restoreBothLaunchersForTesting() {
        if (roleLockStore.readState().mode == DevicePortalMode.CUSTOMER_ONLY) {
            _feedbackMessage.value = "Customer handsets cannot show Mobi Admin."
            return
        }
        AppLauncherSplitter.restoreBothLaunchersForTesting(appContext)
        refreshBindingInfo()
        _feedbackMessage.value = "Both Mobi Admin and Mobi Care app icons restored on this Shop phone."
    }

    fun saveApkDownloadUrl(url: String) {
        roleLockStore.saveApkDownloadUrl(url)
        _bindingInfo.value = roleLockStore.readState()
        _feedbackMessage.value = "Customer APK install link saved."
    }

    fun refreshEnterpriseCapabilities(): EnterpriseCapabilities {
        val caps = enterpriseController.inspectCapabilities()
        _enterpriseCaps.value = caps
        return caps
    }

    fun createDeviceAdminIntent(): Intent = enterpriseController.createActivateDeviceAdminIntent()

    fun deactivateDeviceAdmin() {
        if (_bindingInfo.value.mode == DevicePortalMode.CUSTOMER_ONLY) {
            _feedbackMessage.value = "Device Admin deactivation is disabled inside the Customer Portal."
            return
        }
        val caps = refreshEnterpriseCapabilities()
        if (caps.isDeviceOwnerActive) {
            _feedbackMessage.value = "Android Enterprise Device Owner cannot be removed by the user while device is enrolled."
            return
        }
        val removed = enterpriseController.deactivateDeviceAdmin()
        refreshEnterpriseCapabilities()
        _feedbackMessage.value = if (removed) {
            "Device Administrator deactivated on this device."
        } else {
            "Device Administrator was not active."
        }
    }

    private var lastEnforcedOsLockDeviceId: String? = null

    fun syncOsLockState(lockedDeviceId: String?, activity: Activity?) {
        if (lockedDeviceId != null) {
            if (lastEnforcedOsLockDeviceId != lockedDeviceId) {
                lastEnforcedOsLockDeviceId = lockedDeviceId
                enforceCustomerDeviceLock(activity)
            }
        } else if (lastEnforcedOsLockDeviceId != null) {
            lastEnforcedOsLockDeviceId = null
            releaseCustomerDeviceLock(activity)
        }
    }

    fun enforceCustomerDeviceLock(activity: Activity?) {
        val caps = refreshEnterpriseCapabilities()
        if (caps.canEnforceOsLock) {
            enterpriseController.executeOfficialLock()
        }
        enterpriseController.enforceLockScreenAndPinning(activity)
    }

    fun ensureLockPinningOnResume(activity: Activity?, isLockedCustomer: Boolean) {
        if (!isLockedCustomer || activity == null) return
        val caps = refreshEnterpriseCapabilities()
        if (caps.canEnforceOsLock && !enterpriseController.isScreenLockedOrPinned()) {
            enterpriseController.executeOfficialLock()
        }
        enterpriseController.enforceLockScreenAndPinning(activity)
    }

    fun isScreenLockedOrPinned(): Boolean = enterpriseController.isScreenLockedOrPinned()

    fun releaseCustomerDeviceLock(activity: Activity?) {
        enterpriseController.releaseKioskLockIfDeviceOwner(activity)
    }

    fun syncCustomerEnrollment(device: FinancedDevice, activity: Activity? = null) {
        var caps = refreshEnterpriseCapabilities()
        if (device.enrollmentStatusEnum == EnrollmentStatus.DEMO_MODE_UNENROLLED && !device.frpPolicyActive) {
            if (caps.canEnforceOsLock) {
                enterpriseController.releaseDeviceOwnerAndAdmin(activity)
                caps = refreshEnterpriseCapabilities()
            }
        } else if (caps.isDeviceOwnerActive) {
            enterpriseController.applyDeviceOwnerHardening(
                frpAdminAccount = roleLockStore.readState().boundShopEmail ?: currentUserEmail,
                enableFrp = device.frpPolicyActive
            )
        }
        viewModelScope.launch {
            repository.syncCustomerDeviceEnrollment(device, caps)
        }
    }

    fun selectDevice(deviceId: String) {
        _selectedDeviceId.value = deviceId
    }

    fun setActiveStaffRole(role: StaffMemberRole) {
        _activeStaffRole.value = role
        _feedbackMessage.value = "Active RBAC view switched to ${role.label}"
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun enrollTwoFactor(verificationCode: String) {
        val secret = _localTotpSecret.value
        if (!SecurityCryptoUtils.verifyTotp(secret, verificationCode)) {
            _feedbackMessage.value = "Invalid 6-digit TOTP code. Check the current code and try again."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val hash = SecurityCryptoUtils.sha256Hex("$currentUserId:$secret")
            repository.enableTwoFactor(currentUserId, hash)
                .onSuccess {
                    _twoFactorSessionUnlocked.value = true
                    _feedbackMessage.value = "Two-Factor Authentication enabled and verified."
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to enable 2FA" }
            _isBusy.value = false
        }
    }

    fun verifyTwoFactorSession(verificationCode: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val secret = _localTotpSecret.value
        val validTotp = SecurityCryptoUtils.verifyTotp(secret, verificationCode)
        val validHashMatch = profile?.twoFactorSecretHash != null && verificationCode.trim().length == 6 && validTotp
        if (!validTotp && !validHashMatch) {
            _feedbackMessage.value = "2FA verification failed. Enter the current 6-digit TOTP code."
            return
        }
        viewModelScope.launch {
            repository.recordTwoFactorVerified(currentUserId)
            _twoFactorSessionUnlocked.value = true
            _feedbackMessage.value = "Admin session unlocked with 2FA verification."
        }
    }

    fun lockAdminSessionFor2faTest() {
        _twoFactorSessionUnlocked.value = false
    }

    fun registerDevice(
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
        totalInstallments: Long,
        onRegistered: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            repository.registerDevice(
                imei1 = imei1,
                imei2 = imei2,
                serialNumber = serialNumber,
                brand = brand,
                model = model,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail,
                purchaseDateMillis = purchaseDateMillis,
                emiAgreementId = emiAgreementId,
                totalAmount = totalAmount,
                downPayment = downPayment,
                totalInstallments = totalInstallments,
                enterpriseCaps = caps
            ).onSuccess { newId ->
                _selectedDeviceId.value = newId
                _feedbackMessage.value = "Device $brand $model registered and EMI schedule generated."
                onRegistered(newId)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Registration failed"
            }
            _isBusy.value = false
        }
    }

    fun verifyInstallmentPayment(
        device: FinancedDevice,
        installment: InstallmentRecord,
        paymentMethod: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            repository.verifyInstallmentPayment(
                device = device,
                installment = installment,
                paymentMethod = paymentMethod,
                actorRole = _activeStaffRole.value,
                enterpriseCaps = caps
            ).onSuccess { receipt ->
                _feedbackMessage.value = "Payment verified! Receipt $receipt issued."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Payment verification failed"
            }
            _isBusy.value = false
        }
    }

    fun markInstallmentOverdue(device: FinancedDevice, installment: InstallmentRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            repository.markInstallmentOverdue(
                device = device,
                installment = installment,
                actorRole = _activeStaffRole.value,
                enterpriseCaps = caps
            ).onSuccess {
                _feedbackMessage.value = "Installment #${installment.installmentNumber} flagged overdue. Remote Lock is now authorized."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to update installment"
            }
            _isBusy.value = false
        }
    }

    fun executeRemoteCommand(device: FinancedDevice, command: RemoteCommandType) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            repository.executeRemoteCommand(
                device = device,
                command = command,
                actorRole = _activeStaffRole.value,
                enterpriseCaps = caps
            ).onSuccess { outcome ->
                _feedbackMessage.value = outcome
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Command failed"
            }
            _isBusy.value = false
        }
    }

    fun updateFrpPolicy(device: FinancedDevice, enabled: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            if (caps.isDeviceOwnerActive && device.customerEmail.equals(currentUserEmail, ignoreCase = true)) {
                enterpriseController.applyDeviceOwnerHardening(
                    frpAdminAccount = currentUserEmail,
                    enableFrp = enabled
                )
            }
            repository.updateFrpPolicy(device, enabled, _activeStaffRole.value, caps)
                .onSuccess { msg -> _feedbackMessage.value = msg }
                .onFailure { err -> _feedbackMessage.value = err.localizedMessage ?: "FRP policy update failed" }
            _isBusy.value = false
        }
    }

    fun releaseDeviceProtection(device: FinancedDevice, activity: Activity? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            if (caps.canEnforceOsLock && device.customerEmail.equals(currentUserEmail, ignoreCase = true)) {
                enterpriseController.releaseDeviceOwnerAndAdmin(activity)
                refreshEnterpriseCapabilities()
            }
            repository.releaseDeviceProtection(device, _activeStaffRole.value, caps)
                .onSuccess { msg -> _feedbackMessage.value = msg }
                .onFailure { err -> _feedbackMessage.value = err.localizedMessage ?: "Failed to release device protection" }
            _isBusy.value = false
        }
    }

    fun dispatchWallpaper(device: FinancedDevice, message: String, theme: WallpaperTheme) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            repository.dispatchWallpaper(device, message, theme, _activeStaffRole.value, caps)
                .onSuccess { _feedbackMessage.value = "Branded wallpaper dispatched to customer for voluntary review." }
                .onFailure { err -> _feedbackMessage.value = err.localizedMessage ?: "Wallpaper dispatch failed" }
            _isBusy.value = false
        }
    }

    fun applyCustomerWallpaperVoluntarily(context: Context, device: FinancedDevice, theme: WallpaperTheme) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            WallpaperRenderer.applyVoluntaryWallpaper(
                context = context,
                device = device,
                customMessage = device.wallpaperMessage,
                theme = theme
            ).onSuccess {
                repository.recordCustomerWallpaperApplied(device, caps)
                _feedbackMessage.value = "Mobi World EMI reminder wallpaper applied voluntarily."
            }.onFailure { err ->
                _feedbackMessage.value = "Unable to set wallpaper: ${err.localizedMessage}"
            }
            _isBusy.value = false
        }
    }

    fun updateCustomerConsent(
        device: FinancedDevice,
        consentLocation: Boolean,
        consentNotifications: Boolean,
        cityLabel: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            repository.updateCustomerConsent(device, consentLocation, consentNotifications, cityLabel, caps)
                .onSuccess { _feedbackMessage.value = "Privacy & consent preferences saved." }
                .onFailure { err -> _feedbackMessage.value = err.localizedMessage ?: "Failed to update consent" }
            _isBusy.value = false
        }
    }

    fun sendNotification(
        device: FinancedDevice,
        title: String,
        message: String,
        category: NotificationCategory,
        isCustomerSupport: Boolean = false
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val caps = refreshEnterpriseCapabilities()
            repository.sendNotification(device, title, message, category, caps, isCustomerSupport)
                .onSuccess {
                    _feedbackMessage.value = if (isCustomerSupport) {
                        "Support request sent to Mobi World."
                    } else {
                        "Notification sent to ${device.customerName}."
                    }
                }
                .onFailure { err -> _feedbackMessage.value = err.localizedMessage ?: "Failed to send message" }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(deviceId: String, notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(deviceId, notificationId)
        }
    }

    fun addStaffMember(name: String, email: String, role: StaffMemberRole, twoFactorRequired: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addStaffMember(currentUserId, name, email, role, twoFactorRequired)
                .onSuccess { _feedbackMessage.value = "Staff member $name added with ${role.label} access." }
                .onFailure { err -> _feedbackMessage.value = err.localizedMessage ?: "Failed to add staff" }
            _isBusy.value = false
        }
    }

    fun toggleStaffActive(member: StaffRole) {
        viewModelScope.launch {
            repository.toggleStaffActive(member)
                .onFailure { err -> _feedbackMessage.value = err.localizedMessage ?: "Failed to update staff status" }
        }
    }

    fun buildZeroTouchQrJson(agreementId: String): String =
        enterpriseController.buildZeroTouchQrPayload(
            shopAdminEmail = currentUserEmail,
            agreementId = agreementId,
            apkDownloadUrl = _bindingInfo.value.savedApkUrl.takeIf { it.isNotBlank() }
        )

    fun buildAdbDeviceOwnerCommand(): String =
        enterpriseController.buildAdbDeviceOwnerCommand()

    private fun <T> Flow<T>.asUiState(fallbackMessage: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }

    private companion object {
        const val TAG = "MobiWorldVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
