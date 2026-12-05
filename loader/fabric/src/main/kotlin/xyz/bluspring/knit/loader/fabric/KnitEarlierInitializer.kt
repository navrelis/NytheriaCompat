/*
 * Changed by the Nytheria Compat project on 2026-12-05; see docs/CHANGES.md.
 * Based on Knit Loader by KiltMC (see VENDORED.md). Licensed under the MIT licence (loader/LICENSE).
 */

package xyz.bluspring.knit.loader.fabric

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.LanguageAdapter
import net.fabricmc.loader.api.LanguageAdapterException
import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.impl.FabricLoaderImpl
import net.fabricmc.loader.impl.launch.FabricLauncherBase
import xyz.bluspring.knit.loader.KnitLoader

// Registered under "languageAdapters" only for its timing: Fabric Loader creates adapters before Mixin starts, which is
// the only mod hook that early. Later hooks don't work: in a Mixin config plugin's onLoad the scan's threads deadlock
// on Mixin's lock, and at preLaunch MixinConstraints has already asked NeoForge's mod list during Mixin's first prepare.
class KnitEarlierInitializer : LanguageAdapter {
    init {
        // The scan uses game libraries (commons-lang3 via maven-artifact); Knot only serves them once the game
        // provider has unlocked the class path, which Knot itself does only after Mixin bootstrap.
        (FabricLoader.getInstance() as FabricLoaderImpl).gameProvider.unlockClassPath(FabricLauncherBase.getLauncher())

        val loader = KnitLoaderFabric()

        runBlocking(Dispatchers.IO) {
            // Scans the mods from the game directory.
            try {
                loader.scanMods(FabricLoader.getInstance().gameDir)
            } catch (e: Throwable) {
                KnitLoader.instance.displayError("Errors occurred during mod scanning!", RuntimeException(e))
            }
        }
    }

    override fun <T : Any?> create(mod: ModContainer, value: String, type: Class<T>): T {
        throw LanguageAdapterException("Knit's language adapter does not create entrypoints ($value of ${mod.metadata.id})")
    }
}
