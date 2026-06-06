package com.fr3ts0n.androbd.aibridge;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;
import com.fr3ts0n.androbd.aibridge.core.AiFrame;
import com.fr3ts0n.androbd.aibridge.core.AiFrameSerializer;
import com.fr3ts0n.androbd.aibridge.core.FrameTable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * In-plugin table view (spec S6) plus "Copy AI frame" / "Export JSON" / "Export
 * CSV" actions (spec S7). Everything reuses the shared {@link FrameTable} /
 * {@link AiFrameSerializer}, so the on-screen table, the clipboard and the
 * exported files are always consistent with the JSON frame the sinks emit.
 *
 * <p>Built programmatically to keep the plugin free of extra layout resources.</p>
 */
public class FrameViewActivity extends Activity
{
    private TextView tableView;
    private AiFrame frame;

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
        refresh();
    }

    private View buildUi()
    {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(button("Generate", v -> refresh()));
        bar.addView(button("Copy frame", v -> copyFrame()));
        bar.addView(button("Export JSON", v -> exportJson()));
        bar.addView(button("Export CSV", v -> exportCsv()));
        root.addView(bar);

        tableView = new TextView(this);
        tableView.setTypeface(Typeface.MONOSPACE);
        tableView.setTextIsSelectable(true);
        tableView.setPadding(16, 16, 16, 16);

        ScrollView vScroll = new ScrollView(this);
        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.addView(tableView);
        vScroll.addView(hScroll);
        root.addView(vScroll);
        return root;
    }

    private Button button(String label, View.OnClickListener l)
    {
        Button b = new Button(this);
        b.setText(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    /** Capture a fresh frame from the running plugin, or show the last stored. */
    private void refresh()
    {
        AiBridgePlugin plugin = AiBridgePlugin.peek();
        frame = (plugin != null) ? plugin.buildFrame() : FrameStore.latest();
        if (frame == null)
        {
            tableView.setText("No data yet. Start an OBD session in AndrOBD with "
                    + "the AIBridge plugin enabled, then press Generate.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(FrameTable.of(frame).toPlainText());
        if (!frame.notes.isEmpty())
        {
            sb.append('\n');
            for (String note : frame.notes) sb.append(note).append('\n');
        }
        tableView.setText(sb.toString());
    }

    private AiBridgeConfig config()
    {
        AiBridgePlugin plugin = AiBridgePlugin.peek();
        return plugin != null ? plugin.currentConfig() : new AiBridgeConfig();
    }

    private void copyFrame()
    {
        if (frame == null) { toast("Nothing to copy"); return; }
        String payload = AiFrameSerializer.toPrompt(frame, config().promptTemplate);
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null)
        {
            cm.setPrimaryClip(ClipData.newPlainText("AndrOBD AI frame", payload));
            toast("AI frame copied");
        }
    }

    private void exportJson()
    {
        if (frame == null) { toast("Nothing to export"); return; }
        write("ai_frame_", ".json", AiFrameSerializer.toJson(frame));
    }

    private void exportCsv()
    {
        if (frame == null) { toast("Nothing to export"); return; }
        write("ai_table_", ".csv", FrameTable.of(frame).toCsv());
    }

    private void write(String prefix, String ext, String content)
    {
        try
        {
            File dir = new File(getExternalFilesDir(null), "ai");
            if (!dir.exists() && !dir.mkdirs()) throw new Exception("mkdir failed");
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT)
                    .format(new Date());
            File out = new File(dir, prefix + stamp + ext);
            try (Writer w = new OutputStreamWriter(
                    new FileOutputStream(out), Charset.forName("UTF-8")))
            {
                w.write(content);
            }
            toast("Saved " + out.getName());
        }
        catch (Exception ex)
        {
            toast("Export failed: " + ex.getMessage());
        }
    }

    private void toast(String msg)
    {
        Toast t = Toast.makeText(this, msg, Toast.LENGTH_SHORT);
        t.setGravity(Gravity.CENTER, 0, 0);
        t.show();
    }
}
