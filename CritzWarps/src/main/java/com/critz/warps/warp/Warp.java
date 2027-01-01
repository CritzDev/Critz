package com.critz.warps.warp;

import com.critz.warps.config.LocationData;

public record Warp(String name, String displayName, String description, String icon,
                   boolean permissionRequired, LocationData location) {

    public String permission() {
        return "critzwarps.warp." + name;
    }

    public Warp withDisplayName(String value) {
        return new Warp(name, value, description, icon, permissionRequired, location);
    }

    public Warp withDescription(String value) {
        return new Warp(name, displayName, value, icon, permissionRequired, location);
    }

    public Warp withIcon(String value) {
        return new Warp(name, displayName, description, value, permissionRequired, location);
    }

    public Warp withPermissionRequired(boolean value) {
        return new Warp(name, displayName, description, icon, value, location);
    }

    public Warp withLocation(LocationData value) {
        return new Warp(name, displayName, description, icon, permissionRequired, value);
    }
}
