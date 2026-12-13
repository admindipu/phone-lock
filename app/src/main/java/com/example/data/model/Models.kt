package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PortalRole {
    ADMIN, CUSTOMER;

    companion object {
        fun safeValueOf(raw: String?): PortalRole =
            entries.firstOrNull { it.name == raw } ?: ADMIN
    }
}

enum class PaymentStatus(val label: String) {
    CURRENT("Current"),
    DUE_SOON("Due Soon"),
    OVERDUE("Overdue"),
    SETTLED("Settled");

    companion object {
        fun safeValueOf(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: CURRENT
    }
}

enum class EnrollmentStatus(val label: String) {
    PENDING_PROVISIONING("Pending Device Activation"),
    DEVICE_ADMIN_ACTIVE("Device Admin Active"),
    DEVICE_OWNER_ACTIVE("Device Owner Active"),
    OEM_FINANCING_ACTIVE("OEM Financing Active"),
    DEMO_MODE_UNENROLLED("Cloud Policy Sync");

    companion object {
        fun safeValueOf(raw: String?): EnrollmentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_PROVISIONING
    }
}

enum class DeviceLockStatus(val label: String) {
    UNLOCKED("Unlocked"),
    LOCKED("Locked"),
    LOCK_ELIGIBLE("Lock Eligible"),
    DEMO_PREVIEW("Unlocked");

    companion object {
        fun safeValueOf(raw: String?): DeviceLockStatus =
            entries.firstOrNull { it.name == raw } ?: UNLOCKED
    }
}

enum class OemIntegration(val label: String) {
    ANDROID_ENTERPRISE_DPC("Android Enterprise Device Owner"),
    ANDROID_DEVICE_ADMIN("Android Device Admin"),
    SAMSUNG_KNOX_GUARD("Samsung Knox Guard"),
    XIAOMI_FINANCING("Xiaomi Financing Lock"),
    CLOUD_POLICY_SYNC("Cloud Policy Sync"),
    DEMO_UNAVAILABLE("Standard Device");

    companion object {
        fun safeValueOf(raw: String?): OemIntegration =
            entries.firstOrNull { it.name == raw } ?: CLOUD_POLICY_SYNC
    }
}

enum class StaffMemberRole(val label: String, val canIssueLock: Boolean, val canManageStaff: Boolean, val canVerifyPayments: Boolean) {
    SHOP_OWNER("Shop Owner", true, true, true),
    FINANCE_MANAGER("Finance Manager", true, false, true),
    SUPPORT_AGENT("Support Agent", false, false, false);

    companion object {
        fun safeValueOf(raw: String?): StaffMemberRole =
            entries.firstOrNull { it.name == raw } ?: SHOP_OWNER
    }
}

enum class InstallmentStatus(val label: String) {
    PENDING("Pending"),
    DUE_SOON("Due Soon"),
    OVERDUE("Overdue"),
    PAID("Paid"),
    VERIFIED("Verified");

    companion object {
        fun safeValueOf(raw: String?): InstallmentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class NotificationCategory(val label: String) {
    EMI_REMINDER("EMI Reminder"),
    PAYMENT_DUE("Payment Due"),
    BALANCE_ALERT("Outstanding Balance"),
    DEVICE_NOTICE("Device Notice"),
    SUPPORT("Customer Support");

    companion object {
        fun safeValueOf(raw: String?): NotificationCategory =
            entries.firstOrNull { it.name == raw } ?: EMI_REMINDER
    }
}

enum class WallpaperTheme(val label: String) {
    OBSIDIAN_GOLD("Obsidian & Gold"),
    MATTE_CARBON("Matte Carbon"),
    ROYAL_EMERALD("Royal Emerald");

    companion object {
        fun safeValueOf(raw: String?): WallpaperTheme =
            entries.firstOrNull { it.name == raw } ?: OBSIDIAN_GOLD
    }
}

enum class RemoteCommandType {
    LOCK,
    UNLOCK,
    SYNC
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val activePortal: String = PortalRole.ADMIN.name,
    val twoFactorEnabled: Boolean = false,
    val twoFactorSecretHash: String? = null,
    val lastVerifiedAtMillis: Long? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancedDevice(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val imei1: String = "",
    val imei2: String? = null,
    val serialNumber: String? = null,
    val brand: String = "",
    val model: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerUid: String? = null,
    val purchaseDateMillis: Long = 0L,
    val emiAgreementId: String = "",
    val totalAmount: Long = 0L,
    val downPayment: Long = 0L,
    val monthlyInstallment: Long = 0L,
    val totalInstallments: Long = 1L,
    val paidInstallments: Long = 0L,
    val nextDueDateMillis: Long = 0L,
    val paymentStatus: String = PaymentStatus.CURRENT.name,
    val enrollmentStatus: String = EnrollmentStatus.DEMO_MODE_UNENROLLED.name,
    val deviceLockStatus: String = DeviceLockStatus.DEMO_PREVIEW.name,
    val oemIntegration: String = OemIntegration.DEMO_UNAVAILABLE.name,
    val frpPolicyActive: Boolean = false,
    val consentLocation: Boolean = false,
    val consentNotifications: Boolean = true,
    val wallpaperMessage: String? = null,
    val wallpaperTheme: String? = null,
    val wallpaperDispatchedAtMillis: Long? = null,
    val wallpaperAppliedAtMillis: Long? = null,
    val lastKnownCity: String? = null,
    val lastSyncAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.safeValueOf(paymentStatus)
    val enrollmentStatusEnum: EnrollmentStatus get() = EnrollmentStatus.safeValueOf(enrollmentStatus)
    val lockStatusEnum: DeviceLockStatus get() = DeviceLockStatus.safeValueOf(deviceLockStatus)
    val oemIntegrationEnum: OemIntegration get() = OemIntegration.safeValueOf(oemIntegration)
    val wallpaperThemeEnum: WallpaperTheme get() = WallpaperTheme.safeValueOf(wallpaperTheme)

    val financedPrincipal: Long get() = (totalAmount - downPayment).coerceAtLeast(0L)
    val paidInstallmentValue: Long get() = (paidInstallments * monthlyInstallment).coerceAtMost(financedPrincipal)
    val outstandingBalance: Long get() = (financedPrincipal - paidInstallmentValue).coerceAtLeast(0L)
    val remainingInstallments: Long get() = (totalInstallments - paidInstallments).coerceAtLeast(0L)
    val isLockEligible: Boolean get() = paymentStatusEnum == PaymentStatus.OVERDUE && remainingInstallments > 0L
}

@Keep
@IgnoreExtraProperties
data class InstallmentRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val customerEmail: String = "",
    val installmentNumber: Long = 1L,
    val amount: Long = 0L,
    val dueDateMillis: Long = 0L,
    val status: String = InstallmentStatus.PENDING.name,
    val receiptNumber: String? = null,
    val paymentMethod: String? = null,
    val paidAtMillis: Long? = null,
    val verifiedByUid: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: InstallmentStatus get() = InstallmentStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class ManagementLog(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val customerEmail: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = StaffMemberRole.SHOP_OWNER.name,
    val action: String = "",
    val details: String = "",
    val verificationToken: String = "",
    val enrollmentMode: String = "DEMO_MODE",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerNotification(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val customerEmail: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = NotificationCategory.EMI_REMINDER.name,
    val read: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val categoryEnum: NotificationCategory get() = NotificationCategory.safeValueOf(category)
}

@Keep
@IgnoreExtraProperties
data class StaffRole(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberEmail: String = "",
    val memberName: String = "",
    val role: String = StaffMemberRole.SUPPORT_AGENT.name,
    val twoFactorRequired: Boolean = true,
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val roleEnum: StaffMemberRole get() = StaffMemberRole.safeValueOf(role)
}
