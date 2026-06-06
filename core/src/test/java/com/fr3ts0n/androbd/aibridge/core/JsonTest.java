package com.fr3ts0n.androbd.aibridge.core;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonTest
{
    @Test void integralNumbersHaveNoDecimalPoint()
    {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("a", 820.0);
        m.put("b", 2.3);
        assertEquals("{\"a\":820,\"b\":2.3}", Json.write(m));
    }

    @Test void nullFieldsAreOmitted()
    {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("a", 1);
        m.put("b", null);
        assertEquals("{\"a\":1}", Json.write(m));
    }

    @Test void nonAsciiIsEscaped()
    {
        // degree sign must never appear literally (schema: ASCII only)
        assertEquals("\"\\u00b0C\"", Json.write("°C"));
    }

    @Test void nanAndInfinityBecomeNull()
    {
        assertEquals("null", Json.write(Double.NaN));
        assertEquals("null", Json.write(Double.POSITIVE_INFINITY));
    }
}
