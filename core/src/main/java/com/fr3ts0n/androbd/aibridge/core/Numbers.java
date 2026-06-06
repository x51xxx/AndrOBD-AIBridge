package com.fr3ts0n.androbd.aibridge.core;

/** Small numeric helpers used by collection and aggregation. */
public final class Numbers
{
    private Numbers() {}

    /**
     * Round {@code value} to {@code decimals} fractional digits.
     * Used to keep AI-frame values compact (token budgeting).
     */
    public static double round(double value, int decimals)
    {
        if (Double.isNaN(value) || Double.isInfinite(value)) return value;
        if (decimals <= 0)
        {
            return Math.rint(value);
        }
        double factor = Math.pow(10, decimals);
        return Math.rint(value * factor) / factor;
    }

    /**
     * Parse the leading numeric portion of an OBD value string.
     *
     * <p>AndrOBD's {@code DATA} updates carry a textual value that may include
     * the unit or other trailing text (e.g. {@code "2450"}, {@code "92 degC"},
     * {@code "13.8 V"}). We extract the first signed/decimal/scientific number.
     * Returns {@link Double#NaN} when no number can be parsed (e.g. VIN, DTC
     * text, "----").</p>
     */
    public static double parseLeadingNumber(String text)
    {
        if (text == null) return Double.NaN;
        int n = text.length();
        int i = 0;
        // skip leading whitespace
        while (i < n && Character.isWhitespace(text.charAt(i))) i++;
        int start = i;
        // optional sign
        if (i < n && (text.charAt(i) == '+' || text.charAt(i) == '-')) i++;
        boolean digits = false;
        while (i < n && Character.isDigit(text.charAt(i))) { i++; digits = true; }
        if (i < n && text.charAt(i) == '.')
        {
            i++;
            while (i < n && Character.isDigit(text.charAt(i))) { i++; digits = true; }
        }
        // optional exponent
        if (digits && i < n && (text.charAt(i) == 'e' || text.charAt(i) == 'E'))
        {
            int save = i;
            i++;
            if (i < n && (text.charAt(i) == '+' || text.charAt(i) == '-')) i++;
            boolean expDigits = false;
            while (i < n && Character.isDigit(text.charAt(i))) { i++; expDigits = true; }
            if (!expDigits) i = save; // not a real exponent, back off
        }
        if (!digits) return Double.NaN;
        try
        {
            return Double.parseDouble(text.substring(start, i));
        }
        catch (NumberFormatException ex)
        {
            return Double.NaN;
        }
    }
}
