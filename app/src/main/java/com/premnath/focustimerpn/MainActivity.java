package com.premnath.focustimerpn;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private TextView tvTimer, tvHeader, tvSessions, tvQuote;
    private MaterialButton btnStart, btnSpotify;
    private ProgressBar progressBar;
    private CountDownTimer countDownTimer;
    private MaterialButtonToggleGroup toggleGroupSound;
    
    private boolean isTimerRunning = false;
    private int completedSessions = 0;
    
    private static final long FOCUS_TIME = 1500000; // 25 min
    private static final long SHORT_BREAK = 300000;  // 5 min
    private static final long LONG_BREAK = 900000;   // 15 min
    
    private long timeLeftInMillis = FOCUS_TIME;
    private boolean isFocusMode = true;

    private String[] quotes;
    private MediaPlayer mediaPlayer;
    
    // Fade-in variables
    private Handler fadeHandler = new Handler();
    private float volume = 0f;
    private static final float FADE_STEP = 0.05f;
    private static final long FADE_INTERVAL = 250; 

    // Sound URLs (Using public royalty-free streams)
    private static final String URL_RAIN = "https://www.soundjay.com/nature/rain-01.mp3";
    private static final String URL_NOISE = "https://www.soundjay.com/misc/white-noise-01.mp3";
    private static final String URL_LOFI = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvTimer = findViewById(R.id.tvTimer);
        tvHeader = findViewById(R.id.tvHeader);
        tvSessions = findViewById(R.id.tvSessions);
        tvQuote = findViewById(R.id.tvQuote);
        btnStart = findViewById(R.id.btnStart);
        btnSpotify = findViewById(R.id.btnSpotify);
        progressBar = findViewById(R.id.progressBar);
        toggleGroupSound = findViewById(R.id.toggleGroupSound);

        quotes = new String[]{
                getString(R.string.quote_1),
                getString(R.string.quote_2),
                getString(R.string.quote_3),
                getString(R.string.quote_4),
                getString(R.string.quote_5)
        };

        updateSessionsUI();
        setNewQuote();
        updateCountDownText();
        updateProgressBar();

        btnStart.setOnClickListener(v -> {
            if (isTimerRunning) stopTimer();
            else startTimer();
        });

        btnSpotify.setOnClickListener(v -> openSpotify());
        setupSoundControls();
    }

    private void openSpotify() {
        String spotifyUri = "spotify:playlist:37i9dQZF1DX8Ueb9C7V6rN";
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(spotifyUri));
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
        } else {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/playlist/37i9dQZF1DX8Ueb9C7V6rN")));
        }
    }

    private void setupSoundControls() {
        toggleGroupSound.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                if (checkedId == R.id.btnSoundRain) playStream(URL_RAIN);
                else if (checkedId == R.id.btnSoundNoise) playStream(URL_NOISE);
                else if (checkedId == R.id.btnSoundLofi) playStream(URL_LOFI);
                else stopSound();
            } else if (group.getCheckedButtonId() == View.NO_ID) {
                stopSound();
            }
        });
    }

    private void playStream(String url) {
        stopSound();
        Toast.makeText(this, "Buffering Focus Sound...", Toast.LENGTH_SHORT).show();
        
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build());
        try {
            mediaPlayer.setDataSource(url);
            mediaPlayer.setLooping(true);
            mediaPlayer.setOnPreparedListener(mp -> {
                volume = 0f;
                mp.setVolume(volume, volume);
                mp.start();
                startFadeIn();
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            Toast.makeText(this, "Error playing sound", Toast.LENGTH_SHORT).show();
        }
    }

    private void startFadeIn() {
        fadeHandler.removeCallbacksAndMessages(null);
        Runnable fadeRunnable = new Runnable() {
            @Override
            public void run() {
                if (mediaPlayer != null && volume < 1.0f) {
                    volume += FADE_STEP;
                    mediaPlayer.setVolume(volume, volume);
                    fadeHandler.postDelayed(this, FADE_INTERVAL);
                }
            }
        };
        fadeHandler.post(fadeRunnable);
    }

    private void stopSound() {
        fadeHandler.removeCallbacksAndMessages(null);
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }

    private void playAlarm() {
        try {
            Uri notification = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            MediaPlayer mp = MediaPlayer.create(getApplicationContext(), notification);
            mp.start();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void startTimer() {
        isTimerRunning = true;
        btnStart.setText(R.string.stop_session);
        btnStart.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#EF4444")));

        countDownTimer = new CountDownTimer(timeLeftInMillis, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                timeLeftInMillis = millisUntilFinished;
                updateCountDownText();
                updateProgressBar();
            }

            @Override
            public void onFinish() {
                isTimerRunning = false;
                playAlarm();
                if (isFocusMode) {
                    completedSessions++;
                    updateSessionsUI();
                    if (completedSessions % 4 == 0) setupBreakMode(LONG_BREAK, getString(R.string.long_break));
                    else setupBreakMode(SHORT_BREAK, getString(R.string.short_break));
                } else {
                    setupFocusMode();
                }
            }
        }.start();
    }

    private void stopTimer() {
        if (countDownTimer != null) countDownTimer.cancel();
        isTimerRunning = false;
        if (isFocusMode) timeLeftInMillis = FOCUS_TIME;
        else timeLeftInMillis = (completedSessions % 4 == 0) ? LONG_BREAK : SHORT_BREAK;
        updateCountDownText();
        updateProgressBar();
        btnStart.setText(R.string.start_focus_session);
        btnStart.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#38BDF8")));
    }

    private void setupBreakMode(long duration, String title) {
        isFocusMode = false;
        timeLeftInMillis = duration;
        tvHeader.setText(title);
        tvHeader.setTextColor(Color.parseColor("#10B981"));
        updateCountDownText();
        updateProgressBar();
        setNewQuote();
        btnStart.setText(R.string.start_focus_session);
        btnStart.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#38BDF8")));
    }

    private void setupFocusMode() {
        isFocusMode = true;
        timeLeftInMillis = FOCUS_TIME;
        tvHeader.setText(R.string.focus_mode);
        tvHeader.setTextColor(Color.parseColor("#38BDF8"));
        updateCountDownText();
        updateProgressBar();
        setNewQuote();
        btnStart.setText(R.string.start_focus_session);
        btnStart.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#38BDF8")));
    }

    private void updateCountDownText() {
        int minutes = (int) (timeLeftInMillis / 1000) / 60;
        int seconds = (int) (timeLeftInMillis / 1000) % 60;
        tvTimer.setText(String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds));
    }

    private void updateProgressBar() {
        long total = isFocusMode ? FOCUS_TIME : (completedSessions % 4 == 0 ? LONG_BREAK : SHORT_BREAK);
        progressBar.setMax((int) (total / 1000));
        progressBar.setProgress((int) (timeLeftInMillis / 1000));
    }

    private void updateSessionsUI() {
        if (tvSessions != null) tvSessions.setText(getString(R.string.sessions_completed, completedSessions));
    }

    private void setNewQuote() {
        if (tvQuote != null) tvQuote.setText(quotes[new Random().nextInt(quotes.length)]);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopSound();
    }
}