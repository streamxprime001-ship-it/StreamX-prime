package com.nuvio.app.prime

import io.ktor.client.HttpClient
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class LiveChannelItem(
    val name: String,
    val category: String,
    val streamUrl: String,
    val badge: String = "HD"
)

data class PendingUserItem(
    val uid: String,
    val name: String,
    val email: String,
    val phone: String,
    val status: String,
    val tid: String
)

object PrimeEngineManager {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    // Ad-blocker & Anti-Cloudflare configured HTTP Client
    val cleanHttpClient = HttpClient {
        install(DefaultRequest) {
            header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
            header("Accept-Language", "hi-IN,hi;q=0.9,ur-PK;q=0.8,en-US;q=0.7")
            header("DNT", "1")
        }
    }

    val blockedAdHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "adsterra.com", "popads.net",
        "popcash.net", "propellerads.com", "exoclick.com", "juicyads.com",
        "trafficjunky.com", "admaven.com", "hilltopads.net", "monetag.com"
    )

    fun isAdUrlBlocked(url: String): Boolean {
        val lower = url.lowercase()
        return blockedAdHosts.any { lower.contains(it) }
    }

    // All 40+ Pre-configured Repositories from StreamX Vault (Persistently saved once approved)
    val builtInRepositories: List<Pair<String, String>> = listOf(
        "CNC Repo (All Language)" to "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json",
        "Phisher Repo" to "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json",
        "Megix Repo (Hindi & English)" to "https://raw.githubusercontent.com/SaurabhKaperwan/CSX/builds/CS.json",
        "Mega Repository (800+ Pack)" to "https://raw.githubusercontent.com/self-similarity/MegaRepo/builds/repo.json",
        "Cloudstream Providers" to "https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json",
        "Desi Extensions" to "https://raw.githubusercontent.com/Faisal0786/Desi/main/repo.json",
        "Indflix" to "https://raw.githubusercontent.com/dipender98/Indflix/main/repo.json",
        "BigBullApp" to "https://raw.githubusercontent.com/F0Rextasy/bigbullapp-cs/master/repo.json",
        "Cinephile" to "https://raw.githubusercontent.com/rockhero1234/cinephile/refs/heads/builds/repo.json",
        "Cartoony Repo" to "https://raw.githubusercontent.com/med1245/cartoonyrepo/builds/repo.json",
        "Raghav Repo" to "https://raw.githubusercontent.com/KSHITIJ8473/raghav/builds/repo.json",
        "AllForU" to "https://raw.githubusercontent.com/RVRBEAST76/allforu-repo/builds/repo.json",
        "FLUMMOX Repo" to "https://raw.githubusercontent.com/FlummoxGamer/FLUMMOX-Repo/builds/repo.json",
        "Eclipsia" to "https://cs.eclipsia.dpdns.org/repo.json",
        "PlavioHD" to "https://raw.githubusercontent.com/kotlinsyd/plaviohd/builds/repo.json",
        "AnimesFHD" to "https://raw.githubusercontent.com/animesfhd/cloudstream-extensions/main/builds/repo.json",
        "Aniyomi Compat" to "https://raw.githubusercontent.com/CranberrySoup/AniyomiCompatExtension/master/repo.json",
        "3rabi Live & Movies" to "https://raw.githubusercontent.com/Abodabodd/re-3arabi/refs/heads/main/repo.json"
    )

    // Hidden 18+ Repositories (Only unlocked via secret 18+ PIN)
    val adult18Repositories: List<Pair<String, String>> = listOf(
        "Cs-GizliKeyif 18+" to "https://raw.githubusercontent.com/Kraptor123/Cs-GizliKeyif/refs/heads/master/repo.json"
    )

    // Pre-loaded Live TV & Atlas Plus Channels (Plus live M3U from Firebase)
    val defaultLiveChannels: List<LiveChannelItem> = listOf(
        LiveChannelItem("ARY Digital HD", "Pakistani Dramas", "https://iptv-org.github.io/iptv/countries/pk.m3u", "LIVE"),
        LiveChannelItem("Geo Entertainment HD", "Pakistani Dramas", "https://iptv-org.github.io/iptv/countries/pk.m3u", "LIVE"),
        LiveChannelItem("Hum TV HD", "Pakistani Dramas", "https://iptv-org.github.io/iptv/countries/pk.m3u", "LIVE"),
        LiveChannelItem("Bol Entertainment", "Entertainment", "https://iptv-org.github.io/iptv/countries/pk.m3u", "HD"),
        LiveChannelItem("PTV Sports HD", "Live Sports", "https://iptv-org.github.io/iptv/categories/sports.m3u", "SPORTS"),
        LiveChannelItem("Madani Channel Urdu", "Islamic", "https://streaming.madanichannel.tv/static/streaming-urls/madani-channel-urdu.m3u8", "24/7"),
        LiveChannelItem("Atlas Plus Movies 24/7", "Atlas Plus", "https://iptv-org.github.io/iptv/languages/hin.m3u", "VIP"),
        LiveChannelItem("Hindi Cinema & Music", "Bollywood", "https://iptv-org.github.io/iptv/languages/hin.m3u", "HD")
    )

    var vaultSyncedThisSession: Boolean = false
    var loadedLiveChannels: List<LiveChannelItem> = defaultLiveChannels

    suspend fun syncLiveTvPlaylist(idToken: String) {
        try {
            val m3uUrl = PrimeFirebaseRepository.remoteConfig.liveTvM3uUrl
            if (m3uUrl.isBlank()) return
            val raw = cleanHttpClient.get(m3uUrl).bodyAsText()
            val parsed = parseM3uText(raw)
            if (parsed.isNotEmpty()) {
                loadedLiveChannels = parsed + defaultLiveChannels
            }
        } catch (_: Exception) {
        }
    }

    fun parseM3uText(m3u: String): List<LiveChannelItem> {
        val result = mutableListOf<LiveChannelItem>()
        val lines = m3u.lines()
        var currentTitle = ""
        var currentGroup = "Live TV"
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXTINF:")) {
                currentTitle = trimmed.substringAfterLast(",").trim().ifBlank { "Live Channel" }
                val grpMatch = Regex("""group-title="([^"]+)"""").find(trimmed)
                currentGroup = grpMatch?.groupValues?.getOrNull(1)?.ifBlank { "Live TV" } ?: "Live TV"
            } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                if (!isAdUrlBlocked(trimmed)) {
                    result.add(LiveChannelItem(name = currentTitle.ifBlank { "Channel ${result.size + 1}" }, category = currentGroup, streamUrl = trimmed))
                }
                currentTitle = ""
            }
        }
        return result.take(250)
    }

    suspend fun submitMovieRequest(session: PrimeUserSession, title: String, category: String, language: String): Result<Unit> {
        return try {
            val payload = buildJsonObject {
                put("userName", session.name)
                put("userEmail", session.email)
                put("title", title.trim())
                put("category", category)
                put("language", language)
                put("status", "requested")
            }.toString()
            cleanHttpClient.post("${PrimeConfig.FIREBASE_DB_URL}/requests.json?auth=${session.idToken}") {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllUsersForAdmin(idToken: String): List<PendingUserItem> {
        return try {
            val res = cleanHttpClient.get("${PrimeConfig.FIREBASE_DB_URL}/users.json?auth=$idToken").bodyAsText()
            if (res == "null" || !res.startsWith("{")) return emptyList()
            val root = json.parseToJsonElement(res).jsonObject
            root.entries.mapNotNull { (uid, el) ->
                runCatching {
                    val obj = el.jsonObject
                    PendingUserItem(
                        uid = uid,
                        name = obj["name"]?.jsonPrimitive?.content ?: "User",
                        email = obj["email"]?.jsonPrimitive?.content ?: "",
                        phone = obj["phone"]?.jsonPrimitive?.content ?: "",
                        status = obj["status"]?.jsonPrimitive?.content ?: "pending",
                        tid = obj["tid"]?.jsonPrimitive?.content ?: ""
                    )
                }.getOrNull()
            }.sortedBy { if (it.status == "pending") 0 else 1 }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun updateUserStatusByAdmin(idToken: String, targetUid: String, newStatus: String): Boolean {
        return try {
            cleanHttpClient.patch("${PrimeConfig.FIREBASE_DB_URL}/users/$targetUid.json?auth=$idToken") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("status", newStatus) }.toString())
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
