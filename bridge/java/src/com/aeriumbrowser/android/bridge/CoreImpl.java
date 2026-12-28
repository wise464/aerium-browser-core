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

final class CoreImpl implements WISECore {
    private final SettingsApi mSettings = new SettingsImpl();
    private final TabsApi mTabs = new TabsImpl();
    private final NavigationApi mNavigation = new NavigationImpl();
    private final BrowsingDataApi mBrowsingData = new BrowsingDataImpl();
    private final ExtensionsApi mExtensions = new ExtensionsImpl();
    private final SitesApi mSites = new SitesImpl();
    private final PrefsApi mPrefs = new PrefsImpl();
    private final ActionsApi mActions = new ActionsImpl();
    private final WebAppsApi mWebApps = new WebAppsImpl();

    @Override
    public int apiVersion() {
        return VERSION;
    }

    @Override
    public SettingsApi settings() {
        return mSettings;
    }

    @Override
    public TabsApi tabs() {
        return mTabs;
    }

    @Override
    public NavigationApi navigation() {
        return mNavigation;
    }

    @Override
    public BrowsingDataApi browsingData() {
        return mBrowsingData;
    }

    @Override
    public ExtensionsApi extensions() {
        return mExtensions;
    }

    @Override
    public SitesApi sites() {
        return mSites;
    }

    @Override
    public PrefsApi prefs() {
        return mPrefs;
    }

    @Override
    public ActionsApi actions() {
        return mActions;
    }

    @Override
    public WebAppsApi webApps() {
        return mWebApps;
    }
}
