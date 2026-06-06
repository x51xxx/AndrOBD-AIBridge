package com.fr3ts0n.androbd.aibridge.sink;

import android.content.Context;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;

/**
 * POSTs the frame/prompt as JSON to a configured agent endpoint (spec 6.5).
 *
 * <p>Parameters (from {@link AiBridgeConfig#sinkParams}):</p>
 * <ul>
 *   <li>{@code http_url} — target URL (required).</li>
 *   <li>{@code http_headers} — optional extra headers, {@code "K:V;K:V"}.</li>
 * </ul>
 */
public class HttpSink implements FrameSink
{
    public static final String ID = "http";

    @Override public String id() { return ID; }

    @Override
    public void deliver(Context context, String payload, AiBridgeConfig config) throws Exception
    {
        String url = config.sinkParam("http_url", "").trim();
        if (url.isEmpty()) throw new IllegalStateException("http_url not configured");

        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try
        {
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            applyHeaders(conn, config.sinkParam("http_headers", ""));

            byte[] body = payload.getBytes(Charset.forName("UTF-8"));
            conn.setFixedLengthStreamingMode(body.length);
            try (OutputStream os = conn.getOutputStream())
            {
                os.write(body);
            }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300)
            {
                throw new java.io.IOException("HTTP " + code);
            }
        }
        finally
        {
            conn.disconnect();
        }
    }

    private static void applyHeaders(HttpURLConnection conn, String spec)
    {
        if (spec == null || spec.trim().isEmpty()) return;
        for (String pair : spec.split(";"))
        {
            int i = pair.indexOf(':');
            if (i > 0)
            {
                conn.setRequestProperty(pair.substring(0, i).trim(),
                                        pair.substring(i + 1).trim());
            }
        }
    }
}
