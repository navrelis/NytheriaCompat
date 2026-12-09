package xyz.bluspring.knit.loader.fabric.mod

import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.api.metadata.ModMetadata
import net.fabricmc.loader.api.metadata.ModOrigin
import java.net.URI
import java.nio.file.FileSystemAlreadyExistsException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.util.Optional

/**
 * Knit's own record of a mod it loads for another loader. It is not registered with Fabric Loader; it implements the
 * public [ModContainer] only so the resource and language code that reads mod files can use it.
 */
class KnitModContainer(private val metadata: ModMetadata, private val path: Path) : ModContainer {
    private val rootDir: Path by lazy {
        if (Files.isDirectory(path))
            path
        else {
            val uri = URI.create("jar:" + path.toUri())
            val fileSystem = try {
                FileSystems.newFileSystem(uri, emptyMap<String, Any>())
            } catch (_: FileSystemAlreadyExistsException) {
                FileSystems.getFileSystem(uri)
            }

            fileSystem.getPath("/")
        }
    }

    private val origin = object : ModOrigin {
        override fun getKind() = ModOrigin.Kind.PATH
        override fun getPaths() = listOf(path)
        override fun getParentModId(): String = throw UnsupportedOperationException()
        override fun getParentSubLocation(): String = throw UnsupportedOperationException()
    }

    override fun getMetadata() = metadata

    override fun getRootPaths() = listOf(rootDir)

    override fun getOrigin() = origin

    override fun getContainingMod(): Optional<ModContainer> = Optional.empty()

    override fun getContainedMods(): Collection<ModContainer> = emptyList()

    override fun getRootPath() = rootDir

    override fun getPath(file: String): Path = rootDir.resolve(file.replace("\\", "/"))
}
