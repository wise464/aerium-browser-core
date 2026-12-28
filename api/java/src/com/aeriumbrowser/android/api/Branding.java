// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.api;

import androidx.annotation.DrawableRes;

public interface Branding {
    String appName();

    @DrawableRes
    int logo();
}
