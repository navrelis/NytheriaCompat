package dev.nytheria.compat.mixin.compat.fabric_api;

import net.fabricmc.fabric.api.resource.ModResourcePack;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.impl.resource.loader.ModNioResourcePack;
import net.fabricmc.fabric.impl.resource.loader.ModResourcePackUtil;
import net.minecraft.server.packs.PackType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.knit.loader.KnitLoader;
import xyz.bluspring.knit.loader.fabric.KnitLoaderFabric;
import xyz.bluspring.knit.loader.fabric.mod.KnitModContainer;

import java.util.List;

/**
 * The four NeoForge mods are not Fabric mod containers; Fabric API builds their resource packs here, with the same
 * pack ids (the mod ids), hidden state and order as it did for containers.
 */
@Mixin(ModResourcePackUtil.class)
public abstract class ModResourcePackUtilMixin {
    @Inject(method = "appendModResourcePacks", at = @At("TAIL"))
    private static void nytheriacompat$appendKnitModPacks(List<ModResourcePack> packs, PackType type, @Nullable String subPath, CallbackInfo ci) {
        if (!KnitLoader.Companion.isInitialized())
            return;

        for (KnitModContainer container : ((KnitLoaderFabric) KnitLoader.Companion.getInstance()).getContainers().values()) {
            ModResourcePack pack = ModNioResourcePack.create(container.getMetadata().getId(), container, subPath, type, ResourcePackActivationType.ALWAYS_ENABLED, true);

            if (pack != null)
                packs.add(pack);
        }
    }
}
