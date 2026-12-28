// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.api;

import androidx.annotation.Nullable;

public interface UiProvider {
    void attach(WISECore core);

    @Nullable
    SurfaceFactory surface(Slot slot);

    Branding branding();

    ToolbarSpec toolbar();

    ThemeTokens theme();
}
