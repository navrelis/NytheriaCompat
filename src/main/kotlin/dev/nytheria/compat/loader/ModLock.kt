package dev.nytheria.compat.loader

/**
 * Nytheria Compat: the terms Kilt's author agreed to. Nytheria Compat is an internal dependency of the Nytheria modpack, so it loads only the
 * NeoForge mods below and needs the pack's core mods. There is no way around this check, also not in a development environment.
 */
object ModLock {
    // NeoForge mods Nytheria Compat may load. Also the registry namespaces of dev.nytheria.compat.hook.Scope.
    @JvmField val ALLOWED_NEOFORGE_MODS = setOf("cataclysm", "astral_dimension", "lionfishapi", "curios")

    // Enums those mods extend (enumextensions.json; intermediary names): Cataclysm's Rarity. Manningham Mills only transforms classes it
    //  knows when Mixin first asks for its mixins, before Knit's preLaunch scan reads the extensions, so NytheriaCompatEarlyRiser names them.
    val EXTENDED_ENUMS = setOf("net.minecraft.class_1814")

    // Fabric mods that must be present, any version. A group needs one of its ids; questbridge is the old id of nytheriaquests.
    //  An id counts as present when a loaded mod has it as its id or in its Fabric `provides` (like FabricLoader.isModLoaded), so a core mod
    //  renamed with its old id kept in `provides` stays accepted.
    val REQUIRED_FABRIC_MODS = listOf(listOf("nytheriaquests", "questbridge"), listOf("tickmender"))

    const val REFUSED_TEXT = "Nytheria Compat only runs inside the Nytheria modpack; to run other NeoForge mods on Fabric, use Kilt, https://github.com/KiltMC/Kilt."

    /** A mod id from a `neoforge.mods.toml`. [fabricJar]: Fabric Loader runs this jar as a Fabric mod, Nytheria Compat does not load it. */
    data class FoundMod(val jar: String, val modId: String, val fabricJar: Boolean)

    /** A loaded Fabric mod: its id and the ids it provides (`provides` in its fabric.mod.json). */
    data class FabricMod(val id: String, val provides: Collection<String>)

    /** What is wrong with this set of mods, one line per problem. Empty means the game may start. */
    fun check(found: List<FoundMod>, fabricMods: Collection<FabricMod>): List<String> {
        val refused = found.filter { !it.fabricJar && it.modId !in ALLOWED_NEOFORGE_MODS }
            .map { "NeoForge mod ${it.modId} in ${it.jar} is not allowed." }
        val presentIds = fabricMods.flatMapTo(HashSet()) { listOf(it.id) + it.provides }
        val missing = REQUIRED_FABRIC_MODS.filter { group -> group.none { it in presentIds } }
            .map { "Required Fabric mod ${it.first()}${it.drop(1).joinToString("") { id -> " (or $id)" }} is missing." }

        return refused + missing
    }
}
