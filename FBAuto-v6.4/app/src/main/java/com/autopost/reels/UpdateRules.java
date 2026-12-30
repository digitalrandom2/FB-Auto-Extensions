package com.autopost.reels;

import java.net.URI;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.util.Locale;

final class UpdateRules {
    private UpdateRules() {
    }

    static boolean validVersion(String version) {
        return version != null && version.matches("[0-9]+(\\.[0-9]+)*");
    }

    static int compare(String left, String right) {
        String[] a = left.split("\\.");
        String[] b = right.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            BigInteger first = i < a.length ? part(a[i]) : BigInteger.ZERO;
            BigInteger second = i < b.length ? part(b[i]) : BigInteger.ZERO;
            int order = first.compareTo(second);
            if (order != 0) return order;
        }
        return 0;
    }

    private static BigInteger part(String value) {
        try {
            return new BigInteger(value);
        } catch (Exception ignored) {
            return BigInteger.valueOf(-1);
        }
    }

    static boolean allowedUrl(String value) {
        try {
            URI uri = new URI(value);
            String path = uri.getRawPath();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && "github.com".equalsIgnoreCase(uri.getHost())
                    && validPort(uri)
                    && uri.getUserInfo() == null
                    && path != null
                    && !path.contains("%")
                    && path.startsWith("/digitalrandom2/")
                    && !hasTraversal(path);
        } catch (Exception ignored) {
            return false;
        }
    }

    static boolean allowedRedirectUrl(String value) {
        try {
            URI uri = new URI(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && (host.equalsIgnoreCase("github.com")
                    || host.equalsIgnoreCase("objects.githubusercontent.com")
                    || host.equalsIgnoreCase("release-assets.githubusercontent.com"))
                    && validPort(uri)
                    && uri.getUserInfo() == null;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean validPort(URI uri) {
        return uri.getPort() == -1 || uri.getPort() == 443;
    }

    private static boolean hasTraversal(String path) {
        for (String segment : path.split("/")) {
            if (".".equals(segment) || "..".equals(segment) || segment.indexOf('\\') >= 0) return true;
        }
        return false;
    }

    static boolean validLength(long actual, long expected) {
        return expected > 0 && actual == expected;
    }

    static boolean valid(byte[] data, long bytes, String sha256) {
        if (data == null || data.length != bytes || sha256 == null) return false;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            StringBuilder actual = new StringBuilder(hash.length * 2);
            for (byte value : hash) actual.append(String.format(Locale.ROOT, "%02x", value));
            return actual.toString().equalsIgnoreCase(sha256);
        } catch (Exception ignored) {
            return false;
        }
    }
}
