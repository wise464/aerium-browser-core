// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.bridge;

import androidx.annotation.Nullable;

import com.wise.browser.api.WISECore;

public final class WISE {
    private static @Nullable WISECore sCore;

    private WISE() {}

    public static WISECore core() {
        if (sCore == null) sCore = new CoreImpl();
        return sCore;
    }
}
