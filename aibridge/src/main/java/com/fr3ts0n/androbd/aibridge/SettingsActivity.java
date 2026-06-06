package com.fr3ts0n.androbd.aibridge;

import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.PreferenceActivity;

import com.fr3ts0n.androbd.aibridge.core.ReportProfile;
import com.fr3ts0n.androbd.aibridge.core.ReportProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Plugin configuration screen (spec 6.6). Launched on {@code CONFIGURE} and as
 * the app's launcher entry. The report-profile list is populated dynamically
 * from {@link ReportProfiles} so new profiles appear without editing XML.
 */
public class SettingsActivity extends PreferenceActivity
{
    @Override
    @SuppressWarnings("deprecation") // PreferenceActivity matches the framework reference
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.preferences);
        populateProfiles();
    }

    private void populateProfiles()
    {
        ListPreference lp = (ListPreference) findPreference(ConfigStore.PROFILE);
        if (lp == null) return;

        Map<String, ReportProfile> all = ReportProfiles.all();
        List<CharSequence> labels = new ArrayList<>();
        List<CharSequence> values = new ArrayList<>();
        for (ReportProfile p : all.values())
        {
            labels.add(p.name() + " - " + p.description());
            values.add(p.id());
        }
        lp.setEntries(labels.toArray(new CharSequence[0]));
        lp.setEntryValues(values.toArray(new CharSequence[0]));
        if (lp.getValue() == null)
        {
            lp.setValue(ReportProfiles.defaultProfile().id());
        }
    }
}
