// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.api;

import android.app.Activity;

public interface ActionsApi {
    boolean run(Activity activity, int actionId);
}
