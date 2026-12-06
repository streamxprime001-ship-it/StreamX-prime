package com.nuvio.app.prime

import com.nuvio.app.features.plugins.PluginRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PrimeVaultInstaller {
    private var hasSyncedInProcess = false

    suspend fun ensureVaultInstalled(isApproved: Boolean) {
        if (!isApproved || hasSyncedInProcess) return
        hasSyncedInProcess = true
        withContext(Dispatchers.Default) {
            runCatching {
                PluginRepository.initialize()
                PluginRepository.setPluginsEnabled(true)
            }
            for ((_, repoUrl) in PrimeEngineManager.builtInRepositories) {
                runCatching {
                    PluginRepository.addRepository(repoUrl)
                }
            }
        }
    }
}
