package com.autopost.reels;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StartupUpdateTest {
    private static final String UPDATE_FILE = "\"file\":{" +
            "\"version\":\"7.0\",\"url\":\"https://github.com/digitalrandom2/a.apk\"," +
            "\"bytes\":5,\"sha256\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\"}";

    @Test
    public void startupIsLauncherOnlyAndIdle() {
        assertTrue(StartupGate.launcher("android.intent.action.MAIN", true, false));
        assertFalse(StartupGate.launcher("android.intent.action.MAIN", false, false));
        assertFalse(StartupGate.launcher("android.intent.action.MAIN", true, true));
        assertFalse(StartupGate.launcher("other", true, false));
    }

    @Test
    public void autoCloseRequiresNoAdUpdateOrPress() {
        assertTrue(StartupGate.autoClose(false, false, false));
        assertFalse(StartupGate.autoClose(true, false, false));
        assertFalse(StartupGate.autoClose(false, true, false));
        assertFalse(StartupGate.autoClose(false, false, true));
    }

    @Test
    public void creativeUpdateAndUserActionKeepStartupOpen() {
        assertTrue(StartupGate.startupContinues(true, false, false, true));
        assertTrue(StartupGate.startupContinues(false, true, false, true));
        assertTrue(StartupGate.startupContinues(false, false, true, true));
        assertFalse(StartupGate.startupContinues(false, false, false, true));
        assertFalse(StartupGate.startupContinues(true, false, false, false));
    }

    @Test
    public void scheduledPostDueWithinTenMinutesBlocks() {
        assertTrue(StartupGate.dueSoon(1000, 1000, 600000));
        assertTrue(StartupGate.dueSoon(1000, 601000, 600000));
        assertFalse(StartupGate.dueSoon(1000, 601001, 600000));
        assertFalse(StartupGate.dueSoon(1000, 999, 600000));
    }

    @Test
    public void missingFileMeansNoUpdate() {
        assertNull(UpdateManifest.from("{\"apps\":{\"fb-auto\":{\"show\":true}}}", "fb-auto"));
    }

    @Test
    public void showFalseAppliesToRequestedApp() {
        String site = "{\"apps\":{" +
                "\"fb-auto\":{\"show\":true," + UPDATE_FILE + "}," +
                "\"other\":{\"show\":false," + UPDATE_FILE + "}}}";
        assertNotNull(UpdateManifest.from(site, "fb-auto"));
        assertNull(UpdateManifest.from(site, "other"));
    }

    @Test
    public void offlineCanUseCachedManifestOrOpenNormally() {
        String cached = "{\"apps\":{\"fb-auto\":{\"show\":true," + UPDATE_FILE + "}}}";
        assertNotNull(UpdateManifest.from(cached, "fb-auto"));
        assertNull(UpdateManifest.from("", "fb-auto"));
    }
}
