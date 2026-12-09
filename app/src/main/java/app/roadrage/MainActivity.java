package app.roadrage;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaDataSource;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity implements NearbyRadio.Listener {
    private static final int PERMISSIONS = 1;
    private static final int MAX_CLIP_MS = 7_000;
    private static final int MAX_QUEUED_CLIPS = 4;
    private static final int BACKGROUND = 0xff141416;
    private static final int PANEL = 0xff252528;
    private static final int TEXT = 0xfff5f4f5;
    private static final int MUTED = 0xffb6b3b8;
    private static final int ACCENT = 0xfff27580;
    private static final int TALK_RED = 0xffbb273a;
    private static final int RECORDING_RED = 0xffd23343;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Clip> incoming = new ArrayDeque<>();
    private final Runnable limit = () -> finishRecording(true);
    private NearbyRadio radio;
    private Button tune;
    private Button talk;
    private TextView presence;
    private TextView identity;
    private TextView status;
    private TextView broadcastStatus;
    private boolean broadcasting;
    private MediaRecorder recorder;
    private File recordingFile;
    private long recordingStarted;
    private MediaPlayer player;
    private boolean playerReady;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        radio = new NearbyRadio(this, this);
        buildScreen();
        onRadioChanged();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                var bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            }
            return insets;
        });
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(28), dp(24), dp(24));
        scroll.addView(page);

        TextView brand = label("ROAD RAGE", 14, ACCENT);
        brand.setLetterSpacing(0.18f);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        page.addView(brand);
        TextView heading = label("Nearby", 42, TEXT);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        add(page, heading, 8, -2);

        LinearLayout channel = new LinearLayout(this);
        channel.setOrientation(LinearLayout.VERTICAL);
        channel.setPadding(dp(18), dp(14), dp(18), dp(14));
        channel.setBackground(shape(PANEL, 18));
        add(page, channel, 22, -2);
        presence = label("", 19, TEXT);
        presence.setTypeface(Typeface.DEFAULT_BOLD);
        channel.addView(presence);
        identity = label("", 14, MUTED);
        add(channel, identity, 5, -2);

        tune = button("Tune in", false);
        tune.setOnClickListener(view -> toggleRadio());
        add(page, tune, 16, 54);

        talk = button("Hold to talk", true);
        talk.setTextSize(25);
        talk.setOnClickListener(view -> {
            if (recorder == null) startRecording();
            else finishRecording(true);
        });
        talk.setOnTouchListener((view, event) -> {
            if (!view.isEnabled()) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.getParent().requestDisallowInterceptTouchEvent(true);
                    view.setPressed(true);
                    startRecording();
                    return true;
                case MotionEvent.ACTION_UP:
                    view.getParent().requestDisallowInterceptTouchEvent(false);
                    view.setPressed(false);
                    finishRecording(true);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    view.getParent().requestDisallowInterceptTouchEvent(false);
                    view.setPressed(false);
                    finishRecording(false);
                    return true;
                default:
                    return true;
            }
        });
        add(page, talk, 24, 110);

        broadcastStatus = label("", 16, TEXT);
        broadcastStatus.setGravity(Gravity.CENTER_HORIZONTAL);
        broadcastStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(page, broadcastStatus, 12, -2);

        status = label("Turn on Bluetooth and Wi-Fi before tuning in.", 15, MUTED);
        status.setGravity(Gravity.CENTER_HORIZONTAL);
        status.setTextIsSelectable(true);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(page, status, 16, -2);
        setContentView(scroll);
    }

    private void toggleRadio() {
        if (radio.isTunedIn()) {
            closeChannel();
            onStatus("Tuned out.");
            return;
        }
        List<String> missing = missingPermissions();
        if (missing.isEmpty()) {
            radio.tuneIn();
        } else {
            requestPermissions(missing.toArray(new String[0]), PERMISSIONS);
        }
    }

    private List<String> missingPermissions() {
        List<String> required = new ArrayList<>();
        required.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT <= 32) {
            required.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            required.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 31) {
            required.add(Manifest.permission.BLUETOOTH_ADVERTISE);
            required.add(Manifest.permission.BLUETOOTH_CONNECT);
            required.add(Manifest.permission.BLUETOOTH_SCAN);
        }
        if (Build.VERSION.SDK_INT >= 33) required.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        required.removeIf(permission -> checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED);
        return required;
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != PERMISSIONS || results.length == 0) return;
        if (missingPermissions().isEmpty()) {
            radio.tuneIn();
        } else {
            onStatus("Enable the requested permissions in Android settings to tune in.");
        }
    }

    @Override public void onRadioChanged() {
        boolean tuned = radio.isTunedIn();
        int peers = radio.peers();
        tune.setEnabled(!tuned || radio.isReady());
        tune.setText(!tuned ? "Tune in" : radio.isReady() ? "Tune out" : "Tuning in…");
        presence.setText(!tuned ? "Tuned out" : !radio.isReady() ? "Tuning in…"
                : peers == 0 ? "Channel is quiet"
                : peers == 1 ? "1 listener nearby" : peers + " listeners nearby");
        identity.setText(tuned ? "On air as " + radio.nickname() : "Open local channel");
        talk.setEnabled(radio.isReady() && !broadcasting);
        talk.setAlpha(talk.isEnabled() ? 1f : 0.45f);
        if (tuned) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override public void onStatus(String message) {
        status.setText(message);
    }

    @Override public void onBroadcastChanged(String message, boolean sending) {
        broadcasting = sending;
        broadcastStatus.setText(message);
        talk.setText(sending ? "Broadcasting…" : "Hold to talk");
        onRadioChanged();
    }

    @SuppressWarnings("deprecation")
    private void startRecording() {
        if (recorder != null || broadcasting || !radio.isReady()) return;
        if (radio.peers() == 0) {
            onBroadcastChanged("No listeners nearby yet. Keep both phones tuned in.", false);
            return;
        }
        try {
            recordingFile = File.createTempFile("broadcast-", ".m4a", getCacheDir());
            recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(this) : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioChannels(1);
            recorder.setAudioSamplingRate(16_000);
            recorder.setAudioEncodingBitRate(24_000);
            recorder.setOutputFile(recordingFile.getAbsolutePath());
            recorder.prepare();
            if (playerReady && player.isPlaying()) player.pause();
            recorder.start();
            recordingStarted = SystemClock.elapsedRealtime();
            handler.postDelayed(limit, MAX_CLIP_MS);
            talk.setText("● Recording");
            setButtonColor(talk, RECORDING_RED);
            broadcastStatus.setText("Release to broadcast.");
        } catch (IOException | RuntimeException error) {
            finishRecording(false);
            onBroadcastChanged("Couldn’t start the microphone.", false);
        }
    }

    private void finishRecording(boolean send) {
        handler.removeCallbacks(limit);
        if (recorder == null && recordingFile == null) return;
        boolean ready = send && SystemClock.elapsedRealtime() - recordingStarted >= 300;
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException error) {
                ready = false;
            } finally {
                recorder.release();
                recorder = null;
            }
        }
        talk.setText("Hold to talk");
        talk.setPressed(false);
        setButtonColor(talk, TALK_RED);
        onRadioChanged();
        File file = recordingFile;
        recordingFile = null;
        if (file != null) {
            try {
                if (ready && file.length() > 0 && file.length() <= NearbyRadio.MAX_CLIP_BYTES) {
                    radio.send(Files.readAllBytes(file.toPath()));
                } else if (send) {
                    onBroadcastChanged("No clip sent. Hold while speaking, then release.", false);
                } else {
                    onBroadcastChanged("", false);
                }
            } catch (IOException error) {
                onBroadcastChanged("Couldn’t read that recording.", false);
            } finally {
                file.delete();
            }
        }
        if (radio.isTunedIn()) playNext();
    }

    @Override public void onClip(String nickname, byte[] audio) {
        if (incoming.size() >= MAX_QUEUED_CLIPS) incoming.removeFirst();
        incoming.addLast(new Clip(nickname, audio));
        if (player == null) playNext();
    }

    private void playNext() {
        if (recorder != null) return;
        if (player != null) {
            // A prepared player may have been paused while the microphone was active.
            if (playerReady) player.start();
            return;
        }
        Clip clip = incoming.pollFirst();
        if (clip == null) return;
        MediaPlayer next = new MediaPlayer();
        player = next;
        next.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        next.setOnPreparedListener(prepared -> {
            if (player != prepared) return;
            playerReady = true;
            if (recorder == null) {
                onStatus("Receiving " + clip.nickname());
                prepared.start();
            }
        });
        next.setOnCompletionListener(this::finishPlayback);
        next.setOnErrorListener((failed, what, extra) -> {
            finishPlayback(failed);
            return true;
        });
        try {
            next.setDataSource(new ClipSource(clip.audio()));
            next.prepareAsync();
        } catch (RuntimeException error) {
            finishPlayback(next);
        }
    }

    private void finishPlayback(MediaPlayer finished) {
        if (player != finished) return;
        releasePlayback();
        onStatus("");
        playNext();
    }

    private void releasePlayback() {
        if (player == null) return;
        MediaPlayer previous = player;
        player = null;
        playerReady = false;
        previous.release();
    }

    private void closeChannel() {
        radio.tuneOut();
        incoming.clear();
        releasePlayback();
        finishRecording(false);
        onBroadcastChanged("", false);
    }

    @Override protected void onStop() {
        closeChannel();
        super.onStop();
    }

    private void add(LinearLayout parent, View view, int margin, int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height));
        params.topMargin = dp(margin);
        parent.addView(view, params);
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button button(String value, boolean prominent) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(value);
        button.setTextSize(17);
        button.setTextColor(TEXT);
        setButtonColor(button, prominent ? TALK_RED : PANEL);
        return button;
    }

    private void setButtonColor(Button button, int color) {
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                shape(color, 18), null));
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private record Clip(String nickname, byte[] audio) {}

    private static final class ClipSource extends MediaDataSource {
        private final byte[] audio;

        ClipSource(byte[] audio) {
            this.audio = audio;
        }

        @Override public int readAt(long position, byte[] buffer, int offset, int size) {
            if (size == 0) return 0;
            if (position >= audio.length) return -1;
            int count = Math.min(size, audio.length - (int) position);
            System.arraycopy(audio, (int) position, buffer, offset, count);
            return count;
        }

        @Override public long getSize() {
            return audio.length;
        }

        @Override public void close() {}
    }
}
