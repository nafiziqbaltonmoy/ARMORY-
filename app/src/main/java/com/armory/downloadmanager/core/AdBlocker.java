package com.armory.downloadmanager.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Blocks requests to known advertising and tracking domains. */
public final class AdBlocker {
    private volatile Set<String> hosts = new HashSet<>();

    /** Adds entries from a plain domain list or a hosts file. */
    public synchronized void load(Reader reader) throws IOException {
        Set<String> next = new HashSet<>(hosts);
        BufferedReader in = new BufferedReader(reader);
        String line;
        while ((line = in.readLine()) != null) {
            String host = parse(line);
            if (host != null) next.add(host);
        }
        hosts = next;     // readers never see a half built set
    }

    static String parse(String line) {
        int comment = line.indexOf('#');
        if (comment >= 0) line = line.substring(0, comment);
        String[] words = line.trim().toLowerCase(Locale.ROOT).split("\\s+");
        String host;
        if (words.length == 1) {
            host = words[0];
        } else if (words.length == 2 && (words[0].equals("0.0.0.0") || words[0].equals("127.0.0.1"))) {
            host = words[1];
        } else {
            return null;
        }
        if (host.indexOf('.') < 0 || !host.matches("[a-z0-9._-]+") || host.matches("[0-9.]+")
                || host.equals("localhost.localdomain")) {
            return null;
        }
        return host;
    }

    public int size() {
        return hosts.size();
    }

    /** pageHost may be null. Requests to the site being visited are never blocked. */
    public boolean blocks(String requestHost, String pageHost) {
        if (requestHost == null) return false;
        String host = requestHost.toLowerCase(Locale.ROOT);
        if (pageHost != null && !pageHost.isEmpty()) {
            String page = pageHost.toLowerCase(Locale.ROOT);
            if (page.startsWith("www.")) page = page.substring(4);
            if (host.equals(page) || host.endsWith("." + page)) return false;
        }
        Set<String> set = hosts;
        while (host.indexOf('.') >= 0) {
            if (set.contains(host)) return true;
            host = host.substring(host.indexOf('.') + 1);
        }
        return false;
    }
}
