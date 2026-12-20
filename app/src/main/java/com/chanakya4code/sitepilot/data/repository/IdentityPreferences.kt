package com.chanakya4code.sitepilot.data.repository

import android.content.Context
import androidx.core.content.edit
import com.chanakya4code.sitepilot.data.model.EndpointIdentity
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class IdentityPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val deviceId: String = prefs.getString(KEY_DEVICE_ID, null)
        ?: UUID.randomUUID().toString().replace("-", "").take(8).uppercase().also { id ->
            prefs.edit { putString(KEY_DEVICE_ID, id) }
        }

    private val _activeProfileId = MutableStateFlow(
        prefs.getString(KEY_ACTIVE_PROFILE_ID, null)?.takeIf { it.isNotBlank() }
    )
    val activeProfileId: StateFlow<String?> = _activeProfileId.asStateFlow()

    private val _inspectorName = MutableStateFlow(
        prefs.getString(KEY_INSPECTOR_NAME, null)
            ?.takeIf { it.isNotBlank() }
            ?: "Inspector-${deviceId.take(4)}"
    )
    val inspectorName: StateFlow<String> = _inspectorName.asStateFlow()

    private val _activeRole = MutableStateFlow(
        UserRole.fromRaw(prefs.getString(KEY_ACTIVE_ROLE, UserRole.INSPECTOR.name))
    )
    val activeRole: StateFlow<UserRole> = _activeRole.asStateFlow()

    private val _activeSiteCode = MutableStateFlow(
        normalizeSiteCode(prefs.getString(KEY_ACTIVE_SITE_CODE, "").orEmpty())
    )
    val activeSiteCode: StateFlow<String> = _activeSiteCode.asStateFlow()

    private val _appLanguage = MutableStateFlow(
        AppLanguage.fromCode(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.ENGLISH.code))
    )
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    fun setAppLanguage(language: AppLanguage) {
        prefs.edit { putString(KEY_APP_LANGUAGE, language.code) }
        _appLanguage.value = language
    }

    fun setActiveProfileSnapshot(
        profileId: String?,
        displayName: String,
        role: UserRole,
        siteCode: String
    ) {
        val cleanedName = sanitizeName(displayName, deviceId)
        val cleanedSite = normalizeSiteCode(siteCode)
        prefs.edit {
            putString(KEY_ACTIVE_PROFILE_ID, profileId)
            putString(KEY_INSPECTOR_NAME, cleanedName)
            putString(KEY_ACTIVE_ROLE, role.name)
            putString(KEY_ACTIVE_SITE_CODE, cleanedSite)
        }
        _activeProfileId.value = profileId
        _inspectorName.value = cleanedName
        _activeRole.value = role
        _activeSiteCode.value = cleanedSite
    }

    fun setInspectorName(rawName: String) {
        val cleaned = sanitizeName(rawName, deviceId)
        prefs.edit { putString(KEY_INSPECTOR_NAME, cleaned) }
        _inspectorName.value = cleaned
    }

    fun endpointDisplayName(): String =
        encodeEndpointName(
            displayName = _inspectorName.value,
            deviceId = deviceId,
            siteCode = _activeSiteCode.value,
            role = _activeRole.value.name
        )

    companion object {
        private const val PREFS_NAME = "sitepilot_identity"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_INSPECTOR_NAME = "inspector_name"
        private const val KEY_ACTIVE_ROLE = "active_role"
        private const val KEY_ACTIVE_SITE_CODE = "active_site_code"
        private const val KEY_APP_LANGUAGE = "app_language"

        private val SITE_ALLOWED_REGEX = Regex("[^A-Z0-9_-]")

        fun sanitizeName(raw: String, fallbackDeviceId: String): String =
            raw.replace("|", " ").trim().take(28)
                .ifBlank { "Inspector-${fallbackDeviceId.take(4)}" }

        fun normalizeSiteCode(raw: String): String =
            raw.trim()
                .uppercase()
                .replace(" ", "-")
                .replace(SITE_ALLOWED_REGEX, "")
                .take(16)

        fun sitesMatch(localSiteCode: String, remoteSiteCode: String): Boolean =
            normalizeSiteCode(localSiteCode) == normalizeSiteCode(remoteSiteCode)

        fun encodeEndpointName(
            displayName: String,
            deviceId: String,
            siteCode: String,
            role: String
        ): String {
            val safeName = displayName.replace("|", " ").trim().take(28).ifBlank { "Peer" }
            val safeSite = normalizeSiteCode(siteCode)
            val safeRole = UserRole.fromRaw(role).shortCode
            return "$safeName|$deviceId|$safeSite|$safeRole"
        }

        /**
         * Parses both legacy v1 ("Name|DeviceId") and v2 ("Name|DeviceId|SiteCode|RoleCode")
         * endpoint strings cleanly.
         */
        fun parseEndpointIdentity(endpointName: String): EndpointIdentity {
            val parts = endpointName.split('|')
            val lastIsRole = parts.size >= 4 && UserRole.entries.any {
                it.shortCode.equals(parts.last().trim(), ignoreCase = true) ||
                    it.name.equals(parts.last().trim(), ignoreCase = true)
            }
            if (lastIsRole) {
                val roleRaw = parts.last()
                val siteRaw = parts[parts.size - 2]
                val deviceRaw = parts[parts.size - 3]
                val nameRaw = parts.dropLast(3).joinToString("|")
                return EndpointIdentity(
                    displayName = nameRaw.ifBlank { "Peer" },
                    deviceId = deviceRaw.ifBlank { "UNKNOWN" },
                    siteCode = normalizeSiteCode(siteRaw),
                    role = UserRole.fromRaw(roleRaw).name
                )
            }
            val separator = endpointName.lastIndexOf('|')
            if (separator <= 0 || separator >= endpointName.lastIndex) {
                return EndpointIdentity(
                    displayName = endpointName.ifBlank { "Peer" },
                    deviceId = "UNKNOWN",
                    siteCode = "",
                    role = UserRole.INSPECTOR.name
                )
            }
            return EndpointIdentity(
                displayName = endpointName.substring(0, separator).ifBlank { "Peer" },
                deviceId = endpointName.substring(separator + 1).ifBlank { "UNKNOWN" },
                siteCode = "",
                role = UserRole.INSPECTOR.name
            )
        }

        fun parseEndpointName(endpointName: String): Pair<String, String> {
            val parsed = parseEndpointIdentity(endpointName)
            return parsed.displayName to parsed.deviceId
        }
    }
}
