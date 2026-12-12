// Adapted from Alkugram/android (GPL-2.0), commit 6a4c00051e20eefc26204e7f87bd919786d56a17.
package org.telegram.ui.Components;

import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;

import org.telegram.messenger.VibeGramEqualizer;

import java.nio.ByteBuffer;

/** AlkuGram: ExoPlayer audio processors for the music equalizer. */
public final class VibeGramAudioProcessors {

    private VibeGramAudioProcessors() {
    }

    /** 10 peaking biquads per channel (RBJ cookbook, Q≈1.41 — one octave), with headroom against clipping. */
    public static final class Equalizer extends BaseAudioProcessor {

        private int channels, sampleRate;
        private int appliedVersion = -1;
        private boolean active;
        private final int bands = VibeGramEqualizer.FREQUENCIES.length;
        private final double[] b0 = new double[bands], b1 = new double[bands], b2 = new double[bands], a1 = new double[bands], a2 = new double[bands];
        private double[][] z1, z2;
        private double preGain = 1;

        @Override
        protected AudioFormat onConfigure(AudioFormat inputAudioFormat) throws UnhandledAudioFormatException {
            if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount < 1) {
                return AudioFormat.NOT_SET;
            }
            return inputAudioFormat;
        }

        @Override
        protected void onFlush() {
            channels = inputAudioFormat.channelCount;
            sampleRate = inputAudioFormat.sampleRate;
            z1 = new double[Math.max(channels, 1)][bands];
            z2 = new double[Math.max(channels, 1)][bands];
            appliedVersion = -1;
        }

        @Override
        protected void onReset() {
            z1 = z2 = null;
        }

        private void updateFilters() {
            final int v = VibeGramEqualizer.getVersion();
            if (v == appliedVersion) return;
            appliedVersion = v;
            active = VibeGramEqualizer.isEnabled();
            if (z1 != null) for (double[] state : z1) java.util.Arrays.fill(state, 0d);
            if (z2 != null) for (double[] state : z2) java.util.Arrays.fill(state, 0d);
            if (!active || sampleRate <= 0) { active = false; return; }
            final float[] gains = VibeGramEqualizer.getGains();
            float maxBoost = 0;
            boolean any = false;
            for (int i = 0; i < bands; i++) {
                maxBoost = Math.max(maxBoost, gains[i]);
                any |= gains[i] != 0;
                final double f = Math.min(VibeGramEqualizer.FREQUENCIES[i], sampleRate * 0.45);
                final double a = Math.pow(10, gains[i] / 40.0);
                final double w = 2 * Math.PI * f / sampleRate;
                final double alpha = Math.sin(w) / (2 * 1.41);
                final double cos = Math.cos(w);
                final double a0 = 1 + alpha / a;
                b0[i] = (1 + alpha * a) / a0;
                b1[i] = (-2 * cos) / a0;
                b2[i] = (1 - alpha * a) / a0;
                a1[i] = (-2 * cos) / a0;
                a2[i] = (1 - alpha / a) / a0;
            }
            active = any;
            preGain = Math.pow(10, -maxBoost * 0.6 / 20.0);
        }

        @Override
        public void queueInput(ByteBuffer input) {
            final int remaining = input.remaining();
            if (remaining == 0) return;
            updateFilters();
            final ByteBuffer out = replaceOutputBuffer(remaining).order(java.nio.ByteOrder.nativeOrder());
            input.order(java.nio.ByteOrder.nativeOrder());
            if (!active || channels <= 0 || z1 == null) {
                out.put(input);
                out.flip();
                return;
            }
            final int frames = remaining / (2 * channels);
            for (int n = 0; n < frames; n++) {
                for (int ch = 0; ch < channels; ch++) {
                    double x = input.getShort() * preGain;
                    final double[] s1 = z1[ch], s2 = z2[ch];
                    for (int i = 0; i < bands; i++) {
                        final double y = b0[i] * x + s1[i];
                        s1[i] = b1[i] * x - a1[i] * y + s2[i];
                        s2[i] = b2[i] * x - a2[i] * y;
                        x = y;
                    }
                    out.putShort((short) Math.max(-32768, Math.min(32767, Math.round(x))));
                }
            }
            while (input.hasRemaining()) out.put(input.get());
            out.flip();
        }
    }

}
