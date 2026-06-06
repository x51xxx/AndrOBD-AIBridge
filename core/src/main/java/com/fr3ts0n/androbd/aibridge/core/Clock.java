package com.fr3ts0n.androbd.aibridge.core;

/** Pluggable time source so collection/aggregation is unit-testable. */
public interface Clock
{
    long nowMs();

    Clock SYSTEM = System::currentTimeMillis;
}
