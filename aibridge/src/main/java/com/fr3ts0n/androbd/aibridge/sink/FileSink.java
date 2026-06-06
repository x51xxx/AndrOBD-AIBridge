package com.fr3ts0n.androbd.aibridge.sink;

import android.content.Context;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Writes the frame as a timestamped JSON file under
 * {@code <app-files>/ai/} (spec 6.5, by analogy with AndrOBD's {@code /csv/}).
 */
public class FileSink implements FrameSink
{
    public static final String ID = "file";

    @Override public String id() { return ID; }

    @Override
    public void deliver(Context context, String payload, AiBridgeConfig config) throws Exception
    {
        File dir = new File(context.getExternalFilesDir(null), "ai");
        if (!dir.exists() && !dir.mkdirs())
        {
            throw new java.io.IOException("cannot create " + dir);
        }
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date());
        File out = new File(dir, "ai_frame_" + stamp + ".json");
        try (Writer w = new OutputStreamWriter(
                new FileOutputStream(out), Charset.forName("US-ASCII")))
        {
            w.write(payload);
        }
    }
}
