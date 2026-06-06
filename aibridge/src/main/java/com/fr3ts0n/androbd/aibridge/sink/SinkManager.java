package com.fr3ts0n.androbd.aibridge.sink;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;
import com.fr3ts0n.androbd.aibridge.core.AiFrame;
import com.fr3ts0n.androbd.aibridge.core.AiFrameSerializer;

import java.util.Arrays;
import java.util.List;

/**
 * Renders an {@link AiFrame} once and fans it out to every enabled
 * {@link FrameSink}. Network sinks run on a background thread; the clipboard
 * sink is posted to the main thread (it needs a Looper). A failing sink is
 * logged and skipped so the others still deliver (AC7).
 */
public final class SinkManager
{
    private static final String TAG = "AiBridge.Sink";

    private final List<FrameSink> sinks = Arrays.asList(
            new ClipboardSink(),
            new FileSink(),
            new HttpSink(),
            new MqttSink());

    /** Serialize {@code frame} (with prompt template) and dispatch to sinks. */
    public void dispatch(final Context context, AiFrame frame, final AiBridgeConfig config)
    {
        final String payload = AiFrameSerializer.toPrompt(frame, config.promptTemplate);
        for (final FrameSink sink : sinks)
        {
            if (!config.isSinkEnabled(sink.id())) continue;
            if (ClipboardSink.ID.equals(sink.id()))
            {
                new Handler(Looper.getMainLooper()).post(
                        () -> safeDeliver(sink, context, payload, config));
            }
            else
            {
                new Thread(() -> safeDeliver(sink, context, payload, config),
                        "aibridge-sink-" + sink.id()).start();
            }
        }
    }

    private void safeDeliver(FrameSink sink, Context context, String payload,
                             AiBridgeConfig config)
    {
        try
        {
            sink.deliver(context, payload, config);
            Log.d(TAG, "delivered via " + sink.id());
        }
        catch (Exception ex)
        {
            Log.e(TAG, "sink " + sink.id() + " failed", ex);
        }
    }
}
