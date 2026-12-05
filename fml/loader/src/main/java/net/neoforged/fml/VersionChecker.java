/*
 * Copyright (c) Forge Development LLC and contributors
 * SPDX-License-Identifier: LGPL-2.1-only
 */

/*
 * Changed by the Nytheria Compat project on 2026-12-05; see docs/CHANGES.md.
 * Based on FancyModLoader by NeoForged, as ported by KiltMC (see VENDORED.md). Licensed under the GNU LGPL 2.1.
 */

package net.neoforged.fml;

import static net.neoforged.fml.VersionChecker.Status.PENDING;

import java.util.Map;
import net.neoforged.neoforgespi.language.IModInfo;
import org.apache.maven.artifact.versioning.ComparableVersion;

/**
 * Nytheria Compat: the online update check is removed. No mod is ever checked, so every
 * result stays PENDING, as upstream returns when the version check is disabled in the config.
 */
public class VersionChecker {
    public enum Status {
        PENDING(),
        FAILED(),
        UP_TO_DATE(),
        OUTDATED(3, true),
        AHEAD(),
        BETA(),
        BETA_OUTDATED(6, true);

        final int sheetOffset;
        final boolean draw, animated;

        Status() {
            this(0, false, false);
        }

        Status(int sheetOffset) {
            this(sheetOffset, true, false);
        }

        Status(int sheetOffset, boolean animated) {
            this(sheetOffset, true, animated);
        }

        Status(int sheetOffset, boolean draw, boolean animated) {
            this.sheetOffset = sheetOffset;
            this.draw = draw;
            this.animated = animated;
        }

        public int getSheetOffset() {
            return sheetOffset;
        }

        public boolean shouldDraw() {
            return draw;
        }

        public boolean isAnimated() {
            return animated;
        }
    }

    public record CheckResult(VersionChecker.Status status, ComparableVersion target, Map<ComparableVersion, String> changes, String url) {}

    public static void startVersionCheck() {}

    private static final CheckResult PENDING_CHECK = new CheckResult(PENDING, null, null, null);

    public static CheckResult getResult(IModInfo mod) {
        return PENDING_CHECK;
    }
}
