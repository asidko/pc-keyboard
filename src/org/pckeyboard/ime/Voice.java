// PC Keyboard. GPL v3, see LICENSE.
package org.pckeyboard.ime;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

/**
 * Voice typing with TinyASR, on this device. The sound goes from the microphone to the recogniser in memory and is never stored.
 * All methods but the native ones belong to the main thread; the native ones to the thread of {@link #engine}.
 */
final class Voice {
    interface Keyboard {
        /** Tells the page what to show. */
        void show(JSONObject state);
        void write(String text);
        /** The character before the cursor, or 0. */
        char before();
    }

    private static final String FROM =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/688bb321efd4609a4ff1378647faba0a6ce4e48e/models/";
    private static final String MODEL = "en-ru-uk.tzf", VAD = "silero_vad.onnx";
    // Packed size and SHA-256 of the packed file.
    private static final Object[][] FILES = {
        {VAD, 1936861L, "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13"},
        {MODEL, 33400935L, "5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53"},
    };
    private static final int RATE = 16000, CHUNK = RATE / 10;
    private static final long SILENCE = 30000, KEEP = 120;  // ms until a forgotten microphone goes off; s until the model leaves the memory

    private static native int version();
    private static native long load(String model, String vad) throws IOException;
    private static native void unload(long models);
    private static native long begin(long models, String language) throws IOException;
    private static native byte[] push(long session, float[] pcm, int n);
    private static native byte[] finish(long session);
    private static native void end(long session);

    /** One recording, from the start to the last word. */
    private static final class Take {
        final String language;
        volatile boolean recording = true, dropped;
        boolean live;                                        // tapped, not held: sentences are written as they come
        boolean wrote;
        final StringBuilder ready = new StringBuilder();     // final words that are not in the field yet
        long heard = SystemClock.uptimeMillis();             // when the last words came
        // Of the engine's thread:
        long session;
        boolean any;

        Take(String language) { this.language = language; }
    }

    private static ScheduledThreadPoolExecutor engine;
    private static ScheduledFuture<?> unloading;
    private static long models;  // of the engine's thread

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context context;
    private final Keyboard keyboard;
    private final File folder;
    private final AudioManager audio;
    private final AudioFocusRequest focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build();
    private Take take;
    private volatile Thread download;

    Voice(Context context, Keyboard keyboard) {
        this.context = context;
        this.keyboard = keyboard;
        folder = new File(context.getFilesDir(), "voice");
        audio = context.getSystemService(AudioManager.class);
        if (engine == null) {
            System.loadLibrary("voice");
            engine = new ScheduledThreadPoolExecutor(1, work -> new Thread(work, "voice"));
            engine.setRemoveOnCancelPolicy(true);
        }
    }

    boolean ready() {
        for (Object[] file : FILES) if (!new File(folder, (String) file[0]).exists()) return false;
        return true;
    }

    // ---- What the key does ----

    void start(String language) {
        if (take != null || download != null) return;
        if (!ready()) { fetch(); return; }
        Take now = take = new Take(language);
        audio.requestAudioFocus(focus);
        show("listen", null, null);
        new Thread(() -> record(now), "microphone").start();
        engine.execute(() -> {
            if (unloading != null) unloading.cancel(false);
            if (now.dropped) return;
            try {
                if (models == 0) models = load(new File(folder, MODEL).getPath(), new File(folder, VAD).getPath());
                now.session = begin(models, now.language);
            } catch (IOException error) {
                boolean broken = models == 0;
                main.post(() -> {
                    if (broken) for (Object[] file : FILES) new File(folder, (String) file[0]).delete();
                    fail(now, broken ? R.string.voice_broken : R.string.voice_failed);
                });
            }
        });
    }

    /** The finger left the key at once: go on without it. */
    void free() {
        if (take == null || !take.recording) return;
        take.live = true;
        flush(take);
        show("listen", "live", true);
    }

    /** Write what was said. */
    void stop() {
        if (take == null || !take.recording) return;
        take.recording = false;
        show("finish", null, null);
    }

    /** Forget what is not written yet; end a download, too. */
    void cancel() {
        if (download != null) download.interrupt();
        if (take == null) return;
        take.dropped = true;
        take.recording = false;
        done();
    }

    /** The keyboard goes away. A download goes on. */
    void leave() {
        if (take != null) cancel();
    }

    private void done() {
        take = null;
        audio.abandonAudioFocusRequest(focus);
        show("idle", null, null);
    }

    private void fail(Take of, int why) {
        if (take != of) return;
        of.dropped = true;
        of.recording = false;
        done();
        note(why);
    }

    void note(int what) { show("note", "text", context.getString(what)); }

    private void show(String state, String name, Object value) {
        try {
            JSONObject out = new JSONObject().put("state", state);
            if (name != null) out.put(name, value);
            keyboard.show(out);
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    // ---- From the microphone to the recogniser ----

    private void record(Take of) {
        AudioRecord from = null;
        boolean sound = false;
        int read = 0;
        try {
            int least = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            from = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, Math.max(least, RATE));
            from.startRecording();
            if (from.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException();
            short[] raw = new short[CHUNK];
            // The last word often ends after the finger has left: a fifth of a second more.
            for (int more = 2; !of.dropped && (of.recording || more-- > 0); ) {
                int n = from.read(raw, 0, CHUNK);
                if (n <= 0) throw new IllegalStateException();
                float[] pcm = new float[n];
                double power = 0;
                for (int i = 0; i < n; i++) {
                    pcm[i] = raw[i] / 32768f;
                    power += pcm[i] * pcm[i];
                    sound |= raw[i] != 0;
                }
                read += n;
                double db = 10 * Math.log10(power / n + 1e-10);
                main.post(() -> heard(of, Math.max(0, Math.min(1, (db + 60) / 45))));
                engine.execute(() -> {
                    if (of.session != 0 && !of.dropped) words(of, push(of.session, pcm, n));
                });
            }
        } catch (IllegalStateException | IllegalArgumentException | SecurityException error) {
            main.post(() -> fail(of, R.string.voice_microphone));
        } finally {
            if (from != null) from.release();
        }
        boolean silent = !sound && read > RATE / 2;  // Android gives zeros to an app that may not listen now
        engine.execute(() -> {
            if (of.session != 0) {
                if (!of.dropped) words(of, finish(of.session));
                end(of.session);
                of.session = 0;
            }
            unloading = engine.schedule(() -> {
                unload(models);
                models = 0;
            }, KEEP, TimeUnit.SECONDS);
            main.post(() -> {
                if (take != of) return;
                flush(of);
                done();
                if (silent) note(R.string.voice_microphone);
            });
        });
    }

    private void heard(Take of, double level) {
        if (take != of || !of.recording) return;
        show("level", "level", level);
        if (of.live && SystemClock.uptimeMillis() - of.heard > SILENCE) stop();
    }

    // On the engine's thread.
    private void words(Take of, byte[] events) {
        StringBuilder ready = new StringBuilder(), open = new StringBuilder();
        boolean news = false;
        try {
            JSONArray all = new JSONArray(events.length == 0 ? "[]" : new String(events, StandardCharsets.UTF_8));
            for (int i = 0; i < all.length(); i++) {
                JSONObject event = all.getJSONObject(i);
                String type = event.getString("type");
                if (type.equals("commit")) {
                    news = true;
                    open.setLength(0);
                    of.any |= join(ready, event.getJSONArray("words"), of.any);
                } else if (type.equals("partial")) {
                    news = true;
                    open.setLength(0);
                    boolean any = join(open, event.getJSONArray("open"), of.any);
                    join(open, event.getJSONArray("tail"), of.any || any);
                }
            }
        } catch (JSONException error) {
            return;
        }
        if (!news) return;
        String done = ready.toString(), rest = open.toString();
        main.post(() -> {
            if (take != of) return;
            of.heard = SystemClock.uptimeMillis();
            of.ready.append(done);
            String text = of.ready + rest;
            if (of.live) flush(of);
            if (of.recording) show("words", "text", text.trim());
        });
    }

    /** Appends the words, with a space before each that needs one. Was there any? */
    private static boolean join(StringBuilder to, JSONArray words, boolean after) throws JSONException {
        for (int i = 0; i < words.length(); i++) {
            JSONObject word = words.getJSONObject(i);
            if ((after || i > 0) && !word.optBoolean("join")) to.append(' ');
            to.append(word.getString("text"));
        }
        return words.length() > 0;
    }

    private void flush(Take of) {
        if (of.ready.length() == 0) return;
        char before = of.wrote ? 0 : keyboard.before();
        String text = of.ready.toString();
        if (before != 0 && !Character.isWhitespace(before) && "([{«\"'/".indexOf(before) < 0) text = " " + text;
        of.ready.setLength(0);
        of.wrote = true;
        keyboard.write(text);
    }

    // ---- The model, once ----

    void fetch() {
        if (download != null || ready()) return;
        show("load", "part", 0);
        Thread now = new Thread(() -> {
            int why = 0;
            try {
                long all = 0, before = 0;
                for (Object[] file : FILES) all += (Long) file[1];
                if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException();
                for (Object[] file : FILES) {
                    if (!new File(folder, (String) file[0]).exists()) fetch((String) file[0], (Long) file[1], (String) file[2], before, all);
                    before += (Long) file[1];
                }
            } catch (InterruptedException cancelled) {
                why = -1;
            } catch (IOException | NoSuchAlgorithmException error) {
                why = Thread.currentThread().isInterrupted() ? -1 : R.string.voice_offline;
            }
            int result = why;
            main.post(() -> {
                download = null;
                show("idle", null, null);
                if (result >= 0) note(result == 0 ? R.string.voice_ready : result);
            });
        }, "download");
        download = now;
        now.start();
    }

    private void fetch(String name, long size, String sum, long before, long all)
            throws IOException, InterruptedException, NoSuchAlgorithmException {
        File packed = new File(folder, name + ".gz"), unpacked = new File(folder, name + ".new");
        HttpURLConnection from = (HttpURLConnection) new URL(FROM + name + ".gz").openConnection();
        try {
            from.setConnectTimeout(20000);
            from.setReadTimeout(20000);
            from.setRequestProperty("User-Agent", "Mozilla/5.0");
            from.setRequestProperty("Accept-Encoding", "identity");
            if (from.getResponseCode() != 200) throw new IOException("answer " + from.getResponseCode());
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] part = new byte[65536];
            long got = 0, told = 0;
            try (InputStream in = from.getInputStream(); OutputStream out = new FileOutputStream(packed)) {
                for (int n; (n = in.read(part)) >= 0; ) {
                    if (Thread.interrupted()) throw new InterruptedException();
                    if ((got += n) > size) throw new IOException("too long");
                    digest.update(part, 0, n);
                    out.write(part, 0, n);
                    long now = SystemClock.uptimeMillis();
                    if (now - told < 200) continue;
                    told = now;
                    double done = (double) (before + got) / all;
                    main.post(() -> { if (download != null) show("load", "part", done); });
                }
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format("%02x", b));
            if (!hex.toString().equals(sum)) throw new IOException("not the file that was expected");
            try (InputStream in = new GZIPInputStream(new FileInputStream(packed), 65536); OutputStream out = new FileOutputStream(unpacked)) {
                for (int n; (n = in.read(part)) >= 0; ) out.write(part, 0, n);
            }
            if (!unpacked.renameTo(new File(folder, name))) throw new IOException();
        } finally {
            from.disconnect();
            packed.delete();
            unpacked.delete();
        }
    }
}
