/*
 * Changed by the Nytheria Compat project on 2026-12-09; see docs/CHANGES.md.
 * Based on Knit Loader by KiltMC (see VENDORED.md). Licensed under the MIT licence (loader/LICENSE).
 */

package xyz.bluspring.knit.loader.fabric.mixin;

import net.minecraft.SystemReport;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.knit.loader.util.CrashReportHelper;

@Pseudo
@Mixin(value = SystemReport.class, priority = 1050)
public abstract class SystemReportMixin {
    @Dynamic
    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void knit_loader$appendKnitMods(CallbackInfo ci) {
        SystemReport self = (SystemReport) (Object) this;
        CrashReportHelper.appendKnitMods((pair) -> self.setDetail(pair.getFirst(), pair.getSecond()));
    }
}
