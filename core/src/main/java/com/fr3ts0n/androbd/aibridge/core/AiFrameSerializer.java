package com.fr3ts0n.androbd.aibridge.core;

/**
 * Single source of truth for turning an {@link AiFrame} into the compact,
 * ASCII-only {@code androbd.ai_frame.v1} JSON string. Reused by the plugin
 * sinks and the UI "Copy AI frame" / "Export JSON" actions so the wire format
 * can never diverge (spec 7 / S7, AGENTS note 3).
 */
public final class AiFrameSerializer
{
    private AiFrameSerializer() {}

    public static String toJson(AiFrame frame)
    {
        return Json.write(frame.toJsonMap());
    }

    /**
     * Wrap the JSON frame in an optional prompt template for LLM sinks. The
     * token {@code {frame}} in the template is replaced by the JSON; an empty
     * template returns the bare JSON.
     */
    public static String toPrompt(AiFrame frame, String promptTemplate)
    {
        String json = toJson(frame);
        if (promptTemplate == null || promptTemplate.trim().isEmpty())
        {
            return json;
        }
        if (promptTemplate.contains("{frame}"))
        {
            return promptTemplate.replace("{frame}", json);
        }
        return promptTemplate + "\n" + json;
    }
}
