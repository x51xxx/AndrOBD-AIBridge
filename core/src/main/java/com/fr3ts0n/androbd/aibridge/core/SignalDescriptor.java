package com.fr3ts0n.androbd.aibridge.core;

/**
 * Static metadata for a known signal, built from the host {@code DATALIST}
 * (spec 6.2 step 1): the registry of {@code Name -> {Description, Units}}
 * resolved to a canonical key and group.
 */
public final class SignalDescriptor
{
    /** Canonical key (e.g. {@code RPM}); equals the raw name when unresolved. */
    public final String key;
    /** Original mnemonic as sent by the host. */
    public final String rawName;
    public final String description;
    public final String unit;
    public final SignalGroup group;

    public SignalDescriptor(String key, String rawName, String description,
                            String unit, SignalGroup group)
    {
        this.key = key;
        this.rawName = rawName;
        this.description = description;
        this.unit = unit;
        this.group = group;
    }
}
