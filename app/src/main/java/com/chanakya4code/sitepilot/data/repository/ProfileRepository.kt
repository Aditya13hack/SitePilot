package com.chanakya4code.sitepilot.data.repository

import com.chanakya4code.sitepilot.data.local.UserProfileDao
import com.chanakya4code.sitepilot.data.local.UserProfileEntity
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.security.PinHasher
import com.chanakya4code.sitepilot.security.ProfileCryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed class ProfileActionResult<out T> {
    data class Success<T>(val value: T) : ProfileActionResult<T>()
    data class Error(val message: String) : ProfileActionResult<Nothing>()
}

/**
 * Manages multiple offline user accounts on a single shared phone.
 * Each profile owns its own Android Keystore ECDSA P-256 signing key and optional
 * PBKDF2-hashed 4-6 digit local PIN.
 */
class ProfileRepository(
    private val profileDao: UserProfileDao,
    private val identityPreferences: IdentityPreferences,
    private val cryptoManager: ProfileCryptoManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _profiles = MutableStateFlow<List<UserProfileEntity>>(emptyList())
    val profiles: StateFlow<List<UserProfileEntity>> = _profiles.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _activeProfile = MutableStateFlow<UserProfileEntity?>(null)
    val activeProfile: StateFlow<UserProfileEntity?> = _activeProfile.asStateFlow()

    private val failedAttempts = ConcurrentHashMap<String, Int>()
    private val lockedUntilMs = ConcurrentHashMap<String, Long>()

    @Volatile
    private var onIdentityChangedListener: (() -> Unit)? = null

    fun setOnIdentityChangedListener(listener: (() -> Unit)?) {
        onIdentityChangedListener = listener
    }

    init {
        scope.launch {
            combine(
                profileDao.observeAll(),
                identityPreferences.activeProfileId
            ) { all, activeId ->
                all to activeId
            }.collect { (all, activeId) ->
                _profiles.value = all
                val matched = all.firstOrNull { it.profileId == activeId }
                _activeProfile.value = matched
                if (matched != null) {
                    identityPreferences.setActiveProfileSnapshot(
                        profileId = matched.profileId,
                        displayName = matched.displayName,
                        role = UserRole.fromRaw(matched.role),
                        siteCode = matched.siteCode
                    )
                }
                _loaded.value = true
            }
        }
    }

    suspend fun getActiveProfileOrNull(): UserProfileEntity? = withContext(Dispatchers.IO) {
        val currentId = identityPreferences.activeProfileId.value ?: return@withContext null
        profileDao.getById(currentId)
    }

    suspend fun createProfile(
        displayName: String,
        role: UserRole,
        tradeOrTeam: String,
        siteCode: String,
        pin: String,
        activateImmediately: Boolean = true
    ): ProfileActionResult<UserProfileEntity> = withContext(Dispatchers.Default) {
        val trimmedName = displayName.replace("|", " ").trim().take(28)
        if (trimmedName.length < 2) {
            return@withContext ProfileActionResult.Error("Enter a full name (at least 2 characters).")
        }
        val cleanedPin = pin.trim()
        if (cleanedPin.isNotEmpty() && !PinHasher.isValidPinFormat(cleanedPin)) {
            return@withContext ProfileActionResult.Error("PIN must be 4 to 6 digits, or leave blank.")
        }

        val profileId = UUID.randomUUID().toString()
        val keyMaterial = runCatching { cryptoManager.ensureKeyPair(profileId) }
            .getOrElse { err ->
                return@withContext ProfileActionResult.Error(
                    "Unable to generate Keystore key: ${err.message}"
                )
            }

        val hashedPin = if (cleanedPin.isNotEmpty()) {
            val chars = cleanedPin.toCharArray()
            try {
                PinHasher.hashPin(chars)
            } finally {
                chars.fill('\u0000')
            }
        } else {
            null
        }

        val now = System.currentTimeMillis()
        val entity = UserProfileEntity(
            profileId = profileId,
            displayName = trimmedName,
            role = role.name,
            tradeOrTeam = tradeOrTeam.trim().take(32),
            siteCode = IdentityPreferences.normalizeSiteCode(siteCode),
            badgeFingerprint = keyMaterial.badgeFingerprint,
            publicKeyBase64 = keyMaterial.publicKeyBase64,
            pinSaltBase64 = hashedPin?.saltBase64,
            pinHashBase64 = hashedPin?.hashBase64,
            createdAtEpochMs = now,
            lastActiveEpochMs = now
        )

        withContext(Dispatchers.IO) {
            profileDao.upsert(entity)
        }
        if (activateImmediately) {
            activateEntity(entity)
        }
        ProfileActionResult.Success(entity)
    }

    suspend fun updateProfile(
        profileId: String,
        displayName: String,
        role: UserRole,
        tradeOrTeam: String,
        siteCode: String,
        newPinOrNull: String?
    ): ProfileActionResult<UserProfileEntity> = withContext(Dispatchers.Default) {
        val existing = withContext(Dispatchers.IO) { profileDao.getById(profileId) }
            ?: return@withContext ProfileActionResult.Error("Profile not found.")
        val trimmedName = displayName.replace("|", " ").trim().take(28)
        if (trimmedName.length < 2) {
            return@withContext ProfileActionResult.Error("Name must be at least 2 characters.")
        }

        val (salt, hash) = if (newPinOrNull != null) {
            val trimmed = newPinOrNull.trim()
            if (trimmed.isEmpty()) {
                null to null
            } else {
                if (!PinHasher.isValidPinFormat(trimmed)) {
                    return@withContext ProfileActionResult.Error("PIN must be 4 to 6 digits.")
                }
                val chars = trimmed.toCharArray()
                val hashed = try {
                    PinHasher.hashPin(chars)
                } finally {
                    chars.fill('\u0000')
                }
                hashed.saltBase64 to hashed.hashBase64
            }
        } else {
            existing.pinSaltBase64 to existing.pinHashBase64
        }

        val updated = existing.copy(
            displayName = trimmedName,
            role = role.name,
            tradeOrTeam = tradeOrTeam.trim().take(32),
            siteCode = IdentityPreferences.normalizeSiteCode(siteCode),
            pinSaltBase64 = salt,
            pinHashBase64 = hash,
            lastActiveEpochMs = System.currentTimeMillis()
        )
        withContext(Dispatchers.IO) {
            profileDao.upsert(updated)
        }
        if (identityPreferences.activeProfileId.value == profileId) {
            activateEntity(updated)
        }
        ProfileActionResult.Success(updated)
    }

    suspend fun verifyProfilePin(
        profile: UserProfileEntity,
        enteredPin: String
    ): ProfileActionResult<Unit> = withContext(Dispatchers.Default) {
        if (!profile.hasPin) return@withContext ProfileActionResult.Success(Unit)

        val now = System.currentTimeMillis()
        val lockedUntil = lockedUntilMs[profile.profileId] ?: 0L
        if (now < lockedUntil) {
            val secs = ((lockedUntil - now) / 1_000L).coerceAtLeast(1L)
            return@withContext ProfileActionResult.Error("Too many attempts. Try again in ${secs}s.")
        }

        val chars = enteredPin.trim().toCharArray()
        val ok = try {
            PinHasher.verifyPin(chars, profile.pinSaltBase64, profile.pinHashBase64)
        } finally {
            chars.fill('\u0000')
        }

        if (ok) {
            failedAttempts.remove(profile.profileId)
            lockedUntilMs.remove(profile.profileId)
            ProfileActionResult.Success(Unit)
        } else {
            val attempts = (failedAttempts[profile.profileId] ?: 0) + 1
            if (attempts >= MAX_PIN_ATTEMPTS) {
                failedAttempts.remove(profile.profileId)
                lockedUntilMs[profile.profileId] = now + LOCKOUT_DURATION_MS
                ProfileActionResult.Error("PIN locked for 15 seconds after $MAX_PIN_ATTEMPTS wrong tries.")
            } else {
                failedAttempts[profile.profileId] = attempts
                val left = MAX_PIN_ATTEMPTS - attempts
                ProfileActionResult.Error("Incorrect PIN ($left ${if (left == 1) "try" else "tries"} left).")
            }
        }
    }

    suspend fun switchActiveProfile(
        targetProfileId: String,
        enteredPin: String?
    ): ProfileActionResult<UserProfileEntity> = withContext(Dispatchers.IO) {
        val target = profileDao.getById(targetProfileId)
            ?: return@withContext ProfileActionResult.Error("Profile not found.")
        if (target.hasPin) {
            when (val check = verifyProfilePin(target, enteredPin.orEmpty())) {
                is ProfileActionResult.Error -> return@withContext check
                is ProfileActionResult.Success -> Unit
            }
        }
        val now = System.currentTimeMillis()
        profileDao.touchLastActive(target.profileId, now)
        val refreshed = target.copy(lastActiveEpochMs = now)
        activateEntity(refreshed)
        ProfileActionResult.Success(refreshed)
    }

    suspend fun deleteProfile(profileId: String): ProfileActionResult<Unit> =
        withContext(Dispatchers.IO) {
            val all = profileDao.getAll()
            if (all.size <= 1) {
                return@withContext ProfileActionResult.Error("Keep at least one active profile on this device.")
            }
            if (all.none { it.profileId == profileId }) {
                return@withContext ProfileActionResult.Error("Profile not found.")
            }
            profileDao.deleteById(profileId)
            cryptoManager.deleteKeyPair(profileId)
            if (identityPreferences.activeProfileId.value == profileId) {
                val fallback = profileDao.getAll().firstOrNull()
                if (fallback != null) {
                    activateEntity(fallback)
                }
            }
            ProfileActionResult.Success(Unit)
        }

    private fun activateEntity(entity: UserProfileEntity) {
        val prevSite = identityPreferences.activeSiteCode.value
        val prevName = identityPreferences.inspectorName.value
        val prevRole = identityPreferences.activeRole.value
        identityPreferences.setActiveProfileSnapshot(
            profileId = entity.profileId,
            displayName = entity.displayName,
            role = UserRole.fromRaw(entity.role),
            siteCode = entity.siteCode
        )
        _activeProfile.value = entity
        if (prevSite != entity.siteCode || prevName != entity.displayName || prevRole.name != entity.role) {
            onIdentityChangedListener?.invoke()
        }
    }

    companion object {
        const val MAX_PIN_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 15_000L
    }
}
