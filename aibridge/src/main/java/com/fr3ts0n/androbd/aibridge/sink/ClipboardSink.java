package com.fr3ts0n.androbd.aibridge.sink;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;

/**
 * Copies the frame/prompt to the system clipboard — the minimal MVP sink
 * (spec 6.5, AC7). Must run on a thread with a Looper; the dispatcher posts it
 * to the main thread.
 */
public class ClipboardSink implements FrameSink
{
    public static final String ID = "clipboard";

    @Override public String id() { return ID; }

    @Override
    public void deliver(Context context, String payload, AiBridgeConfig config)
    {
        ClipboardManager cm =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null)
        {
            cm.setPrimaryClip(ClipData.newPlainText("AndrOBD AI frame", payload));
        }
    }
}
