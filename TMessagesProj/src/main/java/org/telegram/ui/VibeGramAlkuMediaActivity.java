package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import java.util.ArrayList;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.VibeGramAdvanced;
import org.telegram.messenger.VibeGramEqualizer;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.VoiceLive.VoiceLive;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.utils.recorder.audio.AudioRecordingSession;
import org.telegram.utils.recorder.round.RoundVideoSession;

/** AlkuGram-inspired settings, wired to native VibeGram engines and the ported music equalizer. */
public final class VibeGramAlkuMediaActivity extends UniversalFragment {
    private static SharedPreferences glass() { return ApplicationLoader.applicationContext.getSharedPreferences("vibegram_glass", Context.MODE_PRIVATE); }
    @Override protected CharSequence getTitle() { return "AlkuGram Media & Glass"; }
    @Override public void onResume() { super.onResume(); if (listView != null && listView.adapter != null) listView.adapter.update(false); }
    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader("Liquid Glass"));
        items.add(UItem.asCheck(1, "Liquid Glass / Brechung").setChecked(LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS)));
        items.add(UItem.asCheck(2, "Unschärfe hinter Chat-Panels").setChecked(LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR)));
        items.add(UItem.asCheck(3, "iOS-Bottom-Sheets").setChecked(VibeGramAdvanced.enabled("alku_rounded_sheets")));
        if (VibeGramAdvanced.enabled("alku_rounded_sheets")) {
            items.add(UItem.asCheck(4, "Kontur der Bottom-Sheets").setChecked(VibeGramAdvanced.enabled("alku_sheet_border")));
            items.add(UItem.asHeader("Deckkraft der Bottom-Sheets"));
            items.add(UItem.asIntSlideView(1, 50, glass().getInt("sheet_opacity", 100), 100, v -> v + "%", v -> glass().edit().putInt("sheet_opacity", v).apply()));
        }
        items.add(UItem.asShadow("Deckkraft und Kontur gelten für neue iOS-Bottom-Sheets, nicht für alle Glasflächen. Native Brechung hängt vom Gerät ab."));
        items.add(UItem.asHeader("Sprache"));
        items.add(UItem.asCheck(5, "Live-Text während Sprachaufnahme").setChecked(VoiceLive.isEnabled()));
        if (VoiceLive.isEnabled()) items.add(UItem.asCheck(6, "Live-Text im Eingabefeld").setChecked(VoiceLive.isFieldMode()));
        items.add(UItem.asCheck(7, "Audio-Recorder V2").setChecked(MediaController.shouldUseAudioRecorderV2(currentAccount)));
        items.add(UItem.asCheck(8, "RNNoise bei Sprachaufnahme").setChecked(SharedSettings.audioRecorderNoiseSuppression.get() == AudioRecordingSession.NoiseSuppression.RNNOISE).setEnabled(MediaController.shouldUseAudioRecorderV2(currentAccount)));
        items.add(UItem.asShadow("Live-Text benötigt verfügbare lokale Sprachmodelle. RNNoise wirkt auf neue V2-Aufnahmen, nicht auf Wiedergabe."));
        items.add(UItem.asHeader("Musik"));
        items.add(UItem.asCheck(9, "10-Band-Equalizer").setChecked(VibeGramEqualizer.isEnabled()));
        items.add(UItem.asCheck(10, "Profilmusik: Antippen für Play/Pause").setChecked(VibeGramAdvanced.enabled("alku_profile_music_tap")));
        items.add(UItem.asShadow("Profilmusik: erster Tipp öffnet den Player, weitere Tipps pausieren oder setzen fort; lange drücken öffnet den Player. Equalizer wirkt auf Musik, nicht auf Sprache."));
        if (VibeGramEqualizer.isEnabled()) {
            int i = 0;
            for (VibeGramEqualizer.Preset preset : VibeGramEqualizer.PRESETS) items.add(UItem.asCheck(100+i++, preset.title()).setChecked(preset.id.equals(VibeGramEqualizer.getPresetId())));
            float[] gains = VibeGramEqualizer.getGains();
            for (int band = 0; band < gains.length; band++) {
                final int b = band;
                items.add(UItem.asHeader(VibeGramEqualizer.frequencyLabel(b) + " Hz"));
                items.add(UItem.asIntSlideView(1, -12, Math.round(gains[b]), 12, v -> v + " dB", v -> VibeGramEqualizer.setGain(b, v)));
            }
        }
        items.add(UItem.asHeader("Kamera – Videonachrichten"));
        items.add(UItem.asButton(11, "Auflösung, FPS, Bitrate & Kameraqualität"));
        items.add(UItem.asShadow("Öffnet die native Kamera-Konfiguration für runde Videonachrichten. 60 FPS abhängig von der Kamera."));
    }
    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        switch(item.id) {
            case 1: LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS); break;
            case 2: LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR); break;
            case 3: toggle("alku_rounded_sheets"); break;
            case 4: toggle("alku_sheet_border"); break;
            case 5: VoiceLive.setEnabled(!VoiceLive.isEnabled()); break;
            case 6: VoiceLive.setFieldMode(!VoiceLive.isFieldMode()); break;
            case 7: SharedSettings.audioRecorderV2Enabled.set(!MediaController.shouldUseAudioRecorderV2(currentAccount)); break;
            case 8:
                if (!MediaController.shouldUseAudioRecorderV2(currentAccount)) return;
                SharedSettings.audioRecorderNoiseSuppression.set(SharedSettings.audioRecorderNoiseSuppression.get() == AudioRecordingSession.NoiseSuppression.RNNOISE ? AudioRecordingSession.NoiseSuppression.DISABLED : AudioRecordingSession.NoiseSuppression.RNNOISE); break;
            case 9: VibeGramEqualizer.setEnabled(!VibeGramEqualizer.isEnabled()); break;
            case 10: toggle("alku_profile_music_tap"); break;
            case 11:
                RoundVideoSettingsActivity f = new RoundVideoSettingsActivity();
                f.setCurrentAccount(currentAccount);
                presentFragment(f); return;
            default:
                int i = item.id - 100;
                if (i < 0 || i >= VibeGramEqualizer.PRESETS.length) return;
                VibeGramEqualizer.applyPreset(VibeGramEqualizer.PRESETS[i]); break;
        }
        listView.adapter.update(false);
    }
    private void toggle(String key) { VibeGramAdvanced.set(key, !VibeGramAdvanced.enabled(key)); }
    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) { return false; }
}
