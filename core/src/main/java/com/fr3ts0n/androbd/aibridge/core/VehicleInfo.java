package com.fr3ts0n.androbd.aibridge.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Session-stable vehicle context (spec 6.2 step 3 / schema {@code vehicle}). */
public final class VehicleInfo
{
    public String vin;
    public String protocol;
    public String makeModel;

    public boolean isEmpty()
    {
        return isBlank(vin) && isBlank(protocol) && isBlank(makeModel);
    }

    public Map<String, Object> toJsonMap()
    {
        Map<String, Object> m = new LinkedHashMap<>();
        if (!isBlank(vin)) m.put("vin", vin);
        if (!isBlank(protocol)) m.put("protocol", protocol);
        if (!isBlank(makeModel)) m.put("make_model", makeModel);
        return m;
    }

    private static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
}
