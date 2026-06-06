package com.fr3ts0n.androbd.aibridge.core;

/**
 * Semantic grouping of signals inside the AI frame's {@code signals} object.
 *
 * <p>The JSON key is the lowercase, ASCII group name used in the
 * {@code androbd.ai_frame.v1} schema (e.g. {@code "engine"}, {@code "fuel"},
 * {@code "transmission"}). Groups keep the frame readable for the LLM and make
 * preset selection straightforward.</p>
 */
public enum SignalGroup
{
    ENGINE("engine"),
    FUEL("fuel"),
    TRANSMISSION("transmission"),
    ELECTRICAL("electrical"),
    EMISSIONS("emissions"),
    OTHER("other");

    private final String jsonKey;

    SignalGroup(String jsonKey)
    {
        this.jsonKey = jsonKey;
    }

    public String jsonKey()
    {
        return jsonKey;
    }
}
