/*
 * Changed by the Nytheria Compat project on 2026-12-09; see docs/CHANGES.md.
 * Based on Knit Loader by KiltMC (see VENDORED.md). Licensed under the MIT licence (loader/LICENSE).
 */

package xyz.bluspring.knit.loader.fabric

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.api.EnvType
import net.fabricmc.loader.api.ModContainer
import kotlin.io.path.bufferedReader

/**
 * Reads a Fabric mod's own fabric.mod.json through the public [ModContainer] paths.
 */
object FabricModCode {
    /**
     * Whether the mod runs code of its own: entrypoints, mixin configs for [env] or language adapters.
     */
    @JvmStatic
    fun hasCode(container: ModContainer, env: EnvType): Boolean {
        val json = container.findPath("fabric.mod.json").orElse(null)?.let { path ->
            runCatching { path.bufferedReader().use { JsonParser.parseReader(it) } }.getOrNull()
        } as? JsonObject ?: return false

        fun isFilled(element: JsonElement?) = element != null && !element.isJsonNull &&
            (if (element.isJsonObject) element.asJsonObject.size() > 0 else if (element.isJsonArray) element.asJsonArray.size() > 0 else true)

        if (isFilled(json.get("entrypoints")) || isFilled(json.get("languageAdapters")))
            return true

        val mixins = json.get("mixins")?.takeIf { it.isJsonArray }?.asJsonArray ?: return false
        return mixins.any { entry ->
            val mixinEnv = if (entry.isJsonObject) entry.asJsonObject.get("environment")?.asString else null
            mixinEnv == null || mixinEnv == "*" || mixinEnv == env.name.lowercase()
        }
    }
}
