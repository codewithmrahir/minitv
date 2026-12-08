package com.mtv.minitv.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserSubscription(
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val deviceId: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val appVersionCode: Long = 1L,
    val appVersionName: String = "1.0",
    val planStatus: String = "free", // "free", "pending", "active", "expired"
    val planName: String = "1 Month Premium",
    val planPriceInr: Long = 100L,
    val utrReference: String = "",
    val planStartedAt: Timestamp? = null,
    val planExpiresAt: Timestamp? = null,
    val favoriteChannels: List<String> = emptyList(),
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val planExpiresAtMillis: Long?
        get() = planExpiresAt?.toDate()?.time

    fun hasActivePremium(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (planStatus != "active") return false
        val expiresMs = planExpiresAtMillis ?: return true
        return expiresMs > nowMillis
    }

    fun remainingDays(nowMillis: Long = System.currentTimeMillis()): Long {
        val expiresMs = planExpiresAtMillis ?: return 0L
        if (expiresMs <= nowMillis) return 0L
        return ((expiresMs - nowMillis) / 86_400_000L) + 1L
    }
}

@Keep
@IgnoreExtraProperties
data class AppSettings(
    val planName: String = "1 Month Premium",
    val planPriceInr: Long = 100L,
    val planDurationDays: Long = 30L,
    val upiId: String = "",
    val upiMerchantName: String = "MiniTV Premium",
    val lockEnabled: Boolean = false,
    val noticeEnabled: Boolean = false,
    val noticeText: String = "",
    val channelFeedUrl: String = "",
    val includeDefaultFeed: Boolean = false,
    val playerAutoRetry: Boolean = true,
    val playerDefaultQuality: String = "Auto",
    val playerUserAgent: String = "",
    val updateEnabled: Boolean = false,
    val updateVersionCode: Long = 1L,
    val updateVersionName: String = "1.0",
    val updateForce: Boolean = false,
    val updateTitle: String = "Update Available",
    val updateWhatsNew: String = "",
    val updateMessage: String = "",
    val updateUrl: String = "",
    val updateButtonText: String = "UPDATE NOW",
    val telegramUrl: String = "",
    val contactEmail: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Playlist(
    @DocumentId val id: String = "",
    val name: String = "",
    val url: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedDevice(
    @DocumentId val id: String = "",
    val targetValue: String = "",
    val targetType: String = "device", // "uid" or "device"
    val reason: String = "",
    val durationDays: Long = 0L,
    @ServerTimestamp val bannedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val expiresAtMillis: Long?
        get() = expiresAt?.toDate()?.time

    fun isCurrentlyBlocked(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (durationDays <= 0L || expiresAtMillis == null) return true
        return (expiresAtMillis ?: 0L) > nowMillis
    }
}

@Keep
@IgnoreExtraProperties
data class CustomPinnedChannel(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "Live",
    val logoUrl: String = "",
    val streamUrl: String = "",
    val drmScheme: String = "",
    val drmLicense: String = "",
    val headersRaw: String = "",
    val enabled: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

