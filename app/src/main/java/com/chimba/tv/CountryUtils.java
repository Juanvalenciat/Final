package com.chimba.tv;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Helpers for country metadata supplied by extended M3U playlists. */
public final class CountryUtils {
    private static final Locale SPANISH = new Locale("es");
    private static final Locale ENGLISH = Locale.ENGLISH;
    private static final Map<String, String> ALIASES = new HashMap<>();

    static {
        ALIASES.put("USA", "US");
        ALIASES.put("UNITED STATES", "US");
        ALIASES.put("UNITED STATES OF AMERICA", "US");
        ALIASES.put("U S A", "US");
        ALIASES.put("UK", "GB");
        ALIASES.put("UNITED KINGDOM", "GB");
        ALIASES.put("GREAT BRITAIN", "GB");
        ALIASES.put("ENGLAND", "GB");
        ALIASES.put("SOUTH KOREA", "KR");
        ALIASES.put("KOREA REPUBLIC OF", "KR");
        ALIASES.put("NORTH KOREA", "KP");
        ALIASES.put("RUSSIA", "RU");
        ALIASES.put("RUSSIAN FEDERATION", "RU");
        ALIASES.put("CZECH REPUBLIC", "CZ");
        ALIASES.put("CZECHIA", "CZ");
        ALIASES.put("BOLIVIA", "BO");
        ALIASES.put("VENEZUELA", "VE");
        ALIASES.put("IRAN", "IR");
        ALIASES.put("SYRIA", "SY");
        ALIASES.put("TAIWAN", "TW");
        ALIASES.put("HONG KONG", "HK");
        ALIASES.put("MACAU", "MO");
        ALIASES.put("PALESTINE", "PS");
        ALIASES.put("VIETNAM", "VN");
        ALIASES.put("IVORY COAST", "CI");
        ALIASES.put("COTE D IVOIRE", "CI");
        ALIASES.put("BOSNIA HERZEGOVINA", "BA");
        ALIASES.put("NORTH MACEDONIA", "MK");
        ALIASES.put("TANZANIA", "TZ");
        ALIASES.put("MOLDOVA", "MD");
        ALIASES.put("BRUNEI", "BN");
        ALIASES.put("LAOS", "LA");
        ALIASES.put("SWAZILAND", "SZ");
        ALIASES.put("TURKEY", "TR");
        ALIASES.put("TURKIYE", "TR");
    }

    private CountryUtils() { }

    public static String normalizeCountryCode(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String[] parts = raw.trim().split("[,;/|]");
        for (String part : parts) {
            String candidate = normalizeText(part);
            if (candidate.isEmpty()) continue;

            String alias = ALIASES.get(candidate);
            if (alias != null) return alias;

            if (candidate.length() == 2) {
                String code = candidate.toUpperCase(Locale.ROOT);
                for (String iso : Locale.getISOCountries()) {
                    if (iso.equalsIgnoreCase(code)) return code;
                }
            }

            for (String iso : Locale.getISOCountries()) {
                Locale country = new Locale("", iso);
                try {
                    if (country.getISO3Country().equalsIgnoreCase(candidate)) return iso;
                } catch (Exception ignored) { }
                if (normalizeText(country.getDisplayCountry(ENGLISH)).equals(candidate)
                        || normalizeText(country.getDisplayCountry(SPANISH)).equals(candidate)) {
                    return iso;
                }
            }
        }
        return "";
    }

    private static String normalizeText(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return normalized;
    }

    public static String countryName(String countryCode) {
        String code = normalizeCountryCode(countryCode);
        if (code.isEmpty()) return "País no identificado";
        String name = new Locale("", code).getDisplayCountry(SPANISH);
        return name == null || name.trim().isEmpty() ? code : name;
    }

    public static String flagEmoji(String countryCode) {
        String code = normalizeCountryCode(countryCode);
        if (code.length() != 2) return "🌐";
        char first = code.charAt(0);
        char second = code.charAt(1);
        if (first < 'A' || first > 'Z' || second < 'A' || second > 'Z') return "🌐";
        StringBuilder flag = new StringBuilder();
        flag.appendCodePoint(0x1F1E6 + first - 'A');
        flag.appendCodePoint(0x1F1E6 + second - 'A');
        return flag.toString();
    }
}
