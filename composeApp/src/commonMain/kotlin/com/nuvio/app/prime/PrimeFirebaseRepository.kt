package com.nuvio.app.prime

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.random.Random

data class PrimeUserSession(
    val uid: String,
    val idToken: String,
    val name: String,
    val email: String,
    val phone: String,
    val status: String,
    val deviceId: String,
    val plan: String = "Monthly VIP",
    val tid: String = ""
)

data class PrimePaymentInfo(
    val accountName: String = PrimeConfig.ACCOUNT_TITLE,
    val methodTitle: String = PrimeConfig.PAYMENT_METHOD,
    val accountNumber: String = PrimeConfig.EASYPAISA_NUMBER,
    val whatsappDisplay: String = PrimeConfig.WHATSAPP_DISPLAY,
    val whatsappIntl: String = PrimeConfig.WHATSAPP_INTL,
    val monthlyFee: String = "Rs. 300 / Month",
    val note: String = "Send Easypaisa payment, enter TID below, and send screenshot on WhatsApp."
)

data class PrimeRemoteConfig(
    val adminPin: String = PrimeConfig.DEFAULT_ADMIN_PIN,
    val preferredLanguage: String = PrimeConfig.DEFAULT_PREFERRED_LANG,
    val liveTvM3uUrl: String = "",
    val adultPinDefault: String = "1818",
    val autoSubtitles: Boolean = true
)

object PrimeFirebaseRepository {
    private val client = HttpClient()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    var currentSession: PrimeUserSession? = null
    var paymentInfo: PrimePaymentInfo = PrimePaymentInfo()
    var remoteConfig: PrimeRemoteConfig = PrimeRemoteConfig()
    private var localDeviceFingerprint: String = ""

    fun getOrCreateDeviceId(seed: String): String {
        if (localDeviceFingerprint.isBlank()) {
            val clean = seed.filter { it.isLetterOrDigit() }.lowercase()
            val rand = Random.nextInt(100000, 999999)
            localDeviceFingerprint = "sxp_${clean.take(12)}_$rand"
        }
        return localDeviceFingerprint
    }

    suspend fun signUp(
        name: String,
        email: String,
        phone: String,
        password: String
    ): Result<PrimeUserSession> {
        return try {
            val cleanEmail = email.trim()
            val url = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${PrimeConfig.FIREBASE_API_KEY}"
            val payload = buildJsonObject {
                put("email", cleanEmail)
                put("password", password)
                put("returnSecureToken", true)
            }.toString()

            val responseText = client.post(url) {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }.bodyAsText()

            val obj = json.parseToJsonElement(responseText).jsonObject
            val errorMsg = obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
            if (!errorMsg.isNullOrBlank()) {
                return Result.failure(Exception(formatAuthError(errorMsg)))
            }

            val uid = obj["localId"]?.jsonPrimitive?.content ?: return Result.failure(Exception("Missing UID"))
            val idToken = obj["idToken"]?.jsonPrimitive?.content ?: return Result.failure(Exception("Missing Token"))
            val deviceId = getOrCreateDeviceId(cleanEmail)

            val userJson = buildJsonObject {
                put("name", name.trim())
                put("email", cleanEmail)
                put("phone", phone.trim())
                put("status", "pending")
                put("deviceId", deviceId)
                put("plan", "Monthly VIP")
                put("tid", "")
            }.toString()

            client.put("${PrimeConfig.FIREBASE_DB_URL}/users/$uid.json?auth=$idToken") {
                contentType(ContentType.Application.Json)
                setBody(userJson)
            }

            val session = PrimeUserSession(
                uid = uid,
                idToken = idToken,
                name = name.trim(),
                email = cleanEmail,
                phone = phone.trim(),
                status = "pending",
                deviceId = deviceId
            )
            currentSession = session
            loadRemoteConfigs(idToken)
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Sign up failed. Check internet connection."))
        }
    }

    suspend fun signIn(
        email: String,
        password: String
    ): Result<PrimeUserSession> {
        return try {
            val cleanEmail = email.trim()
            val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${PrimeConfig.FIREBASE_API_KEY}"
            val payload = buildJsonObject {
                put("email", cleanEmail)
                put("password", password)
                put("returnSecureToken", true)
            }.toString()

            val responseText = client.post(url) {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }.bodyAsText()

            val obj = json.parseToJsonElement(responseText).jsonObject
            val errorMsg = obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
            if (!errorMsg.isNullOrBlank()) {
                return Result.failure(Exception(formatAuthError(errorMsg)))
            }

            val uid = obj["localId"]?.jsonPrimitive?.content ?: return Result.failure(Exception("Missing UID"))
            val idToken = obj["idToken"]?.jsonPrimitive?.content ?: return Result.failure(Exception("Missing Token"))

            val userRes = client.get("${PrimeConfig.FIREBASE_DB_URL}/users/$uid.json?auth=$idToken").bodyAsText()
            val userObj: JsonObject = if (userRes == "null" || userRes.isBlank()) {
                buildJsonObject {}
            } else {
                json.parseToJsonElement(userRes).jsonObject
            }

            val currentDevice = getOrCreateDeviceId(cleanEmail)
            val savedDevice = userObj["deviceId"]?.jsonPrimitive?.content.orEmpty()

            if (savedDevice.isNotBlank() && savedDevice != currentDevice) {
                return Result.failure(
                    Exception("Single-Device Lock: This ID is registered on another device. Contact ${PrimeConfig.SUPPORT_EMAIL}")
                )
            }

            if (savedDevice.isBlank()) {
                client.patch("${PrimeConfig.FIREBASE_DB_URL}/users/$uid.json?auth=$idToken") {
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject { put("deviceId", currentDevice) }.toString())
                }
            }

            val session = PrimeUserSession(
                uid = uid,
                idToken = idToken,
                name = userObj["name"]?.jsonPrimitive?.content ?: cleanEmail.substringBefore("@"),
                email = cleanEmail,
                phone = userObj["phone"]?.jsonPrimitive?.content.orEmpty(),
                status = userObj["status"]?.jsonPrimitive?.content ?: "pending",
                deviceId = currentDevice,
                plan = userObj["plan"]?.jsonPrimitive?.content ?: "Monthly VIP",
                tid = userObj["tid"]?.jsonPrimitive?.content.orEmpty()
            )
            currentSession = session
            loadRemoteConfigs(idToken)
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Login failed. Check internet connection."))
        }
    }

    suspend fun refreshSession(session: PrimeUserSession): Result<PrimeUserSession> {
        return try {
            val userRes = client.get("${PrimeConfig.FIREBASE_DB_URL}/users/${session.uid}.json?auth=${session.idToken}").bodyAsText()
            val userObj = json.parseToJsonElement(userRes).jsonObject
            val updated = session.copy(
                status = userObj["status"]?.jsonPrimitive?.content ?: session.status,
                plan = userObj["plan"]?.jsonPrimitive?.content ?: session.plan,
                tid = userObj["tid"]?.jsonPrimitive?.content ?: session.tid
            )
            currentSession = updated
            loadRemoteConfigs(session.idToken)
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(Exception("Could not refresh status: ${e.message}"))
        }
    }

    suspend fun submitTid(session: PrimeUserSession, tid: String): Result<PrimeUserSession> {
        return try {
            val cleanTid = tid.trim()
            val patchBody = buildJsonObject {
                put("tid", cleanTid)
                put("status", "pending")
            }.toString()
            client.patch("${PrimeConfig.FIREBASE_DB_URL}/users/${session.uid}.json?auth=${session.idToken}") {
                contentType(ContentType.Application.Json)
                setBody(patchBody)
            }
            val updated = session.copy(tid = cleanTid, status = "pending")
            currentSession = updated
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(Exception("Failed to submit TID: ${e.message}"))
        }
    }

    suspend fun loadRemoteConfigs(idToken: String) {
        try {
            val payRes = client.get("${PrimeConfig.FIREBASE_DB_URL}/config/payment.json?auth=$idToken").bodyAsText()
            if (payRes != "null" && payRes.startsWith("{")) {
                val pObj = json.parseToJsonElement(payRes).jsonObject
                paymentInfo = PrimePaymentInfo(
                    accountName = pObj["accountName"]?.jsonPrimitive?.content ?: paymentInfo.accountName,
                    methodTitle = pObj["methodTitle"]?.jsonPrimitive?.content ?: paymentInfo.methodTitle,
                    accountNumber = pObj["accountNumber"]?.jsonPrimitive?.content ?: paymentInfo.accountNumber,
                    whatsappDisplay = pObj["whatsappDisplay"]?.jsonPrimitive?.content ?: paymentInfo.whatsappDisplay,
                    whatsappIntl = pObj["whatsappIntl"]?.jsonPrimitive?.content ?: paymentInfo.whatsappIntl,
                    monthlyFee = pObj["monthlyFee"]?.jsonPrimitive?.content ?: paymentInfo.monthlyFee,
                    note = pObj["note"]?.jsonPrimitive?.content ?: paymentInfo.note
                )
            }
            val engRes = client.get("${PrimeConfig.FIREBASE_DB_URL}/config/engine.json?auth=$idToken").bodyAsText()
            if (engRes != "null" && engRes.startsWith("{")) {
                val eObj = json.parseToJsonElement(engRes).jsonObject
                remoteConfig = PrimeRemoteConfig(
                    adminPin = eObj["adminPin"]?.jsonPrimitive?.content ?: PrimeConfig.DEFAULT_ADMIN_PIN,
                    preferredLanguage = eObj["preferredLanguage"]?.jsonPrimitive?.content ?: PrimeConfig.DEFAULT_PREFERRED_LANG,
                    liveTvM3uUrl = eObj["liveTvM3uUrl"]?.jsonPrimitive?.content.orEmpty(),
                    adultPinDefault = eObj["adultPinDefault"]?.jsonPrimitive?.content ?: "1818",
                    autoSubtitles = eObj["autoSubtitles"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: true
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun formatAuthError(code: String): String {
        return when {
            code.contains("EMAIL_EXISTS") -> "This email is already registered. Please Sign In."
            code.contains("INVALID_LOGIN_CREDENTIALS") || code.contains("INVALID_PASSWORD") || code.contains("EMAIL_NOT_FOUND") ->
                "Incorrect email or password."
            code.contains("WEAK_PASSWORD") -> "Password must be at least 6 characters."
            code.contains("INVALID_EMAIL") -> "Please enter a valid email address."
            else -> code
        }
    }
}
