package dev.nytheria.compat.loader

import com.electronwill.nightconfig.core.CommentedConfig
import com.electronwill.nightconfig.toml.TomlParser
import dev.nytheria.compat.loader.remap.NytheriaCompatRemapper
import net.neoforged.fml.common.Mod
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory
import xyz.bluspring.knit.loader.fabric.KnitLoaderFabric
import xyz.bluspring.knit.loader.mod.ModDefinition
import xyz.bluspring.knit.loader.mod.ModVersion
import java.nio.file.Path
import java.util.jar.JarFile
import kotlin.io.path.div
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries

/**
 * Nytheria Compat: puts the remapped jars of the NeoForge mods [ModLock] allows on the class path, called from NytheriaCompatMixinPlugin.onLoad.
 * Mixin calls the plugin onLoad of every config it selects (MixinProcessor.selectConfigs -> MixinConfig.onSelect) before it prepares any of
 * them (MixinProcessor.prepareConfigs -> MixinInfo reads the targets), so Fabric mods that mix into these mods (Accessories into Curios) find
 * their targets. A cached jar is used when its name (mod jar size and modification time) matches; otherwise the mods are remapped here, on
 * this thread. The Knit scan at preLaunch finds the same cache files, and KnitLoaderFabric does not add a path twice.
 */
object EarlyClassPath {
    private val logger = LoggerFactory.getLogger("Nytheria Compat")
    private var done = false

    fun add() {
        if (done || NytheriaCompatFlags.FORCE_REMAPPING || NytheriaCompatFlags.DISABLE_REMAPPING)
            return
        done = true

        // The scan's mod annotation is loaded now, before NytheriaCompatEarlyRiser. Loaded later, a Fabric mod's bundled copy of it
        //  (CreativeCore) gets ForeignNeoForgeClasses' replacement mixin, and an applied mixin before Knit's preLaunch means Mixin
        //  never selects the four mods' configs (MixinProcessor.checkSelect needs transformedCount == 0): Cataclysm's
        //  NoteBlockInstrumentMixin is then missing and ModSounds registers after the registries are frozen.
        Mod::class.java

        val start = System.nanoTime()
        val remappedModsDir = NytheriaCompatLoader.nytheriaCompatCacheDir / "remappedMods"
        val mods = (FabricLoader.getInstance().gameDir / "mods").listDirectoryEntries("*.jar").filter { it.isRegularFile() }
            .flatMap { jar -> allowedModIds(jar).map { id -> id to jar } }
        val targets = mods.map { (id, jar) -> remappedModsDir / NytheriaCompatRemapper.remappedJarName(id, jar) }
        val missing = targets.count { !it.exists() }

        if (missing > 0) {
            remappedModsDir.toFile().mkdirs()
            NytheriaCompatRemapper.remapModsOnThisThread(mods.map { (id, jar) ->
                ModDefinition(path = jar, id = id, displayName = id, version = ModVersion.EMPTY, license = "")
            }, remappedModsDir)
        }

        targets.forEach(KnitLoaderFabric::addToClassPath)
        logger.info("Nytheria Compat: {} remapped NeoForge mod jars on the class path before Mixin ({} remapped now) in {} ms",
            targets.size, missing, (System.nanoTime() - start) / 1_000_000)
    }

    // The ids from the jar's neoforge.mods.toml that ModLock allows. A jar with a fabric.mod.json is left to the scan.
    private fun allowedModIds(jar: Path): List<String> {
        JarFile(jar.toFile()).use { file ->
            if (file.getEntry("fabric.mod.json") != null)
                return emptyList()
            val toml = ModJars.modsToml(file) ?: return emptyList()
            val config = file.getInputStream(toml).use { TomlParser().parse(it, Charsets.UTF_8) }
            return config.get<List<CommentedConfig>>("mods").orEmpty().mapNotNull { it.get<String>("modId") }
                .filter { it in ModLock.ALLOWED_NEOFORGE_MODS }
        }
    }
}
