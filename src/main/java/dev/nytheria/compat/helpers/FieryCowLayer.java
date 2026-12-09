package dev.nytheria.compat.helpers;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

/**
 * Nytheria Compat: the model layer Astral Dimension's fiery cow is baked from. It is a copy of the vanilla cow layer under
 * its own name, so model replacers keyed on {@code ModelLayers.COW} (Entity Model Features with a Fresh Animations cow)
 * don't apply a vanilla cow model, with different UVs, to the fiery cow's texture.
 */
public final class FieryCowLayer {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("astral_dimension", "fiery_cow"), "main");

    private FieryCowLayer() {
    }
}
