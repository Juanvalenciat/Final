package com.chimba.tv;

public class Channel {
    public final String name;
    public final String url;
    public final String group;
    public final String logo;
    public final String sourceName;
    public final String countryCode;

    public Channel(String name, String url, String group, String logo) {
        this(name, url, group, logo, "Lista", "");
    }

    public Channel(String name, String url, String group, String logo, String sourceName) {
        this(name, url, group, logo, sourceName, "");
    }

    public Channel(String name, String url, String group, String logo,
                   String sourceName, String countryCode) {
        this.name = name == null || name.trim().isEmpty() ? "Canal sin nombre" : name.trim();
        this.url = url == null ? "" : url.trim();
        this.group = group == null || group.trim().isEmpty() ? "Otros" : group.trim();
        this.logo = logo == null ? "" : logo.trim();
        this.sourceName = sourceName == null ? "Lista" : sourceName;
        this.countryCode = CountryUtils.normalizeCountryCode(countryCode);
    }
}
