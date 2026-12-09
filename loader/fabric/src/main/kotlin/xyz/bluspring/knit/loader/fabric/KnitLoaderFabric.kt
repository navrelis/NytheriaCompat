/*
 * Changed by the Nytheria Compat project on 2026-12-09; see docs/CHANGES.md.
 * Based on Knit Loader by KiltMC (see VENDORED.md). Licensed under the MIT licence (loader/LICENSE).
 */

package xyz.bluspring.knit.loader.fabric

import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap
import net.fabricmc.api.EnvType
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.impl.launch.FabricLauncherBase
import net.fabricmc.loader.api.metadata.ModOrigin
import org.spongepowered.asm.mixin.FabricUtil
import org.spongepowered.asm.mixin.Mixins
import xyz.bluspring.knit.loader.KnitLoader
import xyz.bluspring.knit.loader.KnitModLoader
import xyz.bluspring.knit.loader.fabric.mod.FabricModMetadata
import xyz.bluspring.knit.loader.fabric.mod.KnitModContainer
import xyz.bluspring.knit.loader.mod.KnitMod
import xyz.bluspring.knit.loader.mod.ModDefinition
import xyz.bluspring.knit.loader.mod.ModEnvironment
import xyz.bluspring.knit.loader.mod.ModVersion
import java.net.URI
import java.nio.file.FileSystem
import java.nio.file.FileSystemAlreadyExistsException
import java.nio.file.FileSystems
import java.nio.file.Path
import java.util.jar.JarFile
import kotlin.io.path.extension

class KnitLoaderFabric : KnitLoader<KnitModContainer>("Fabric") {
    // Kept so the opened zip file systems stay open.
    private val jarFileSystems = mutableListOf<FileSystem>()
    private val metadatas = mutableMapOf<ModDefinition, FabricModMetadata>()

    override fun isValidEnvironment(env: ModEnvironment): Boolean {
        return when (env) {
            ModEnvironment.BOTH -> true
            ModEnvironment.CLIENT -> FabricLoader.getInstance().environmentType == EnvType.CLIENT
            ModEnvironment.SERVER -> FabricLoader.getInstance().environmentType == EnvType.SERVER
        }
    }

    override fun <T : KnitMod> createContainer(mod: T): KnitModContainer {
        val metadata = metadatas.getOrPut(mod.definition) {
            FabricModMetadata(mod.definition, loaders.first { it.mods.contains(mod) } as KnitModLoader<*>)
        }
        val container = KnitModContainer(metadata, mod.definition.path)

        // Add the mod to the class path.
        injectIntoClasspath(mod.definition.path)

        // Force Java to be aware of the mod in the file system.
        // This is so any mods that try to open for resources from itself won't fail.
        if (mod.definition.path != mod.definition.originalPath) // *Some* libraries don't work correctly, somehow.
            try {
                jarFileSystems.add(FileSystems.newFileSystem(URI.create("jar:" + mod.definition.path.toUri()), emptyMap<String, Any>()))
            } catch (_: FileSystemAlreadyExistsException) {
                // already open
            }

        return container
    }

    override fun injectIntoClasspath(path: Path) {
        addToClassPath(path)
    }

    companion object {
        // Nytheria Compat: paths already added. The NeoForge mods' remapped jars are added before Mixin resolves targets, the scan finds them again.
        private val classPath = HashSet<Path>()

        @JvmStatic
        fun addToClassPath(path: Path) {
            if (synchronized(classPath) { classPath.add(path.toAbsolutePath().normalize()) })
                FabricLauncherBase.getLauncher().addToClassPath(path)
        }
    }

    override fun injectModMixins() {
        // We should ensure that the loaders are pre-initialized, before the mixins get loaded themselves.
        super.injectModMixins()

        logger.debug("Injecting mod mixins into Fabric Mixin...")

        // Currently praying that having a similarly named mixin config isn't actually a problem
        val configToModMap = mutableMapOf<String, String>()
        val configToCompatibilityMap = Object2IntLinkedOpenHashMap<String>()

        for (loader in loaders) {
            for (mod in loader.mods.filter { it.definition.shouldRegister }) {
                for (config in mod.definition.mixinConfigs) {
                   try {
                       // If this environment isn't valid for the mixin, just ignore.
                       if (!isValidEnvironment(config.environment))
                           continue

                       // Map the mixin config to the following container. This is specifically so we don't
                       // end up causing a CME later.
                       configToModMap[config.config] = mod.definition.id
                       configToCompatibilityMap[config.config] = loader.fabricMixinCompatibilityVersion

                       // Add the configuration into mixin directly.
                       Mixins.addConfiguration(config.config)

                       logger.debug("Added mixin config ${config.config}")
                   } catch (e: Throwable) {
                       logger.error("Failed to load mixins for ${mod.definition.displayName} (${mod.definition.id}), loaded by ${loader.id}/${loader.supportedLoader}!")
                       e.printStackTrace()
                   }
                }

                val currentConfigs = Mixins.getConfigs().map { it.name }
                mod.loadAdditionalMixinConfigs()
                val newConfigs = Mixins.getConfigs().map { it.name }

                val addedConfigs = newConfigs.filter { !currentConfigs.contains(it) }

                for (config in addedConfigs) {
                    configToModMap[config] = mod.definition.id
                }
            }
        }

        // Iterate through the mixin configs so we can add identifying data to them.
        for (rawConfig in Mixins.getConfigs()) {
            // We can safely ignore the config if we didn't handle it.
            val mod = configToModMap[rawConfig.name] ?: continue

            val config = rawConfig.config
            config.decorate(FabricUtil.KEY_MOD_ID, mod)

            // We didn't hope hard enough and now we're here
            var compatibility = configToCompatibilityMap.getOrDefault(config, FabricUtil.COMPATIBILITY_LATEST)
            if (compatibility == -1)
                compatibility = FabricUtil.COMPATIBILITY_LATEST

            config.decorate(FabricUtil.KEY_COMPATIBILITY, compatibility)

            logger.debug("Decorated mixin config ${rawConfig.name}/${config.name} for $mod")
        }

        logger.debug("Injected mod mixins into Fabric mixin!")
    }

    override fun modExistsNatively(id: String): Boolean {
        // Ids Knit itself provides (its fabric.mod.json) are placeholders for mods Knit loads, not native mods.
        return FabricLoader.getInstance().getModContainer(id).filter { it.metadata.id != "knit-loader" }.isPresent
    }

    override fun fileExistsNatively(path: Path): Boolean {
        if (path.extension == "jar") {
            val jar = JarFile(path.toFile())

            // It's easier to just check for this, honestly.... >:(
            return jar.getEntry("fabric.mod.json") != null
        }

        return false
    }

    override fun displayDependencyErrorGUI(failedDependencies: List<DependencyState>) {
        val lines = failedDependencies
            .filter { it.dependency.type.shouldExitOnFail }
            .joinToString("\n") { "${it.mod.displayName} (${it.mod.id}): $it" }

        throw RuntimeException("Knit Loader has detected some incompatible dependencies!\n$lines")
    }

    override fun displayErrorGUI(message: String, exception: Exception) {
        throw RuntimeException(message, exception)
    }

    override fun displayErrorTreeGUI(message: String, exceptions: Map<String, Exception>) {
        throw RuntimeException(message + exceptions.entries.joinToString("") { "\n${it.key}: ${it.value}" })
    }

    override fun canModLoadNatively(path: Path): Boolean {
        // Try to find a mod that matches the provided path
        val container = FabricLoader.getInstance().allMods.firstOrNull { it.origin.kind == ModOrigin.Kind.PATH && it.origin.paths.any { p -> p == path } } ?: return false

        // If it has no entrypoints, mixin configs or language adapters, that likely means it does not run natively at all.
        return FabricModCode.hasCode(container, FabricLoader.getInstance().environmentType)
                || container.metadata.dependencies.any { it.modId == "fabric-resource-loader-v0" } // auto-generated pack by Modrinth
    }

    override fun getNativeModVersion(id: String): ModVersion {
        return FabricModVersion(FabricLoader.getInstance().getModContainer(id).orElseThrow().metadata.version)
    }
}
