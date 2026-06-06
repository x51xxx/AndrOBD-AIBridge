package com.fr3ts0n.androbd.aibridge.sink;

import android.content.Context;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;

/**
 * An output destination for a serialized AI frame / prompt (spec 6.5).
 * Implementations must be side-effect free unless their id is enabled in the
 * active {@link AiBridgeConfig}.
 */
public interface FrameSink
{
    /** Stable id matching {@link AiBridgeConfig#enabledSinks} (e.g. "clipboard"). */
    String id();

    /**
     * Deliver the already-rendered payload (JSON frame or prompt-wrapped JSON).
     *
     * @throws Exception on delivery failure; the caller logs and continues so
     *         one failing sink never blocks the others.
     */
    void deliver(Context context, String payload, AiBridgeConfig config) throws Exception;
}
