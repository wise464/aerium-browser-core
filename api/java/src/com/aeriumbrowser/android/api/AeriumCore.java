// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.api;

public interface WISECore {
    int VERSION = 1;

    int apiVersion();

    SettingsApi settings();

    TabsApi tabs();

    NavigationApi navigation();

    BrowsingDataApi browsingData();

    ExtensionsApi extensions();

    SitesApi sites();

    PrefsApi prefs();

    ActionsApi actions();

    WebAppsApi webApps();
}
