package com.nuvio.app.prime

import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.plugins.PluginRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

data class VaultInstallProgress(
    val isInstalling: Boolean = false,
    val progressFraction: Float = 0f,
    val statusText: String = ""
)

object PrimeVaultInstaller {
    private val _progress = MutableStateFlow(VaultInstallProgress())
    val progress: StateFlow<VaultInstallProgress> = _progress

    // Core Home Screen Catalogs & Streaming Addons so Home Page populates immediately with Banners & Links
    private val coreHomeAddons = listOf(
        "https://v3-cinemeta.strem.io/manifest.json",
        "https://94c8cb9f702d-tmdb-addon.baby-beamup.club/manifest.json",
        "https://torrentio.strem.fun/manifest.json",
        "https://mediafusion.elfhosted.com/manifest.json"
    )

    suspend fun ensureVaultInstalled(isApproved: Boolean) {
        if (!isApproved) return
        if (PrimeFirebaseRepository.isVaultAlreadyInstalled()) {
            // Already permanently saved on device — never reset to zero!
            withContext(Dispatchers.Default) {
                runCatching {
                    PluginRepository.initialize()
                    PluginRepository.setPluginsEnabled(true)
                }
            }
            return
        }

        val totalSteps = coreHomeAddons.size + PrimeEngineManager.builtInRepositories.size
        var currentStep = 0
        _progress.value = VaultInstallProgress(
            isInstalling = true,
            progressFraction = 0.05f,
            statusText = "Setting up StreamX Prime Home Catalogs..."
        )

        withContext(Dispatchers.Default) {
            runCatching {
                AddonRepository.initialize()
                PluginRepository.initialize()
                PluginRepository.setPluginsEnabled(true)
            }

            for (addonUrl in coreHomeAddons) {
                currentStep++
                _progress.value = VaultInstallProgress(
                    isInstalling = true,
                    progressFraction = currentStep.toFloat() / totalSteps.toFloat(),
                    statusText = "Loading Home Banners & Movies ($currentStep / $totalSteps)..."
                )
                runCatching { AddonRepository.addAddon(addonUrl) }
            }

            for ((repoName, repoUrl) in PrimeEngineManager.builtInRepositories) {
                currentStep++
                _progress.value = VaultInstallProgress(
                    isInstalling = true,
                    progressFraction = currentStep.toFloat() / totalSteps.toFloat(),
                    statusText = "Installing $repoName ($currentStep / $totalSteps)..."
                )
                runCatching { PluginRepository.addRepository(repoUrl) }
            }
        }

        PrimeFirebaseRepository.markVaultInstalled()
        _progress.value = VaultInstallProgress(isInstalling = false, progressFraction = 1f, statusText = "Ready")
    }
}
