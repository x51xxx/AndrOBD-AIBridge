package com.fr3ts0n.androbd.aibridge;

import com.fr3ts0n.androbd.aibridge.core.AiFrame;

/**
 * Holds the most recently built {@link AiFrame} so the {@link FrameViewActivity}
 * can render the table and offer Copy / Export without rebuilding it. Updated by
 * the plugin on every capture (manual ACTION or periodic).
 */
public final class FrameStore
{
    private static volatile AiFrame latest;

    private FrameStore() {}

    public static void set(AiFrame frame) { latest = frame; }

    public static AiFrame latest() { return latest; }
}
