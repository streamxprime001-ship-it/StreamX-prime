package com.nuvio.app.prime

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class PrimeUpdateInfo(
    val latestVersion: String,
    val apkUrl: String,
    val releaseNotes: String,
    val forceUpdate: Boolean = false
)

object PrimeAutoUpdater {
    const val CURRENT_APP_VERSION = "1.0.0"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun checkForUpdate(idToken: String): PrimeUpdateInfo? {
        // 1. Check Firebase Realtime DB (/config/update) first for instant control
        try {
            val fbRes = PrimeEngineManager.cleanHttpClient
                .get("${PrimeConfig.FIREBASE_DB_URL}/config/update.json?auth=$idToken")
                .bodyAsText()
            if (fbRes != "null" && fbRes.startsWith("{")) {
                val obj = json.parseToJsonElement(fbRes).jsonObject
                val ver = obj["latestVersion"]?.jsonPrimitive?.content.orEmpty().trim()
                val url = obj["apkUrl"]?.jsonPrimitive?.content.orEmpty().trim()
                val notes = obj["releaseNotes"]?.jsonPrimitive?.content
                    ?: "New StreamX Prime update with improved speed and latest sources."
                val force = obj["forceUpdate"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                if (ver.isNotBlank() && ver != CURRENT_APP_VERSION && url.startsWith("http")) {
                    return PrimeUpdateInfo(ver, url, notes, force)
                }
            }
        } catch (_: Exception) {
        }

        // 2. Fallback: Check GitHub Releases automatically
        try {
            val ghRes = PrimeEngineManager.cleanHttpClient
                .get("https://api.github.com/repos/streamxprime001-ship-it/StreamX-prime/releases/latest")
                .bodyAsText()
            if (ghRes.startsWith("{")) {
                val obj = json.parseToJsonElement(ghRes).jsonObject
                val tag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty().removePrefix("v").trim()
                val body = obj["body"]?.jsonPrimitive?.content
                    ?: "Latest StreamX Prime release is ready to install."
                val assets = obj["assets"]?.jsonArray
                var apkDownloadUrl = ""
                if (assets != null) {
                    for (item in assets) {
                        val aObj = item.jsonObject
                        val dl = aObj["browser_download_url"]?.jsonPrimitive?.content.orEmpty()
                        if (dl.endsWith(".apk", ignoreCase = true)) {
                            apkDownloadUrl = dl
                            break
                        }
                    }
                }
                if (tag.isNotBlank() && tag != CURRENT_APP_VERSION && apkDownloadUrl.isNotBlank()) {
                    return PrimeUpdateInfo(tag, apkDownloadUrl, body, false)
                }
            }
        } catch (_: Exception) {
        }

        return null
    }
}

@Composable
fun PrimeUpdateDialog(
    info: PrimeUpdateInfo,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE07090E))
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF131826))
                .border(1.5.dp, Color(0x80FBBF24), RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🚀 NEW UPDATE AVAILABLE",
                color = Color(0xFFFFD54F),
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "StreamX PRIME v${info.latestVersion}",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Current Version: v${PrimeAutoUpdater.CURRENT_APP_VERSION}",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = info.releaseNotes,
                color = Color(0xFFCBD5E1),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E2538))
                    .padding(12.dp)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!info.forceUpdate) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Later", color = Color.White)
                    }
                }
                Button(
                    onClick = {
                        runCatching { uriHandler.openUri(info.apkUrl) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Update Now", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
