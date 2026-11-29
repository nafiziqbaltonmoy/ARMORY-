package com.armory.downloadmanager.core;

import java.net.URLDecoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** File names and human readable numbers. */
public final class Names {
    private Names() {}

    private static final Pattern EXTENDED =
            Pattern.compile("filename\\*\\s*=\\s*([\\w-]+)''([^;]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PLAIN =
            Pattern.compile("filename\\s*=\\s*(\"([^\"]*)\"|[^;]+)", Pattern.CASE_INSENSITIVE);

    public static String fileName(String url, String contentDisposition) {
        String name = "";
        if (contentDisposition != null) {
            Matcher m = EXTENDED.matcher(contentDisposition);
            if (m.find()) {
                name = decode(m.group(2).trim(), m.group(1));
            } else {
                m = PLAIN.matcher(contentDisposition);
                if (m.find()) name = (m.group(2) != null ? m.group(2) : m.group(1)).trim();
            }
        }
        if (name.isEmpty()) {
            String path = url;
            int cut = path.indexOf('?');
            if (cut >= 0) path = path.substring(0, cut);
            cut = path.indexOf('#');
            if (cut >= 0) path = path.substring(0, cut);
            int scheme = path.indexOf("://");
            if (scheme >= 0) path = path.substring(scheme + 3);
            int slash = path.lastIndexOf('/');
            if (slash >= 0) name = decode(path.substring(slash + 1), "UTF-8");
        }
        return clean(name);
    }

    private static String decode(String value, String charset) {
        try {
            return URLDecoder.decode(value.replace("+", "%2B"), charset);
        } catch (Exception e) {
            return value;
        }
    }

    public static String clean(String name) {
        String out = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        while (out.startsWith(".")) out = out.substring(1);
        if (out.length() > 120) {
            int dot = out.lastIndexOf('.');
            String ext = dot > 0 && out.length() - dot <= 10 ? out.substring(dot) : "";
            out = out.substring(0, 120 - ext.length()) + ext;
        }
        return out.isEmpty() ? "download" : out;
    }

    public static String size(long bytes) {
        if (bytes < 0) return "?";
        if (bytes < 1000) return bytes + " B";
        if (bytes < 1_000_000) return String.format(Locale.US, "%.0f KB", bytes / 1e3);
        if (bytes < 1_000_000_000) return String.format(Locale.US, "%.1f MB", bytes / 1e6);
        return String.format(Locale.US, "%.2f GB", bytes / 1e9);
    }

    public static String duration(long seconds) {
        if (seconds >= 3600) {
            return String.format(Locale.US, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        }
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }
}
