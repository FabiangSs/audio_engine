package com.ourplayer;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.ParcelFileDescriptor;

import com.ourplayer.audio.AudioEngineController;

import java.io.IOException;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PICK_AUDIO = 1001;
    private final AudioEngineController player = new AudioEngineController();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView titleView, subtitleView, statusView, timeView;
    private Button playButton;
    private SeekBar seekBar;
    private boolean userSeeking = false;
    private boolean prepared = false;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (prepared && !userSeeking) {
                long duration = Math.max(0, player.duration());
                long position = Math.max(0, player.position());
                if (duration > 0) {
                    seekBar.setMax((int)Math.min(Integer.MAX_VALUE, duration));
                    seekBar.setProgress((int)Math.min(position, duration));
                    timeView.setText(formatTime(position) + " / " + formatTime(duration));
                }
                int state = player.state();
                playButton.setText(state == 2 ? "PAUSAR" : "REPRODUCIR");
                if (state == 4) statusView.setText("Reproducción finalizada");
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildInterface();
        handler.post(ticker);
    }

    private void buildInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(30), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(15, 18, 25));

        TextView brand = new TextView(this);
        brand.setText("OUR PLAYER");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(25);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(brand);

        TextView tagline = new TextView(this);
        tagline.setText("REPRODUCTOR DE AUDIO · MOTOR NATIVO");
        tagline.setTextColor(Color.rgb(155, 165, 180));
        tagline.setTextSize(11);
        LinearLayout.LayoutParams taglineLp = params(-1, -2);
        taglineLp.bottomMargin = dp(34);
        root.addView(tagline, taglineLp);

        TextView artwork = new TextView(this);
        artwork.setText("♫");
        artwork.setTextSize(76);
        artwork.setTextColor(Color.WHITE);
        artwork.setGravity(Gravity.CENTER);
        GradientDrawable artBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(42, 61, 88), Color.rgb(24, 31, 45)});
        artBg.setCornerRadius(dp(22));
        artwork.setBackground(artBg);
        LinearLayout.LayoutParams artLp = params(-1, 0, 1);
        artLp.bottomMargin = dp(26);
        root.addView(artwork, artLp);

        titleView = text("Selecciona una canción", 21, Color.WHITE, true);
        root.addView(titleView);
        subtitleView = text("FLAC · WAV · MP3 y otros formatos compatibles", 13,
                Color.rgb(155, 165, 180), false);
        LinearLayout.LayoutParams subLp = params(-1, -2);
        subLp.bottomMargin = dp(22);
        root.addView(subtitleView, subLp);

        seekBar = new SeekBar(this);
        seekBar.setMax(1000);
        root.addView(seekBar, params(-1, -2));
        timeView = text("00:00 / 00:00", 12, Color.rgb(170, 180, 195), false);
        timeView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams timeLp = params(-1, -2);
        timeLp.bottomMargin = dp(20);
        root.addView(timeView, timeLp);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {}
            @Override public void onStartTrackingTouch(SeekBar s) { userSeeking = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                userSeeking = false;
                if (prepared && s.getMax() > 0) {
                    // Seeking is added after the first playback smoke test.
                    statusView.setText("Control de posición preparado para la siguiente etapa");
                }
            }
        });

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        Button open = button("ABRIR ARCHIVO");
        playButton = button("REPRODUCIR");
        Button stop = button("DETENER");
        controls.addView(open, params(0, 54, 1));
        controls.addView(playButton, params(0, 54, 1));
        controls.addView(stop, params(0, 54, 1));
        root.addView(controls);

        statusView = text("Listo · salida predeterminada del motor", 12,
                Color.rgb(105, 205, 160), false);
        statusView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = params(-1, -2);
        statusLp.topMargin = dp(25);
        root.addView(statusView, statusLp);

        open.setOnClickListener(v -> openAudio());
        playButton.setOnClickListener(v -> togglePlayback());
        stop.setOnClickListener(v -> {
            if (prepared) {
                int result = player.stop();
                statusView.setText(result == 0 ? "Reproducción detenida" : "No se pudo detener");
            }
        });

        setContentView(root);
    }

    private void openAudio() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        startActivityForResult(intent, PICK_AUDIO);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_AUDIO || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(uri, "r")) {
            if (pfd == null) throw new IOException("No se pudo abrir el archivo");
            int result = player.playFd(pfd.getFd(), 0, -1);
            if (result == 0) {
                prepared = true;
                titleView.setText(queryName(uri));
                subtitleView.setText("Archivo local · decodificación mediante Audio Engine");
                statusView.setText("Reproduciendo mediante la salida predeterminada");
            } else {
                statusView.setText("Error del motor: código " + result);
            }
        } catch (Exception e) {
            statusView.setText("No se pudo abrir: " + e.getMessage());
        }
    }

    private String queryName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return c.getString(i);
            }
        } catch (Exception ignored) {}
        return uri.getLastPathSegment() == null ? "Audio seleccionado" : uri.getLastPathSegment();
    }

    private void togglePlayback() {
        if (!prepared) {
            statusView.setText("Primero selecciona un archivo de audio");
            return;
        }
        int state = player.state();
        int result = state == 2 ? player.pause() : player.resume();
        statusView.setText(result == 0 ? (state == 2 ? "En pausa" : "Reproducción activa")
                : "No se pudo cambiar el estado: " + result);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(10);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(45, 66, 96)));
        return b;
    }

    private LinearLayout.LayoutParams params(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }
    private LinearLayout.LayoutParams params(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }
    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private String formatTime(long ms) {
        long sec = ms / 1000;
        return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(ticker);
        player.release();
        super.onDestroy();
    }
}
