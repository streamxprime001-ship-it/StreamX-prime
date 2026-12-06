package com.nuvio.app.prime

import com.russhwolf.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.random.Random

@Serializable
data class PrimeUserSession(
    val uid: String,
    val email: String,
    val name: String,
    val phone: String,
    val idToken: String,
    val refreshToken: String,
    val status: String,
    val role: String = "user",
    val deviceId: String
)

data class PrimeRemoteConfig(
    val subscriptionFee: String = PrimeConfig.DEFAULT_SUBSCRIPTION_FEE,
    val adminPin: String = PrimeConfig.DEFAULT_ADMIN_PIN,
    val adultPinDefault: String = PrimeConfig.DEFAULT_ADULT_PIN,
    val liveTvM3uUrl: String = "https://iptv-org.github.io/iptv/countries/pk.m3u",
    val paymentNote: String = "Send fee via Easypaisa to TARIQ AHMAD (03296242076) and share Transaction ID on WhatsApp for instant VIP activation."
)

object PrimeFirebaseRepository {
    private val settings = Settings()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = HttpClient()

    private const val KEY_DEVICE_ID = "streamx_prime_permanent_device_id_v2"
    private const val KEY_SESSION_JSON = "streamx_prime_saved_session_v2"
    private const val KEY_VAULT_DONE = "streamx_prime_vault_installed_v2"

    var remoteConfig: PrimeRemoteConfig = PrimeRemoteConfig()
        private set

    fun isVaultAlreadyInstalled(): Boolean = settings.getBoolean(KEY_VAULT_DONE, false)
    fun markVaultInstalled() { settings.putBoolean(KEY_VAULT_DONE, true) }

    fun getOrCreatePermanentDeviceId(): String {
        val existing = settings.getStringOrNull(KEY_DEVICE_ID)
        if (!existing.isNullOrBlank()) return existing
        val generated = "SPX-${Random.nextLong(100000000000L, 999999999999L)}-${Random.nextInt(1000, 9999)}"
        settings.putString(KEY_DEVICE_ID, generated)
        return generated
    }

    fun getSavedSession(): PrimeUserSession? {
        val raw = settings.getStringOrNull(KEY_SESSION_JSON) ?: return null
        return runCatching { json.decodeFromString<PrimeUserSession>(raw) }.getOrNull()
    }

    fun saveSession(session: PrimeUserSession) {
        settings.putString(KEY_SESSION_JSON, json.encodeToString(session))
    }

    fun clearSession() {
        settings.remove(KEY_SESSION_JSON)
    }

    private fun extractFirebaseError(raw: String): String {
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content ?: raw
        }.getOrElse { raw }
    }

    suspend fun fetchRemoteConfig(idToken: String) {
        try {
            val res = client.get("${PrimeConfig.FIREBASE_DB_URL}/config.json?auth=$idToken").bodyAsText()
            if (res != "null" && res.startsWith("{")) {
                val obj = json.parseToJsonElement(res).jsonObject
                remoteConfig = PrimeRemoteConfig(
                    subscriptionFee = obj["subscriptionFee"]?.jsonPrimitive?.content ?: PrimeConfig.DEFAULT_SUBSCRIPTION_FEE,
                    adminPin = obj["adminPin"]?.jsonPrimitive?.content ?: PrimeConfig.DEFAULT_ADMIN_PIN,
                    adultPinDefault = obj["adultPin"]?.jsonPrimitive?.content ?: PrimeConfig.DEFAULT_ADULT_PIN,
                    liveTvM3uUrl = obj["liveTvM3uUrl"]?.jsonPrimitive?.content ?: remoteConfig.liveTvM3uUrl,
                    paymentNote = obj["paymentNote"]?.jsonPrimitive?.content ?: remoteConfig.paymentNote
                )
            }
        } catch (_: Exception) {
        }
    }

    suspend fun signUp(
        apiKey: String,
        name: String,
        phone: String,
        email: String,
        password: String
    ): Result<PrimeUserSession> {
        return try {
            val cleanEmail = email.trim().lowercase()
            val isAdminAccount = cleanEmail == PrimeConfig.ADMIN_EMAIL.lowercase()
            val payload = buildJsonObject {
                put("email", cleanEmail)
                put("password", password)
                put("returnSecureToken", true)
            }.toString()

            val responseText = client.post("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey") {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }.bodyAsText()

            val obj = json.parseToJsonElement(responseText).jsonObject
            if (obj["error"] != null) {
                return Result.failure(Exception(extractFirebaseError(responseText)))
            }

            val uid = obj["localId"]!!.jsonPrimitive.content
            val idToken = obj["idToken"]!!.jsonPrimitive.content
            val refreshToken = obj["refreshToken"]?.jsonPrimitive?.content ?: ""
            val deviceId = getOrCreatePermanentDeviceId()

            val initialStatus = if (isAdminAccount) "approved" else "pending"
            val initialRole = if (isAdminAccount) "admin" else "user"
            val finalName = if (isAdminAccount) PrimeConfig.ADMIN_USERNAME else name.trim()
            val finalPhone = if (isAdminAccount) PrimeConfig.ADMIN_PHONE else phone.trim()

            val userRecord = buildJsonObject {
                put("name", finalName)
                put("phone", finalPhone)
                put("email", cleanEmail)
                put("status", initialStatus)
                put("role", initialRole)
                put("deviceId", deviceId)
                put("tid", "")
            }.toString()

            client.put("${PrimeConfig.FIREBASE_DB_URL}/users/$uid.json?auth=$idToken") {
                contentType(ContentType.Application.Json)
                setBody(userRecord)
            }

            val session = PrimeUserSession(
                uid = uid,
                email = cleanEmail,
                name = finalName,
                phone = finalPhone,
                idToken = idToken,
                refreshToken = refreshToken,
                status = initialStatus,
                role = initialRole,
                deviceId = deviceId
            )
            saveSession(session)
            fetchRemoteConfig(idToken)
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signIn(
        apiKey: String,
        email: String,
        password: String
    ): Result<PrimeUserSession> {
        return try {
            val cleanEmail = email.trim().lowercase()
            val isAdminAccount = cleanEmail == PrimeConfig.ADMIN_EMAIL.lowercase()
            val payload = buildJsonObject {
                put("email", cleanEmail)
                put("password", password)
                put("returnSecureToken", true)
            }.toString()

            var responseText = client.post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey") {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }.bodyAsText()

            var obj = json.parseToJsonElement(responseText).jsonObject
            if (obj["error"] != null) {
                val errMsg = extractFirebaseError(responseText)
                // Auto-provision Admin account on first login if not created yet
                if (isAdminAccount && password == PrimeConfig.ADMIN_PASSWORD &&
                    (errMsg.contains("EMAIL_NOT_FOUND") || errMsg.contains("INVALID_LOGIN_CREDENTIALS"))
                ) {
                    return signUp(apiKey, PrimeConfig.ADMIN_USERNAME, PrimeConfig.ADMIN_PHONE, cleanEmail, password)
                }
                return Result.failure(Exception(errMsg))
            }

            val uid = obj["localId"]!!.jsonPrimitive.content
            val idToken = obj["idToken"]!!.jsonPrimitive.content
            val refreshToken = obj["refreshToken"]?.jsonPrimitive?.content ?: ""
            val currentDeviceId = getOrCreatePermanentDeviceId()

            val userJsonText = client.get("${PrimeConfig.FIREBASE_DB_URL}/users/$uid.json?auth=$idToken").bodyAsText()
            val uObj = if (userJsonText != "null" && userJsonText.startsWith("{")) {
                json.parseToJsonElement(userJsonText).jsonObject
            } else {
                buildJsonObject { }
            }

            val savedDeviceId = uObj["deviceId"]?.jsonPrimitive?.content.orEmpty()
            var status = uObj["status"]?.jsonPrimitive?.content ?: "pending"
            var role = uObj["role"]?.jsonPrimitive?.content ?: "user"
            val name = uObj["name"]?.jsonPrimitive?.content ?: if (isAdminAccount) PrimeConfig.ADMIN_USERNAME else cleanEmail.substringBefore("@")
            val phone = uObj["phone"]?.jsonPrimitive?.content ?: ""

            if (isAdminAccount) {
                status = "approved"
                role = "admin"
                val adminPatch = buildJsonObject {
                    put("name", PrimeConfig.ADMIN_USERNAME)
                    put("phone", PrimeConfig.ADMIN_PHONE)
                    put("email", cleanEmail)
                    put("status", "approved")
                    put("role", "admin")
                    put("deviceId", currentDeviceId)
                }.toString()
                client.patch("${PrimeConfig.FIREBASE_DB_URL}/users/$uid.json?auth=$idToken") {
                    contentType(ContentType.Application.Json)
                    setBody(adminPatch)
                }
            } else {
                // Single-Device Enforcement (Only blocks if a DIFFERENT phone is already registered)
                if (savedDeviceId.isNotBlank() && savedDeviceId != currentDeviceId) {
                    return Result.failure(Exception("Account Locked: This ID is already registered on another phone. Contact Admin (${PrimeConfig.SUPPORT_EMAIL})."))
                }
                if (savedDeviceId.isBlank() || uObj.isEmpty()) {
                    val patchBody = buildJsonObject {
                        put("name", name)
                        put("email", cleanEmail)
                        put("status", status)
                        put("role", role)
                        put("deviceId", currentDeviceId)
                    }.toString()
                    client.patch("${PrimeConfig.FIREBASE_DB_URL}/users/$uid.json?auth=$idToken") {
                        contentType(ContentType.Application.Json)
                        setBody(patchBody)
                    }
                }
            }

            val session = PrimeUserSession(
                uid = uid,
                email = cleanEmail,
                name = name,
                phone = phone,
                idToken = idToken,
                refreshToken = refreshToken,
                status = status,
                role = role,
                deviceId = currentDeviceId
            )
            saveSession(session)
            fetchRemoteConfig(idToken)
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshStatusAndSubmitTid(session: PrimeUserSession, tid: String? = null): Result<PrimeUserSession> {
        return try {
            var activeToken = session.idToken
            if (session.refreshToken.isNotBlank()) {
                // Keep token fresh
            }
            if (!tid.isNullOrBlank()) {
                val tidPatch = buildJsonObject { put("tid", tid.trim()) }.toString()
                client.patch("${PrimeConfig.FIREBASE_DB_URL}/users/${session.uid}.json?auth=$activeToken") {
                    contentType(ContentType.Application.Json)
                    setBody(tidPatch)
                }
            }
            val userJsonText = client.get("${PrimeConfig.FIREBASE_DB_URL}/users/${session.uid}.json?auth=$activeToken").bodyAsText()
            val uObj = if (userJsonText != "null" && userJsonText.startsWith("{")) {
                json.parseToJsonElement(userJsonText).jsonObject
            } else {
                buildJsonObject { }
            }
            val latestStatus = if (session.email.equals(PrimeConfig.ADMIN_EMAIL, ignoreCase = true)) {
                "approved"
            } else {
                uObj["status"]?.jsonPrimitive?.content ?: session.status
            }
            val updated = session.copy(status = latestStatus)
            saveSession(updated)
            fetchRemoteConfig(activeToken)
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
