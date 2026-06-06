package com.fr3ts0n.androbd.aibridge;

/**
 * Broadcast receiver that wakes the {@link AiBridgePlugin} service when the
 * host broadcasts {@code IDENTIFY}. Mirrors the reference plugins: the base
 * class forwards the intent to the named service.
 */
public class PluginReceiver extends com.fr3ts0n.androbd.plugin.PluginReceiver
{
    @Override
    @SuppressWarnings("rawtypes") // base framework method returns a raw Class
    public Class getPluginClass()
    {
        return AiBridgePlugin.class;
    }
}
