// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.bridge;

import org.chromium.base.CommandLine;
import org.chromium.base.ContextUtils;

public final class WISEPrefs {
    public static final String EXTERNAL_LINKS_IN_AEROGEL = "wise.external_links_in_aerogel";
    public static final String CLOSE_TABS_ON_EXIT = "wise.close_tabs_on_exit";
    public static final String CROSS_ORIGIN_REFERRER = "wise.cross_origin_referrer";
    public static final String CROSS_ORIGIN_REFERRER_SWITCH = "wise-cross-origin-referrer";
    public static final String FEATURES_OFF = "wise.features_off";
    public static final String FEATURES_OFF_SWITCH = "wise-features-off";

    private WISEPrefs() {}

    public static boolean get(String key) {
        return ContextUtils.getAppSharedPreferences().getBoolean(key, false);
    }

    public static void set(String key, boolean value) {
        ContextUtils.getAppSharedPreferences().edit().putBoolean(key, value).apply();
    }

    public static boolean startWithoutTabs(boolean activityRestored) {
        return !activityRestored && get(CLOSE_TABS_ON_EXIT);
    }

    public static int getCrossOriginReferrer() {
        return ContextUtils.getAppSharedPreferences().getInt(CROSS_ORIGIN_REFERRER, 0);
    }

    public static void setCrossOriginReferrer(int mode) {
        ContextUtils.getAppSharedPreferences().edit().putInt(CROSS_ORIGIN_REFERRER, mode).apply();
    }

    public static String getFeaturesOff() {
        String value = ContextUtils.getAppSharedPreferences().getString(FEATURES_OFF, "");
        return value == null ? "" : value;
    }

    public static void setFeaturesOff(String names) {
        ContextUtils.getAppSharedPreferences().edit().putString(FEATURES_OFF, names).apply();
    }

    public static void applyToCommandLine() {
        int mode = getCrossOriginReferrer();
        if (mode == 1 || mode == 2) {
            CommandLine.getInstance()
                    .appendSwitchWithValue(CROSS_ORIGIN_REFERRER_SWITCH, Integer.toString(mode));
        }
        String off = getFeaturesOff();
        if (!off.isEmpty()) {
            CommandLine.getInstance().appendSwitchWithValue(FEATURES_OFF_SWITCH, off);
        }
    }
}
