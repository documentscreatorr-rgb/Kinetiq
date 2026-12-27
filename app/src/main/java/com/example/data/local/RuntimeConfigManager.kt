package com.example.data.local

import android.content.Context
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File

data class RuntimeConfig(
    val youtubeApiKey: String = "",
    val googleServicesJson: String = ""
)

data class ParsedFirebaseConfig(
    val projectId: String,
    val projectNumber: String,
    val storageBucket: String,
    val applicationId: String,
    val apiKey: String,
    val webClientId: String,
    val matchedPackageName: String,
    val packageMatchesApp: Boolean
)

/**
 * Private on-device storage for user-supplied runtime keys (`YOUTUBE_API_KEY` and
 * optional `google-services.json` JSON/Base64). Stored under `noBackupFilesDir` so
 * values are excluded from Android cloud/auto backups and never logged.
 */
class RuntimeConfigManager private constructor(private val appContext: Context) {

    private val configFile: File
        get() = File(appContext.noBackupFilesDir, "kinetiq_runtime_config.json")

    private val _config = MutableStateFlow(loadFromDisk())
    val config: StateFlow<RuntimeConfig> = _config.asStateFlow()

    private fun loadFromDisk(): RuntimeConfig {
        return try {
            val file = configFile
            if (!file.exists()) return RuntimeConfig()
            val json = JSONObject(file.readText(Charsets.UTF_8))
            RuntimeConfig(
                youtubeApiKey = json.optString("youtubeApiKey", "").trim(),
                googleServicesJson = json.optString("googleServicesJson", "").trim()
            )
        } catch (_: Exception) {
            RuntimeConfig()
        }
    }

    fun saveConfig(youtubeApiKey: String, googleServicesJson: String): Result<Unit> {
        return runCatching {
            val cleanYt = youtubeApiKey.trim()
            val cleanGs = googleServicesJson.trim()
            if (cleanGs.isNotEmpty()) {
                parseGoogleServicesJson(cleanGs, appContext.packageName).getOrThrow()
            }
            val payload = JSONObject()
                .put("youtubeApiKey", cleanYt)
                .put("googleServicesJson", cleanGs)
            val tmp = File(configFile.parentFile, "kinetiq_runtime_config.tmp")
            tmp.writeText(payload.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(configFile)) {
                configFile.writeText(payload.toString(), Charsets.UTF_8)
                tmp.delete()
            }
            _config.value = RuntimeConfig(
                youtubeApiKey = cleanYt,
                googleServicesJson = cleanGs
            )
        }
    }

    fun clearYouTubeApiKey() {
        saveConfig(youtubeApiKey = "", googleServicesJson = _config.value.googleServicesJson)
    }

    fun clearGoogleServicesJson() {
        saveConfig(youtubeApiKey = _config.value.youtubeApiKey, googleServicesJson = "")
    }

    fun getParsedFirebaseConfig(): ParsedFirebaseConfig? {
        val raw = _config.value.googleServicesJson
        if (raw.isBlank()) return null
        return parseGoogleServicesJson(raw, appContext.packageName).getOrNull()
    }

    fun hasBundledFirebaseConfig(): Boolean {
        val appIdRes = appContext.resources.getIdentifier("google_app_id", "string", appContext.packageName)
        return appIdRes != 0 && runCatching { appContext.getString(appIdRes).isNotBlank() }.getOrDefault(false)
    }

    fun ensureFirebaseInitialized(): Boolean {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) return true

        // 1. Try default initialization from bundled google-services.json resources.
        val defaultApp = runCatching { FirebaseApp.initializeApp(appContext) }.getOrNull()
        if (defaultApp != null) return true

        // 2. Fallback: initialize dynamically from user-supplied google-services.json.
        val parsed = getParsedFirebaseConfig() ?: return false
        return runCatching {
            val optionsBuilder = FirebaseOptions.Builder()
                .setProjectId(parsed.projectId)
                .setApplicationId(parsed.applicationId)
                .setApiKey(parsed.apiKey)
            if (parsed.projectNumber.isNotBlank()) {
                optionsBuilder.setGcmSenderId(parsed.projectNumber)
            }
            if (parsed.storageBucket.isNotBlank()) {
                optionsBuilder.setStorageBucket(parsed.storageBucket)
            }
            FirebaseApp.initializeApp(appContext, optionsBuilder.build()) != null
        }.getOrDefault(false)
    }

    companion object {
        @Volatile
        private var instance: RuntimeConfigManager? = null

        fun getInstance(context: Context): RuntimeConfigManager {
            return instance ?: synchronized(this) {
                instance ?: RuntimeConfigManager(context.applicationContext).also { instance = it }
            }
        }

        fun currentYouTubeApiKey(): String = instance?.config?.value?.youtubeApiKey.orEmpty()

        fun currentWebClientId(context: Context): String? =
            getInstance(context).getParsedFirebaseConfig()?.webClientId?.takeIf { it.isNotBlank() }

        /**
         * Accepts either raw `google-services.json` text or a Base64-encoded version of it.
         */
        fun parseGoogleServicesJson(
            rawOrBase64: String,
            targetPackageName: String
        ): Result<ParsedFirebaseConfig> = runCatching {
            val trimmed = rawOrBase64.trim()
            require(trimmed.isNotEmpty()) { "google-services.json content is empty." }

            val jsonText = if (trimmed.startsWith("{")) {
                trimmed
            } else {
                val compact = trimmed.replace(Regex("\\s+"), "")
                val decoded = runCatching {
                    String(Base64.decode(compact, Base64.DEFAULT), Charsets.UTF_8)
                }.getOrElse {
                    throw IllegalArgumentException("Input is neither valid JSON nor valid Base64.")
                }
                require(decoded.trimStart().startsWith("{")) {
                    "Decoded Base64 content is not a valid google-services.json object."
                }
                decoded
            }

            val root = JSONObject(jsonText)
            val projectInfo = root.optJSONObject("project_info")
                ?: throw IllegalArgumentException("Missing \"project_info\" in google-services.json.")
            val projectId = projectInfo.optString("project_id", "").trim()
            val projectNumber = projectInfo.optString("project_number", "").trim()
            val storageBucket = projectInfo.optString("storage_bucket", "").trim()
            require(projectId.isNotEmpty()) { "Missing \"project_info.project_id\"." }

            val clients = root.optJSONArray("client")
                ?: throw IllegalArgumentException("Missing \"client\" array in google-services.json.")
            require(clients.length() > 0) { "\"client\" array is empty." }

            var selectedClient: JSONObject? = null
            var matchedPkg = ""
            var exactMatch = false
            for (i in 0 until clients.length()) {
                val candidate = clients.optJSONObject(i) ?: continue
                val pkg = candidate.optJSONObject("client_info")
                    ?.optJSONObject("android_client_info")
                    ?.optString("package_name", "")
                    .orEmpty()
                if (selectedClient == null) {
                    selectedClient = candidate
                    matchedPkg = pkg
                }
                if (pkg == targetPackageName) {
                    selectedClient = candidate
                    matchedPkg = pkg
                    exactMatch = true
                    break
                }
            }

            val client = selectedClient
                ?: throw IllegalArgumentException("No valid client entry found in google-services.json.")
            val applicationId = client.optJSONObject("client_info")
                ?.optString("mobilesdk_app_id", "")
                .orEmpty()
                .trim()
            require(applicationId.isNotEmpty()) { "Missing \"mobilesdk_app_id\" in client entry." }

            val apiKey = client.optJSONArray("api_key")
                ?.optJSONObject(0)
                ?.optString("current_key", "")
                .orEmpty()
                .trim()
            require(apiKey.isNotEmpty()) { "Missing \"api_key[0].current_key\" in client entry." }

            var webClientId = ""
            val oauthClients = client.optJSONArray("oauth_client")
            if (oauthClients != null) {
                for (i in 0 until oauthClients.length()) {
                    val oauth = oauthClients.optJSONObject(i) ?: continue
                    if (oauth.optInt("client_type") == 3) {
                        webClientId = oauth.optString("client_id", "").trim()
                        if (webClientId.isNotEmpty()) break
                    }
                }
            }
            if (webClientId.isEmpty()) {
                val otherClients = client.optJSONObject("services")
                    ?.optJSONObject("appinvite_service")
                    ?.optJSONArray("other_platform_oauth_client")
                if (otherClients != null) {
                    for (i in 0 until otherClients.length()) {
                        val oauth = otherClients.optJSONObject(i) ?: continue
                        if (oauth.optInt("client_type") == 3) {
                            webClientId = oauth.optString("client_id", "").trim()
                            if (webClientId.isNotEmpty()) break
                        }
                    }
                }
            }

            ParsedFirebaseConfig(
                projectId = projectId,
                projectNumber = projectNumber,
                storageBucket = storageBucket,
                applicationId = applicationId,
                apiKey = apiKey,
                webClientId = webClientId,
                matchedPackageName = matchedPkg,
                packageMatchesApp = exactMatch
            )
        }
    }
}
