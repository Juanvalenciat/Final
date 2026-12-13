package com.chimba.tv;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parser for standard extended M3U playlists. */
public final class M3uParser {
    private static final Pattern ATTRIBUTE = Pattern.compile("([\\w-]+)=\"([^\"]*)\"");

    private M3uParser() { }

    public static List<Channel> parse(InputStream input) throws IOException {
        return parse(input, "Lista");
    }

    public static List<Channel> parse(InputStream input, String sourceName) throws IOException {
        List<Channel> channels = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8), 64 * 1024)) {
            String line;
            String name = null;
            String group = "Otros";
            String logo = "";
            String country = "";
            boolean waitingForUrl = false;

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                if (line.startsWith("#EXTINF:")) {
                    name = extractDisplayName(line);
                    group = extractAttribute(line, "group-title");
                    logo = extractAttribute(line, "tvg-logo");
                    country = extractAttribute(line, "tvg-country");
                    if (country == null || country.trim().isEmpty()) country = extractAttribute(line, "country");
                    String tvgName = extractAttribute(line, "tvg-name");
                    if (name == null || name.trim().isEmpty()) name = tvgName;
                    if (group == null || group.trim().isEmpty()) group = "Otros";
                    if (logo == null) logo = "";
                    waitingForUrl = true;
                    continue;
                }

                if (line.startsWith("#EXTGRP:")) {
                    String extGroup = line.substring("#EXTGRP:".length()).trim();
                    if (!extGroup.isEmpty()) group = extGroup;
                    continue;
                }

                // Ignore other playlist directives (EXTVLCOPT, KODIPROP, etc.).
                if (line.startsWith("#")) continue;

                if (waitingForUrl && (line.startsWith("http://") || line.startsWith("https://"))) {
                    channels.add(new Channel(name, line, group, logo, sourceName, country));
                    waitingForUrl = false;
                    name = null;
                    group = "Otros";
                    logo = "";
                    country = "";
                }
            }
        }
        return channels;
    }

    private static String extractAttribute(String line, String attributeName) {
        Matcher matcher = ATTRIBUTE.matcher(line);
        while (matcher.find()) {
            if (attributeName.equalsIgnoreCase(matcher.group(1))) return matcher.group(2);
        }
        return null;
    }

    private static String extractDisplayName(String line) {
        boolean inQuotes = false;
        int comma = -1;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') inQuotes = !inQuotes;
            else if (c == ',' && !inQuotes) { comma = i; break; }
        }
        if (comma >= 0 && comma + 1 < line.length()) return line.substring(comma + 1).trim();
        return null;
    }
}
