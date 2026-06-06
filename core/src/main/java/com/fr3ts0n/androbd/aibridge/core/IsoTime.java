package com.fr3ts0n.androbd.aibridge.core;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Formats epoch millis as an ISO-8601 UTC timestamp
 * ({@code yyyy-MM-dd'T'HH:mm:ss'Z'}) for the frame's {@code captured_at}.
 * Uses {@link SimpleDateFormat} to stay compatible with all Android API levels
 * (no {@code java.time} desugaring required).
 */
public final class IsoTime
{
    private IsoTime() {}

    public static String format(long epochMs)
    {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(epochMs));
    }
}
