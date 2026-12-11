package com.stockanalyser.privateapp;

import java.net.URI;
import java.util.Locale;

/** Canonical HTTPS origin; no credentials, path, fragment, or query in host settings. */
final class OriginPolicy {
    private OriginPolicy() {}
    private static String origin(URI u) {
        if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getRawUserInfo() != null || u.getPort() == 0 || u.getPort() > 65535 || (u.getRawAuthority() != null && u.getRawAuthority().endsWith(":"))) return null;
        String host = u.getHost().toLowerCase(Locale.ROOT);
        int port = u.getPort();
        return "https://" + host + (port == -1 || port == 443 ? "" : ":" + port);
    }
    static String normalize(String value) {
        if (value == null) return null;
        try {
            URI u = URI.create(value.trim());
            if (u.getRawQuery() != null || u.getRawFragment() != null || !("".equals(u.getRawPath()) || "/".equals(u.getRawPath()))) return null;
            return origin(u);
        } catch (RuntimeException e) { return null; }
    }
    static boolean allows(String expected, String url) {
        if (expected == null || expected.isEmpty() || url == null) return false;
        try { return expected.equals(origin(URI.create(url))); }
        catch (RuntimeException e) { return false; }
    }
}
