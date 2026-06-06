package com.fr3ts0n.androbd.aibridge.sink;

import android.content.Context;

import com.fr3ts0n.androbd.aibridge.core.AiBridgeConfig;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

/**
 * Publishes the frame to an MQTT topic (spec 6.5), reusing the same client the
 * reference MqttPublisher uses.
 *
 * <p>Parameters: {@code mqtt_url} (e.g. {@code tcp://host:1883}),
 * {@code mqtt_topic}, optional {@code mqtt_username} / {@code mqtt_password}.</p>
 */
public class MqttSink implements FrameSink
{
    public static final String ID = "mqtt";

    @Override public String id() { return ID; }

    @Override
    public void deliver(Context context, String payload, AiBridgeConfig config) throws Exception
    {
        String url = config.sinkParam("mqtt_url", "").trim();
        String topic = config.sinkParam("mqtt_topic", "AndrOBD/ai_frame").trim();
        if (url.isEmpty()) throw new IllegalStateException("mqtt_url not configured");

        MqttClient client = new MqttClient(url, MqttClient.generateClientId(),
                new MemoryPersistence());
        try
        {
            MqttConnectOptions opts = new MqttConnectOptions();
            opts.setConnectionTimeout(10);
            String user = config.sinkParam("mqtt_username", "");
            if (!user.trim().isEmpty())
            {
                opts.setUserName(user);
                opts.setPassword(config.sinkParam("mqtt_password", "").toCharArray());
            }
            client.connect(opts);
            client.publish(topic, payload.getBytes(), 0, false);
        }
        finally
        {
            try { client.disconnect(); } catch (Exception ignored) {}
        }
    }
}
