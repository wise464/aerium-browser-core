// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only

package com.wise.browser.bridge;

import com.wise.browser.api.ActionsApi;
import com.wise.browser.api.WISECore;
import com.wise.browser.api.BrowsingDataApi;
import com.wise.browser.api.ExtensionsApi;
import com.wise.browser.api.NavigationApi;
import com.wise.browser.api.PrefsApi;
import com.wise.browser.api.SettingsApi;
import com.wise.browser.api.SitesApi;
import com.wise.browser.api.TabsApi;
import com.wise.browser.api.WebAppsApi;

import org.chromium.build.annotations.ServiceImpl;

@ServiceImpl(WISECore.class)
public class CoreService implements WISECore {
    private final WISECore mCore = WISE.core();

    @Override
    public int apiVersion() {
        return mCore.apiVersion();
    }

    @Override
    public SettingsApi settings() {
        return mCore.settings();
    }

    @Override
    public TabsApi tabs() {
        return mCore.tabs();
    }

    @Override
    public NavigationApi navigation() {
        return mCore.navigation();
    }

    @Override
    public BrowsingDataApi browsingData() {
        return mCore.browsingData();
    }

    @Override
    public ExtensionsApi extensions() {
        return mCore.extensions();
    }

    @Override
    public SitesApi sites() {
        return mCore.sites();
    }

    @Override
    public PrefsApi prefs() {
        return mCore.prefs();
    }

    @Override
    public ActionsApi actions() {
        return mCore.actions();
    }

    @Override
    public WebAppsApi webApps() {
        return mCore.webApps();
    }
}
