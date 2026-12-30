package com.autopost.reels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UpdateRulesTest {
    @Test
    public void dottedVersions() {
        assertTrue(UpdateRules.compare("6.10", "6.9") > 0);
        assertEquals(0, UpdateRules.compare("6.4", "6.4.0"));
        assertTrue(UpdateRules.validVersion("6.4.1"));
        assertFalse(UpdateRules.validVersion("6.x"));
    }

    @Test
    public void updateUrlsAreRestricted() {
        assertTrue(UpdateRules.allowedUrl("https://github.com/digitalrandom2/FB-Auto/releases/app.apk"));
        assertFalse(UpdateRules.allowedUrl("http://github.com/digitalrandom2/a"));
        assertFalse(UpdateRules.allowedUrl("https://github.com/other/a"));
        assertFalse(UpdateRules.allowedUrl("https://github.com.evil.test/digitalrandom2/a"));
        assertFalse(UpdateRules.allowedUrl("https://github.com/digitalrandom2/../evil"));
        assertFalse(UpdateRules.allowedUrl("https://github.com/digitalrandom2/%2e%2e/evil"));
    }

    @Test
    public void redirectHostsAreRestricted() {
        assertTrue(UpdateRules.allowedRedirectUrl("https://objects.githubusercontent.com/release/a"));
        assertTrue(UpdateRules.allowedRedirectUrl("https://release-assets.githubusercontent.com/a"));
        assertTrue(UpdateRules.allowedRedirectUrl("https://github.com/digitalrandom2/a"));
        assertFalse(UpdateRules.allowedRedirectUrl("http://objects.githubusercontent.com/a"));
        assertFalse(UpdateRules.allowedRedirectUrl("https://evil.example/a"));
    }

    @Test
    public void downloadRequiresExactSizeAndHash() {
        byte[] data = "abc".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        assertTrue(UpdateRules.valid(data, 3, sha256));
        assertFalse(UpdateRules.valid(data, 4, sha256));
        assertFalse(UpdateRules.valid(data, 3, "bad"));
    }
}
