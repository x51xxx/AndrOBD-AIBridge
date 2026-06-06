package com.fr3ts0n.androbd.aibridge.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Tabular view of an {@link AiFrame} (spec S6/S7): a sorted list of rows with
 * {@code Description | Value | Unit | min | max | mean} (plus group and sample
 * count), rendered either as an aligned plain-text table (for the in-plugin
 * table view) or as CSV.
 *
 * <p>It is built from the same {@link AiFrame} the JSON serializer uses, so the
 * table, the "Copy AI frame" / "Export JSON" actions and any sink can never show
 * divergent numbers (AGENTS note 3 / shared serializer).</p>
 */
public final class FrameTable
{
    /** One signal row. */
    public static final class Row
    {
        public final SignalGroup group;
        public final String key;
        public final String description;
        public final double last;
        public final double min;
        public final double max;
        public final double mean;
        public final String unit;
        public final int n;

        Row(SignalAggregate a)
        {
            this.group = a.group();
            this.key = a.key();
            this.description = (a.description() == null || a.description().isEmpty())
                    ? a.key() : a.description();
            this.last = a.last;
            this.min = a.min;
            this.max = a.max;
            this.mean = a.mean;
            this.unit = a.unit() == null ? "" : a.unit();
            this.n = a.n;
        }
    }

    private final List<Row> rows;
    private final int decimals;

    private FrameTable(List<Row> rows, int decimals)
    {
        this.rows = rows;
        this.decimals = decimals;
    }

    public List<Row> rows() { return rows; }

    /**
     * Build a table from a frame. Rows are ordered by group (as they appear in
     * the frame) then by signal key, matching the frame's own ordering.
     */
    public static FrameTable of(AiFrame frame)
    {
        List<Row> rows = new ArrayList<>();
        for (Map<String, SignalAggregate> group : frame.signals.values())
        {
            for (SignalAggregate a : group.values())
            {
                rows.add(new Row(a));
            }
        }
        return new FrameTable(rows, frame.rounding);
    }

    /** Aligned, monospaced text table for the in-plugin view / clipboard. */
    public String toPlainText()
    {
        String[] headers = { "GROUP", "SIGNAL", "VALUE", "UNIT", "MIN", "MAX", "MEAN", "N" };
        List<String[]> table = new ArrayList<>();
        table.add(headers);
        for (Row r : rows)
        {
            table.add(new String[]{
                    r.group.jsonKey(),
                    r.description,
                    num(r.last),
                    r.unit,
                    num(r.min),
                    num(r.max),
                    num(r.mean),
                    Integer.toString(r.n)
            });
        }
        int cols = headers.length;
        int[] widths = new int[cols];
        for (String[] line : table)
        {
            for (int c = 0; c < cols; c++)
            {
                widths[c] = Math.max(widths[c], line[c].length());
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < table.size(); i++)
        {
            String[] line = table.get(i);
            for (int c = 0; c < cols; c++)
            {
                if (c > 0) sb.append("  ");
                sb.append(pad(line[c], widths[c]));
            }
            sb.append('\n');
            if (i == 0) // underline header
            {
                for (int c = 0; c < cols; c++)
                {
                    if (c > 0) sb.append("  ");
                    sb.append(repeat('-', widths[c]));
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    /** CSV rendering (comma separated, values quoted when needed). */
    public String toCsv()
    {
        StringBuilder sb = new StringBuilder();
        sb.append("group,signal,value,unit,min,max,mean,n\n");
        for (Row r : rows)
        {
            sb.append(csv(r.group.jsonKey())).append(',')
              .append(csv(r.description)).append(',')
              .append(num(r.last)).append(',')
              .append(csv(r.unit)).append(',')
              .append(num(r.min)).append(',')
              .append(num(r.max)).append(',')
              .append(num(r.mean)).append(',')
              .append(r.n).append('\n');
        }
        return sb.toString();
    }

    private String num(double v)
    {
        double r = Numbers.round(v, decimals);
        if (r == Math.rint(r) && Math.abs(r) < 1e15) return Long.toString((long) r);
        return Double.toString(r);
    }

    private static String csv(String s)
    {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n"))
        {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static String pad(String s, int w)
    {
        StringBuilder b = new StringBuilder(s);
        while (b.length() < w) b.append(' ');
        return b.toString();
    }

    private static String repeat(char c, int n)
    {
        StringBuilder b = new StringBuilder(n);
        for (int i = 0; i < n; i++) b.append(c);
        return b.toString();
    }
}
