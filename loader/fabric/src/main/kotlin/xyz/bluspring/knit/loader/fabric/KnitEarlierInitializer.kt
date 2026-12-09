/*
 * Changed by the Nytheria Compat project between 2026-12-05 and 2026-12-09; see docs/CHANGES.md.
 * Based on Knit Loader by KiltMC (see VENDORED.md). Licensed under the MIT licence (loader/LICENSE).
 */

package xyz.bluspring.knit.loader.fabric

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint
import xyz.bluspring.knit.loader.KnitLoader

// Knit's preLaunch entrypoint: scans the mods, puts them on the class path and adds their mixin configs. Mixin has already
// prepared the other mods' configs by now; mixin plugins that ask isModLoaded for a Knit mod at that point see the ids
// Knit's fabric.mod.json declares under "provides". The added configs are selected at the next class transformation.
class KnitEarlierInitializer : PreLaunchEntrypoint {
    override fun onPreLaunch() {
        val loader = KnitLoaderFabric()

        runBlocking(Dispatchers.IO) {
            // Scans the mods from the game directory.
            try {
                loader.scanMods(FabricLoader.getInstance().gameDir)
            } catch (e: Throwable) {
                KnitLoader.instance.displayError("Errors occurred during mod scanning!", RuntimeException(e))
            }
        }

        KnitLoader.logger.info("Injecting loaded Knit mods into Fabric...")
        loader.injectModsToLoader()
        loader.injectModMixins()
    }
}
