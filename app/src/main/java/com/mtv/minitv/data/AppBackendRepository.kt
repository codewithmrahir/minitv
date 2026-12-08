package com.mtv.minitv.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.content.edit
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.mtv.minitv.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class AppBackendRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        appContext = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid?.trim().orEmpty()
        if (uid.isEmpty()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    @SuppressLint("HardwareIds")
    fun resolveDeviceId(): String {
        val androidId = try {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: Exception) {
            null
        }.orEmpty().trim()
        val raw = if (androidId.isNotEmpty() && androidId != "9774d56d682e549c") {
            androidId
        } else {
            val devPrefs = appContext.getSharedPreferences("MiniTvDevicePrefs", Context.MODE_PRIVATE)
            val existing = devPrefs.getString("install_device_id", null)
            if (!existing.isNullOrBlank()) {
                existing
            } else {
                val generated = "mtv_" + UUID.randomUUID().toString().replace("-", "").take(16)
                devPrefs.edit { putString("install_device_id", generated) }
                generated
            }
        }
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    }

    fun resolvePhoneName(): String {
        val manufacturer = (Build.MANUFACTURER ?: "").trim()
        val model = (Build.MODEL ?: "").trim()
        val combined = when {
            manufacturer.isEmpty() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }.trim()
        return combined.ifBlank { "Android Device" }.take(100)
    }

    suspend fun registerOrSyncUser(): Result<Unit> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
        val uid = currentUser.uid.trim()
        if (uid.isEmpty()) {
            return Result.failure(IllegalStateException("Invalid signed-in account."))
        }
        val path = "users/$uid"
        return try {
            val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo).coerceIn(1L, 1_000_000L)
            val versionName = (packageInfo.versionName ?: "1.0").take(32)
            val email = (currentUser.email ?: "").trim().take(160)
            val displayName = (currentUser.displayName ?: email.substringBefore("@").ifBlank { "MiniTV User" })
                .trim()
                .take(100)
            val deviceId = resolveDeviceId()
            val deviceModel = resolvePhoneName()
            val androidVersion = (Build.VERSION.RELEASE ?: "Unknown").take(32)

            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "deviceId" to deviceId,
                    "deviceModel" to deviceModel,
                    "androidVersion" to androidVersion,
                    "appVersionCode" to versionCode,
                    "appVersionName" to versionName,
                    "planStatus" to "free",
                    "planName" to "1 Month Premium",
                    "planPriceInr" to 100L,
                    "utrReference" to "",
                    "favoriteChannels" to emptyList<String>(),
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "email" to email,
                    "displayName" to displayName,
                    "deviceId" to deviceId,
                    "deviceModel" to deviceModel,
                    "androidVersion" to androidVersion,
                    "appVersionCode" to versionCode,
                    "appVersionName" to versionName,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserFavorites(favoriteKeys: List<String>): Result<Unit> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
        val uid = currentUser.uid.trim()
        if (uid.isEmpty()) {
            return Result.failure(IllegalStateException("Invalid signed-in account."))
        }
        val path = "users/$uid"
        val sanitized = favoriteKeys
            .map { it.trim().lowercase(Locale.US).take(100) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(500)
        val payload = mapOf(
            "favoriteChannels" to sanitized,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            val docRef = db.collection("users").document(uid)
            try {
                docRef.update(payload).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    registerOrSyncUser().getOrThrow()
                    docRef.update(payload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserSubscription(userId: String): Flow<UserSubscription?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing to observe another user's profile." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserSubscription::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAppSettings(): Flow<AppSettings> = flow {
        val uid = requireUserId()
        val path = "settings/app_config"
        emitAll(
            db.collection("settings").document("app_config")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AppSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: AppSettings()
                    } else {
                        AppSettings()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeEnabledPlaylists(): Flow<List<Playlist>> = flow {
        val uid = requireUserId()
        val path = "playlists"
        emitAll(
            db.collection("playlists")
                .whereEqualTo("enabled", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Playlist::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEnabledCustomChannels(): Flow<List<CustomPinnedChannel>> = flow {
        val uid = requireUserId()
        val path = "custom_channels"
        emitAll(
            db.collection("custom_channels")
                .whereEqualTo("enabled", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomPinnedChannel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }


    fun observeActiveBlock(userId: String, deviceId: String): Flow<BlockedDevice?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing to observe another user's ban record." }
        val uidDocPath = "blocked_devices/$uid"
        val uidFlow = db.collection("blocked_devices").document(uid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        BlockedDevice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.GET, uidDocPath)
                }
                emit(null)
            }

        val devDocPath = "blocked_devices/$deviceId"
        val devFlow = db.collection("blocked_devices").document(deviceId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        BlockedDevice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.GET, devDocPath)
                }
                emit(null)
            }

        emitAll(
            combine(uidFlow, devFlow) { uidBan, devBan ->
                when {
                    uidBan != null && uidBan.isCurrentlyBlocked() -> uidBan
                    devBan != null && devBan.isCurrentlyBlocked() -> devBan
                    else -> null
                }
            }
        )
    }
}
