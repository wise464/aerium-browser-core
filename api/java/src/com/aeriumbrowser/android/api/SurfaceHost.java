// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.api;

public interface SurfaceHost {
    int NO_TAB = -1;

    WISECore core();

    int tabId();

    void close();

    void open(Slot slot);

    void showDefault();
}
