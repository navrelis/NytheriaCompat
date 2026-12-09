package dev.nytheria.compat.mixin.compat.fabric_api;

import net.fabricmc.fabric.impl.resource.loader.ServerLanguageUtil;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.knit.loader.KnitLoader;
import xyz.bluspring.knit.loader.fabric.KnitLoaderFabric;
import xyz.bluspring.knit.loader.fabric.mod.KnitModContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Stream;

/** The server language files of the four NeoForge mods, which were part of Fabric API's list while they were containers. */
@Mixin(ServerLanguageUtil.class)
public abstract class ServerLanguageUtilMixin {
    @Inject(method = "getModLanguageFiles", at = @At("RETURN"), cancellable = true)
    private static void nytheriacompat$addKnitModLanguageFiles(CallbackInfoReturnable<Collection<Path>> cir) {
        if (!KnitLoader.Companion.isInitialized())
            return;

        Set<Path> paths = new LinkedHashSet<>(cir.getReturnValue());

        for (KnitModContainer container : ((KnitLoaderFabric) KnitLoader.Companion.getInstance()).getContainers().values()) {
            container.findPath("assets").filter(Files::isDirectory).ifPresent(assets -> {
                try (Stream<Path> namespaces = Files.list(assets)) {
                    namespaces.map(namespace -> namespace.resolve("lang").resolve(Language.DEFAULT + ".json"))
                        .filter(Files::isRegularFile)
                        .forEach(paths::add);
                } catch (IOException ignored) {
                }
            });
        }

        cir.setReturnValue(paths);
    }
}
