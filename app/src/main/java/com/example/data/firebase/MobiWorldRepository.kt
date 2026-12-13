package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CustomerNotification
import com.example.data.model.DeviceLockStatus
import com.example.data.model.EnrollmentStatus
import com.example.data.model.FinancedDevice
import com.example.data.model.InstallmentRecord
import com.example.data.model.InstallmentStatus
import com.example.data.model.ManagementLog
import com.example.data.model.NotificationCategory
import com.example.data.model.OemIntegration
import com.example.data.model.PaymentStatus
import com.example.data.model.PortalRole
import com.example.data.model.RemoteCommandType
import com.example.data.model.StaffMemberRole
import com.example.data.model.StaffRole
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperTheme
import com.example.enterprise.EnterpriseCapabilities
import com.example.enterprise.SecurityCryptoUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.UUID

class MobiWorldRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun requireUserEmail(): String {
        return auth.currentUser?.email?.lowercase()
            ?: throw IllegalStateException("Verified Google email is required.")
    }

    // --- USER PROFILE & 2FA ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val currentUid = requireUserId()
        require(currentUid == uid) { "Session mismatch" }
        val path = "users/$uid"
        db.collection("users").document(uid)
            .snapshots()
            .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.GET, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun ensureUserProfile(uid: String, email: String, displayName: String): Result<UserProfile> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (existing != null) {
                Result.success(existing)
            } else {
                val safeName = displayName.trim().ifBlank { "Mobi World User" }.take(80)
                val safeEmail = email.trim().lowercase().ifBlank { "user@mobiworld.example" }.take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "email" to safeEmail,
                    "displayName" to safeName,
                    "activePortal" to PortalRole.ADMIN.name,
                    "twoFactorEnabled" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                val created = docRef.get().await().toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid, email = safeEmail, displayName = safeName)
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateActivePortal(uid: String, portal: PortalRole): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "activePortal" to portal.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun enableTwoFactor(uid: String, secretHash: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "twoFactorEnabled" to true,
                    "twoFactorSecretHash" to secretHash,
                    "lastVerifiedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordTwoFactorVerified(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "lastVerifiedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DEVICES STREAMS ---

    fun observeOwnerDevices(ownerUid: String): Flow<List<FinancedDevice>> = flow {
        val uid = requireUserId()
        check(uid == ownerUid)
        val path = "devices"
        db.collection("devices")
            .whereEqualTo("ownerUid", ownerUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FinancedDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeCustomerDevices(customerEmail: String): Flow<List<FinancedDevice>> = flow {
        val uid = requireUserId()
        val normalized = customerEmail.trim().lowercase()
        require(normalized.isNotBlank()) { "Customer email cannot be blank" }
        val path = "devices"
        db.collection("devices")
            .whereEqualTo("customerEmail", normalized)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FinancedDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    // --- SUBCOLLECTION STREAMS ---

    fun observeInstallments(deviceId: String, ownerUid: String, customerEmail: String, asOwner: Boolean): Flow<List<InstallmentRecord>> = flow {
        val uid = requireUserId()
        val path = "devices/$deviceId/installments"
        val query = if (asOwner) {
            db.collection("devices").document(deviceId).collection("installments")
                .whereEqualTo("ownerUid", ownerUid)
        } else {
            db.collection("devices").document(deviceId).collection("installments")
                .whereEqualTo("customerEmail", customerEmail.lowercase())
        }
        query.snapshots()
            .map { snap ->
                snap.toObjects(InstallmentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.installmentNumber }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeManagementLogs(deviceId: String, ownerUid: String, customerEmail: String, asOwner: Boolean): Flow<List<ManagementLog>> = flow {
        val uid = requireUserId()
        val path = "devices/$deviceId/management_logs"
        val query = if (asOwner) {
            db.collection("devices").document(deviceId).collection("management_logs")
                .whereEqualTo("ownerUid", ownerUid)
        } else {
            db.collection("devices").document(deviceId).collection("management_logs")
                .whereEqualTo("customerEmail", customerEmail.lowercase())
        }
        query.snapshots()
            .map { snap ->
                snap.toObjects(ManagementLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeNotifications(deviceId: String, ownerUid: String, customerEmail: String, asOwner: Boolean): Flow<List<CustomerNotification>> = flow {
        val uid = requireUserId()
        val path = "devices/$deviceId/notifications"
        val query = if (asOwner) {
            db.collection("devices").document(deviceId).collection("notifications")
                .whereEqualTo("ownerUid", ownerUid)
        } else {
            db.collection("devices").document(deviceId).collection("notifications")
                .whereEqualTo("customerEmail", customerEmail.lowercase())
        }
        query.snapshots()
            .map { snap ->
                snap.toObjects(CustomerNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    // --- STAFF ROLES ---

    fun observeStaffRoles(ownerUid: String): Flow<List<StaffRole>> = flow {
        val uid = requireUserId()
        check(uid == ownerUid)
        val path = "staff_roles"
        db.collection("staff_roles")
            .whereEqualTo("ownerUid", ownerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(StaffRole::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.memberName }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun addStaffMember(
        ownerUid: String,
        memberName: String,
        memberEmail: String,
        role: StaffMemberRole,
        twoFactorRequired: Boolean
    ): Result<Unit> {
        val memberId = "staff_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "staff_roles/$memberId"
        return try {
            val uid = requireUserId()
            check(uid == ownerUid)
            val cleanName = memberName.trim().take(80)
            val cleanEmail = memberEmail.trim().lowercase().take(120)
            require(cleanName.isNotBlank()) { "Staff name is required" }
            require(cleanEmail.contains("@")) { "Valid staff email is required" }

            val payload = mapOf(
                "ownerUid" to ownerUid,
                "memberName" to cleanName,
                "memberEmail" to cleanEmail,
                "role" to role.name,
                "twoFactorRequired" to twoFactorRequired,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("staff_roles").document(memberId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStaffActive(member: StaffRole): Result<Unit> {
        val path = "staff_roles/${member.id}"
        return try {
            val uid = requireUserId()
            check(uid == member.ownerUid)
            db.collection("staff_roles").document(member.id).update(
                mapOf(
                    "active" to !member.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DEVICE REGISTRATION ---

    suspend fun registerDevice(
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
        enterpriseCaps: EnterpriseCapabilities
    ): Result<String> {
        val deviceId = "dev_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "devices/$deviceId"
        return try {
            val uid = requireUserId()
            val actorEmail = requireUserEmail()

            val cleanedImei1 = imei1.trim().filter(Char::isDigit)
            require(SecurityCryptoUtils.isValidImeiFormat15(cleanedImei1)) {
                "IMEI 1 must be a 15-digit number."
            }
            val cleanedImei2 = imei2.trim().filter(Char::isDigit)
            if (cleanedImei2.isNotEmpty()) {
                require(SecurityCryptoUtils.isValidImeiFormat15(cleanedImei2)) {
                    "IMEI 2 must be empty or a 15-digit number."
                }
            }
            require(brand.trim().length in 1..50) { "Brand must be 1–50 characters." }
            require(model.trim().length in 1..80) { "Model must be 1–80 characters." }
            require(customerName.trim().length in 1..80) { "Customer name is required." }
            require(customerPhone.trim().length in 5..24) { "Customer phone must be at least 5 digits." }
            val cleanCustomerEmail = customerEmail.trim().lowercase()
            require(cleanCustomerEmail.contains("@") && cleanCustomerEmail.length in 3..120) {
                "Valid customer Google email is required."
            }
            require(emiAgreementId.trim().length in 3..64) { "EMI Agreement ID must be 3–64 characters." }
            require(totalAmount > 0L) { "Total amount must be positive." }
            require(downPayment in 0L..totalAmount) { "Down payment cannot exceed total price." }
            require(totalInstallments in 1L..60L) { "Installments must be between 1 and 60." }

            val financed = (totalAmount - downPayment).coerceAtLeast(1L)
            val monthly = (financed / totalInstallments).coerceAtLeast(1L)

            val cal = Calendar.getInstance().apply {
                timeInMillis = purchaseDateMillis
                add(Calendar.MONTH, 1)
            }
            val firstDueMillis = cal.timeInMillis

            val payload = mapOf(
                "ownerUid" to uid,
                "imei1" to cleanedImei1,
                "imei2" to cleanedImei2.takeIf { it.isNotEmpty() },
                "serialNumber" to serialNumber.trim().take(64).takeIf { it.isNotEmpty() },
                "brand" to brand.trim(),
                "model" to model.trim(),
                "customerName" to customerName.trim(),
                "customerPhone" to customerPhone.trim(),
                "customerEmail" to cleanCustomerEmail,
                "purchaseDateMillis" to purchaseDateMillis,
                "emiAgreementId" to emiAgreementId.trim(),
                "totalAmount" to totalAmount,
                "downPayment" to downPayment,
                "monthlyInstallment" to monthly,
                "totalInstallments" to totalInstallments,
                "paidInstallments" to 0L,
                "nextDueDateMillis" to firstDueMillis,
                "paymentStatus" to PaymentStatus.CURRENT.name,
                "enrollmentStatus" to if (enterpriseCaps.isDeviceOwnerActive) {
                    EnrollmentStatus.DEVICE_OWNER_ACTIVE.name
                } else {
                    EnrollmentStatus.PENDING_PROVISIONING.name
                },
                "deviceLockStatus" to DeviceLockStatus.UNLOCKED.name,
                "oemIntegration" to enterpriseCaps.oemIntegration.name,
                "frpPolicyActive" to true,
                "consentLocation" to false,
                "consentNotifications" to true,
                "lastSyncAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("devices").document(deviceId).set(payload).await()

            val batch = db.batch()
            for (i in 1..totalInstallments.toInt()) {
                val dueCal = Calendar.getInstance().apply {
                    timeInMillis = purchaseDateMillis
                    add(Calendar.MONTH, i)
                }
                val instId = "inst_${i.toString().padStart(2, '0')}"
                val instPayload = mapOf(
                    "ownerUid" to uid,
                    "customerEmail" to cleanCustomerEmail,
                    "installmentNumber" to i.toLong(),
                    "amount" to monthly,
                    "dueDateMillis" to dueCal.timeInMillis,
                    "status" to InstallmentStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val instRef = db.collection("devices").document(deviceId)
                    .collection("installments").document(instId)
                batch.set(instRef, instPayload)
            }
            batch.commit().await()

            appendLog(
                deviceId = deviceId,
                ownerUid = uid,
                customerEmail = cleanCustomerEmail,
                actorUid = uid,
                actorEmail = actorEmail,
                actorRole = StaffMemberRole.SHOP_OWNER,
                action = "DEVICE_REGISTERED",
                details = "Registered ${brand.trim()} ${model.trim()} (IMEI1: ${imei1.trim()}) under ${emiAgreementId.trim()} for $totalInstallments monthly installments.",
                enrollmentMode = enrollmentModeTag(enterpriseCaps)
            )

            createNotificationInternal(
                deviceId = deviceId,
                ownerUid = uid,
                customerEmail = cleanCustomerEmail,
                title = "Welcome to Mobi World EMI Care",
                message = "Agreement ${emiAgreementId.trim()} is active for your ${brand.trim()} ${model.trim()}. Monthly EMI: ₹$monthly.",
                category = NotificationCategory.DEVICE_NOTICE
            )

            Result.success(deviceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- EMI MANAGEMENT & PAYMENT VERIFICATION ---

    suspend fun verifyInstallmentPayment(
        device: FinancedDevice,
        installment: InstallmentRecord,
        paymentMethod: String,
        actorRole: StaffMemberRole,
        enterpriseCaps: EnterpriseCapabilities
    ): Result<String> {
        val instPath = "devices/${device.id}/installments/${installment.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = requireUserEmail()
            check(uid == device.ownerUid) { "Only shop owner can verify payments." }
            require(actorRole.canVerifyPayments) { "Your assigned role cannot verify EMI payments." }
            require(installment.statusEnum != InstallmentStatus.VERIFIED) { "Installment is already verified." }

            val receiptNumber = "MW-RCPT-${System.currentTimeMillis().toString().takeLast(6)}"
            val nowMillis = System.currentTimeMillis()

            db.collection("devices").document(device.id)
                .collection("installments").document(installment.id)
                .update(
                    mapOf(
                        "status" to InstallmentStatus.VERIFIED.name,
                        "receiptNumber" to receiptNumber,
                        "paymentMethod" to paymentMethod.trim().take(40).ifBlank { "UPI" },
                        "paidAtMillis" to nowMillis,
                        "verifiedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            val newPaidCount = (device.paidInstallments + 1L).coerceAtMost(device.totalInstallments)
            val allSettled = newPaidCount >= device.totalInstallments
            val newPaymentStatus = if (allSettled) PaymentStatus.SETTLED else PaymentStatus.CURRENT

            val nextCal = Calendar.getInstance().apply {
                timeInMillis = device.nextDueDateMillis.takeIf { it > 0L } ?: nowMillis
                add(Calendar.MONTH, 1)
            }

            // Automatic unlock after verified settlement
            val wasLockedOrEligible = device.lockStatusEnum == DeviceLockStatus.LOCKED ||
                device.lockStatusEnum == DeviceLockStatus.LOCK_ELIGIBLE
            val autoUnlocked = wasLockedOrEligible && (newPaymentStatus == PaymentStatus.CURRENT || newPaymentStatus == PaymentStatus.SETTLED)
            val newLockStatus = if (autoUnlocked) DeviceLockStatus.UNLOCKED else device.lockStatusEnum

            db.collection("devices").document(device.id).update(
                mapOf(
                    "paidInstallments" to newPaidCount,
                    "nextDueDateMillis" to nextCal.timeInMillis,
                    "paymentStatus" to newPaymentStatus.name,
                    "deviceLockStatus" to newLockStatus.name,
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = actorEmail,
                actorRole = actorRole,
                action = "PAYMENT_VERIFIED",
                details = "Verified installment #${installment.installmentNumber} (₹${installment.amount}) via $paymentMethod. Receipt: $receiptNumber.",
                enrollmentMode = enrollmentModeTag(enterpriseCaps)
            )

            if (autoUnlocked) {
                appendLog(
                    deviceId = device.id,
                    ownerUid = device.ownerUid,
                    customerEmail = device.customerEmail,
                    actorUid = uid,
                    actorEmail = actorEmail,
                    actorRole = actorRole,
                    action = "AUTO_UNLOCK_ON_SETTLEMENT",
                    details = "Verified payment triggered automatic authorized device unlock.",
                    enrollmentMode = enrollmentModeTag(enterpriseCaps)
                )
            }

            createNotificationInternal(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                title = "Payment Receipt $receiptNumber",
                message = "Installment #${installment.installmentNumber} (₹${installment.amount}) verified via $paymentMethod. ${if (allSettled) "Agreement settled in full!" else "Device access is active."}",
                category = NotificationCategory.EMI_REMINDER
            )

            Result.success(receiptNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, instPath)
            Result.failure(e)
        }
    }

    suspend fun markInstallmentOverdue(
        device: FinancedDevice,
        installment: InstallmentRecord,
        actorRole: StaffMemberRole,
        enterpriseCaps: EnterpriseCapabilities
    ): Result<Unit> {
        val path = "devices/${device.id}/installments/${installment.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = requireUserEmail()
            check(uid == device.ownerUid)
            require(installment.statusEnum != InstallmentStatus.VERIFIED) { "Cannot mark verified installment overdue." }

            db.collection("devices").document(device.id)
                .collection("installments").document(installment.id)
                .update(
                    mapOf(
                        "status" to InstallmentStatus.OVERDUE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            val nextLockStatus = if (device.lockStatusEnum == DeviceLockStatus.LOCKED) {
                DeviceLockStatus.LOCKED
            } else {
                DeviceLockStatus.LOCK_ELIGIBLE
            }

            db.collection("devices").document(device.id).update(
                mapOf(
                    "paymentStatus" to PaymentStatus.OVERDUE.name,
                    "deviceLockStatus" to nextLockStatus.name,
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = actorEmail,
                actorRole = actorRole,
                action = "OVERDUE_FLAGGED",
                details = "Installment #${installment.installmentNumber} marked OVERDUE. Device is now eligible for authorized Remote Lock.",
                enrollmentMode = enrollmentModeTag(enterpriseCaps)
            )

            createNotificationInternal(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                title = "Payment Overdue Notice",
                message = "Installment #${installment.installmentNumber} (₹${installment.amount}) is overdue. Please settle your balance to prevent device lock.",
                category = NotificationCategory.PAYMENT_DUE
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REMOTE DEVICE COMMANDS ---

    suspend fun executeRemoteCommand(
        device: FinancedDevice,
        command: RemoteCommandType,
        actorRole: StaffMemberRole,
        enterpriseCaps: EnterpriseCapabilities
    ): Result<String> {
        val path = "devices/${device.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = requireUserEmail()
            check(uid == device.ownerUid) { "Only the registered shop owner may issue commands." }

            if (command == RemoteCommandType.LOCK || command == RemoteCommandType.UNLOCK) {
                require(actorRole.canIssueLock) {
                    "Role ${actorRole.label} is not authorized to issue Remote Lock/Unlock commands."
                }
            }

            if (command == RemoteCommandType.LOCK) {
                require(device.isLockEligible) {
                    "Authorized lock eligibility failed: Flag an installment OVERDUE before locking."
                }
            }

            val newLockStatus = when (command) {
                RemoteCommandType.LOCK -> DeviceLockStatus.LOCKED
                RemoteCommandType.UNLOCK -> DeviceLockStatus.UNLOCKED
                RemoteCommandType.SYNC -> device.lockStatusEnum
            }

            val newEnrollment = when {
                enterpriseCaps.isDeviceOwnerActive -> EnrollmentStatus.DEVICE_OWNER_ACTIVE
                enterpriseCaps.isAdminActive -> EnrollmentStatus.DEVICE_ADMIN_ACTIVE
                else -> device.enrollmentStatusEnum
            }

            db.collection("devices").document(device.id).update(
                mapOf(
                    "deviceLockStatus" to newLockStatus.name,
                    "enrollmentStatus" to newEnrollment.name,
                    "oemIntegration" to enterpriseCaps.oemIntegration.name,
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val actionLabel = when (command) {
                RemoteCommandType.LOCK -> "LOCK_COMMAND_VERIFIED"
                RemoteCommandType.UNLOCK -> "UNLOCK_COMMAND_VERIFIED"
                RemoteCommandType.SYNC -> "DEVICE_SYNC_VERIFIED"
            }

            val outcome = when (command) {
                RemoteCommandType.LOCK ->
                    "Remote Lock command verified and dispatched. Device status is now LOCKED."
                RemoteCommandType.UNLOCK ->
                    "Remote Unlock command verified and dispatched. Device status is now UNLOCKED."
                RemoteCommandType.SYNC ->
                    "Device status & policy telemetry synchronized (${enterpriseCaps.statusHeadline})."
            }

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = actorEmail,
                actorRole = actorRole,
                action = actionLabel,
                details = outcome,
                enrollmentMode = enrollmentModeTag(enterpriseCaps)
            )

            if (command == RemoteCommandType.LOCK || command == RemoteCommandType.UNLOCK) {
                createNotificationInternal(
                    deviceId = device.id,
                    ownerUid = device.ownerUid,
                    customerEmail = device.customerEmail,
                    title = if (command == RemoteCommandType.LOCK) "Device Locked — Overdue EMI" else "Device Unlocked",
                    message = if (command == RemoteCommandType.LOCK) {
                        "Your financed ${device.brand} ${device.model} has been locked due to an overdue EMI. Contact Mobi World support or verify payment to unlock."
                    } else {
                        "Your ${device.brand} ${device.model} has been unlocked by Mobi World."
                    },
                    category = NotificationCategory.DEVICE_NOTICE
                )
            }

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncCustomerDeviceEnrollment(device: FinancedDevice, caps: EnterpriseCapabilities): Result<Unit> {
        val path = "devices/${device.id}"
        return try {
            val uid = requireUserId()
            val email = requireUserEmail()
            db.collection("devices").document(device.id).update(
                mapOf(
                    "customerUid" to uid,
                    "enrollmentStatus" to caps.enrollmentStatus.name,
                    "oemIntegration" to caps.oemIntegration.name,
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = email,
                actorRole = StaffMemberRole.SHOP_OWNER,
                action = "DEVICE_ENROLLMENT_SYNCED",
                details = "Customer device reported enrollment: ${caps.enrollmentStatus.label} (${caps.oemIntegration.label}).",
                enrollmentMode = enrollmentModeTag(caps),
                overrideRoleString = "CUSTOMER"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFrpPolicy(
        device: FinancedDevice,
        enabled: Boolean,
        actorRole: StaffMemberRole,
        enterpriseCaps: EnterpriseCapabilities
    ): Result<String> {
        val path = "devices/${device.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = requireUserEmail()
            check(uid == device.ownerUid)
            require(actorRole.canIssueLock) { "Role ${actorRole.label} cannot modify FRP policy." }

            val customerHasDeviceOwner = enterpriseCaps.isDeviceOwnerActive ||
                device.enrollmentStatusEnum == EnrollmentStatus.DEVICE_OWNER_ACTIVE
            val updates = mutableMapOf<String, Any>(
                "frpPolicyActive" to enabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (enabled && device.enrollmentStatusEnum == EnrollmentStatus.DEMO_MODE_UNENROLLED) {
                updates["enrollmentStatus"] = if (enterpriseCaps.isDeviceOwnerActive) {
                    EnrollmentStatus.DEVICE_OWNER_ACTIVE.name
                } else {
                    EnrollmentStatus.PENDING_PROVISIONING.name
                }
            }
            db.collection("devices").document(device.id).update(updates).await()

            val summary = when {
                customerHasDeviceOwner && enabled ->
                    "Official Android Enterprise FRP & Factory Reset block ENABLED for customer device."
                customerHasDeviceOwner && !enabled ->
                    "Official Android Enterprise FRP & Factory Reset block DISABLED by Shop Admin."
                enabled ->
                    "FRP policy armed in cloud, but customer phone must be enrolled as Android Enterprise Device Owner (QR or USB ADB) to enforce OS Factory Reset block."
                else ->
                    "FRP policy turned OFF."
            }

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = actorEmail,
                actorRole = actorRole,
                action = "FRP_POLICY_REVIEWED",
                details = summary,
                enrollmentMode = enrollmentModeTag(enterpriseCaps)
            )
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun releaseDeviceProtection(
        device: FinancedDevice,
        actorRole: StaffMemberRole,
        enterpriseCaps: EnterpriseCapabilities
    ): Result<String> {
        val path = "devices/${device.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = requireUserEmail()
            check(uid == device.ownerUid)
            require(actorRole.canIssueLock) { "Role ${actorRole.label} cannot release device protection." }

            // Explicit Admin release signal: frpPolicyActive = false + enrollmentStatus = DEMO_MODE_UNENROLLED
            db.collection("devices").document(device.id).update(
                mapOf(
                    "frpPolicyActive" to false,
                    "deviceLockStatus" to DeviceLockStatus.UNLOCKED.name,
                    "enrollmentStatus" to EnrollmentStatus.DEMO_MODE_UNENROLLED.name,
                    "oemIntegration" to OemIntegration.CLOUD_POLICY_SYNC.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val summary = "Shop Admin turned OFF FRP & released Device Owner / Admin protection for customer handset."
            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = actorEmail,
                actorRole = actorRole,
                action = "PROTECTION_RELEASED_BY_ADMIN",
                details = summary,
                enrollmentMode = enrollmentModeTag(enterpriseCaps)
            )
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- WALLPAPER MANAGEMENT ---

    suspend fun dispatchWallpaper(
        device: FinancedDevice,
        message: String,
        theme: WallpaperTheme,
        actorRole: StaffMemberRole,
        enterpriseCaps: EnterpriseCapabilities
    ): Result<Unit> {
        val path = "devices/${device.id}"
        return try {
            val uid = requireUserId()
            val actorEmail = requireUserEmail()
            check(uid == device.ownerUid)
            val cleanMsg = message.trim().take(240)
            require(cleanMsg.isNotEmpty()) { "Wallpaper message cannot be empty." }

            db.collection("devices").document(device.id).update(
                mapOf(
                    "wallpaperMessage" to cleanMsg,
                    "wallpaperTheme" to theme.name,
                    "wallpaperDispatchedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = actorEmail,
                actorRole = actorRole,
                action = "WALLPAPER_DISPATCHED",
                details = "Branded ${theme.label} EMI reminder wallpaper sent for voluntary customer application.",
                enrollmentMode = enrollmentModeTag(enterpriseCaps)
            )

            createNotificationInternal(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                title = "Branded EMI Reminder Wallpaper Ready",
                message = "Mobi World shared a new ${theme.label} EMI reminder wallpaper for your voluntary review in the Wallpaper tab.",
                category = NotificationCategory.EMI_REMINDER
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCustomerWallpaperApplied(device: FinancedDevice, caps: EnterpriseCapabilities): Result<Unit> {
        val path = "devices/${device.id}"
        return try {
            val uid = requireUserId()
            val email = requireUserEmail()
            db.collection("devices").document(device.id).update(
                mapOf(
                    "customerUid" to uid,
                    "wallpaperAppliedAtMillis" to System.currentTimeMillis(),
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = email,
                actorRole = StaffMemberRole.SHOP_OWNER,
                action = "WALLPAPER_APPLIED",
                details = "Customer voluntarily applied branded Mobi World EMI reminder wallpaper.",
                enrollmentMode = enrollmentModeTag(caps),
                overrideRoleString = "CUSTOMER"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOMER CONSENT & NOTIFICATIONS ---

    suspend fun updateCustomerConsent(
        device: FinancedDevice,
        consentLocation: Boolean,
        consentNotifications: Boolean,
        cityLabel: String?,
        caps: EnterpriseCapabilities
    ): Result<Unit> {
        val path = "devices/${device.id}"
        return try {
            val uid = requireUserId()
            val email = requireUserEmail()
            val updates = mutableMapOf<String, Any>(
                "customerUid" to uid,
                "consentLocation" to consentLocation,
                "consentNotifications" to consentNotifications,
                "lastSyncAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (consentLocation && !cityLabel.isNullOrBlank()) {
                updates["lastKnownCity"] = cityLabel.trim().take(80)
            }
            db.collection("devices").document(device.id).update(updates).await()

            appendLog(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                actorUid = uid,
                actorEmail = email,
                actorRole = StaffMemberRole.SHOP_OWNER,
                action = "CONSENT_UPDATED",
                details = "Transparent consent updated: Location=$consentLocation, Notifications=$consentNotifications.",
                enrollmentMode = enrollmentModeTag(caps),
                overrideRoleString = "CUSTOMER"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendNotification(
        device: FinancedDevice,
        title: String,
        message: String,
        category: NotificationCategory,
        enterpriseCaps: EnterpriseCapabilities,
        isCustomerSupportMessage: Boolean = false
    ): Result<Unit> {
        val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "devices/${device.id}/notifications/$notifId"
        return try {
            val uid = requireUserId()
            val email = requireUserEmail()
            createNotificationInternal(
                deviceId = device.id,
                ownerUid = device.ownerUid,
                customerEmail = device.customerEmail,
                title = title.trim().take(100),
                message = message.trim().take(500),
                category = if (isCustomerSupportMessage) NotificationCategory.SUPPORT else category,
                customId = notifId
            )
            if (!isCustomerSupportMessage) {
                appendLog(
                    deviceId = device.id,
                    ownerUid = device.ownerUid,
                    customerEmail = device.customerEmail,
                    actorUid = uid,
                    actorEmail = email,
                    actorRole = StaffMemberRole.SHOP_OWNER,
                    action = "REMINDER_SENT",
                    details = "Sent ${category.label}: ${title.trim().take(80)}",
                    enrollmentMode = enrollmentModeTag(enterpriseCaps)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(deviceId: String, notificationId: String): Result<Unit> {
        val path = "devices/$deviceId/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("devices").document(deviceId)
                .collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- HELPERS ---

    private fun enrollmentModeTag(caps: EnterpriseCapabilities): String = when {
        caps.isDeviceOwnerActive -> "DEVICE_OWNER"
        caps.isAdminActive -> "DEVICE_ADMIN"
        else -> "CLOUD_MANAGED"
    }

    private suspend fun createNotificationInternal(
        deviceId: String,
        ownerUid: String,
        customerEmail: String,
        title: String,
        message: String,
        category: NotificationCategory,
        customId: String = "notif_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    ) {
        val payload = mapOf(
            "ownerUid" to ownerUid,
            "customerEmail" to customerEmail.lowercase(),
            "title" to title.take(100),
            "message" to message.take(500),
            "category" to category.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("devices").document(deviceId)
            .collection("notifications").document(customId)
            .set(payload).await()
    }

    private suspend fun appendLog(
        deviceId: String,
        ownerUid: String,
        customerEmail: String,
        actorUid: String,
        actorEmail: String,
        actorRole: StaffMemberRole,
        action: String,
        details: String,
        enrollmentMode: String,
        overrideRoleString: String? = null
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val token = SecurityCryptoUtils.generateCommandVerificationToken(actorUid, deviceId, action)
        val payload = mapOf(
            "ownerUid" to ownerUid,
            "customerEmail" to customerEmail.lowercase(),
            "actorUid" to actorUid,
            "actorEmail" to actorEmail.lowercase(),
            "actorRole" to (overrideRoleString ?: actorRole.name),
            "action" to action.take(64),
            "details" to details.take(400),
            "verificationToken" to token,
            "enrollmentMode" to enrollmentMode,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("devices").document(deviceId)
            .collection("management_logs").document(logId)
            .set(payload).await()
    }

    private fun logStreamErrorIfActive(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
