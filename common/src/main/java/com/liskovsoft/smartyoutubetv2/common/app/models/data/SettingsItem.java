package com.liskovsoft.smartyoutubetv2.common.app.models.data;

public class SettingsItem {
    public final String title;
    public final Runnable onClick;
    public int imageResId;
    /** MOD: short text for the YouTube TV like details panel */
    public String description;

    public SettingsItem(String title, Runnable onClick) {
        this(title, onClick, -1);
    }

    public SettingsItem(String title, Runnable onClick, int imageResId) {
        this.title = title;
        this.onClick = onClick;
        this.imageResId = imageResId;
    }

    public SettingsItem withDescription(String description) {
        this.description = description;
        return this;
    }
}
