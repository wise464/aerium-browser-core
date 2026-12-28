// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.bridge;

import androidx.annotation.Nullable;

import com.wise.browser.api.Slot;
import com.wise.browser.api.SurfaceFactory;
import com.wise.browser.api.UiProvider;

import org.chromium.base.ServiceLoaderUtil;

public final class WISEUi {
    private static boolean sLoaded;
    private static @Nullable UiProvider sProvider;

    private WISEUi() {}

    public static @Nullable UiProvider get() {
        if (!sLoaded) {
            sLoaded = true;
            sProvider = ServiceLoaderUtil.maybeCreate(UiProvider.class);
            if (sProvider != null) sProvider.attach(WISE.core());
        }
        return sProvider;
    }

    public static @Nullable SurfaceFactory surface(Slot slot) {
        UiProvider provider = get();
        return provider == null ? null : provider.surface(slot);
    }
}
