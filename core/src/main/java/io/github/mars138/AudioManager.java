package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;

/**
 * Audio manager for handling background music and sound effects
 */
public class AudioManager implements Disposable {
    private static AudioManager instance;

    // Audio files
    private Music backgroundMusic;
    private Sound boomSound;
    private Sound stunSound;

    // Audio settings
    private float musicVolume = 0.7f;
    private float soundVolume = 0.8f;
    private boolean musicEnabled = true;
    private boolean soundEnabled = true;

    private AudioManager() {
        loadAudio();
    }

    public static AudioManager getInstance() {
        if (instance == null) {
            instance = new AudioManager();
        }
        return instance;
    }

    private void loadAudio() {
        try {
            // Load background music
            backgroundMusic = Gdx.audio.newMusic(Gdx.files.internal("audio/background2.mp3"));
            backgroundMusic.setLooping(true);
            backgroundMusic.setVolume(musicVolume);

            // Load boom sound effect
            boomSound = Gdx.audio.newSound(Gdx.files.internal("audio/boom.wav"));

            // Load stun sound effect
            stunSound = Gdx.audio.newSound(Gdx.files.internal("audio/stun.mp3"));

            Gdx.app.log("AudioManager", "Audio files loaded successfully");
        } catch (Exception e) {
            Gdx.app.error("AudioManager", "Error loading audio files: " + e.getMessage());
        }
    }

    /**
     * Start playing background music
     */
    public void playBackgroundMusic() {
        if (backgroundMusic != null && musicEnabled && !backgroundMusic.isPlaying()) {
            backgroundMusic.play();
            Gdx.app.log("AudioManager", "Background music started");
        }
    }

    /**
     * Stop background music
     */
    public void stopBackgroundMusic() {
        if (backgroundMusic != null && backgroundMusic.isPlaying()) {
            backgroundMusic.stop();
            Gdx.app.log("AudioManager", "Background music stopped");
        }
    }

    /**
     * Pause background music
     */
    public void pauseBackgroundMusic() {
        if (backgroundMusic != null && backgroundMusic.isPlaying()) {
            backgroundMusic.pause();
        }
    }

    /**
     * Resume background music
     */
    public void resumeBackgroundMusic() {
        if (backgroundMusic != null && musicEnabled && !backgroundMusic.isPlaying()) {
            backgroundMusic.play();
        }
    }

    /**
     * Play boom sound effect
     */
    public void playBoomSound() {
        if (boomSound != null && soundEnabled) {
            boomSound.play(soundVolume);
            Gdx.app.log("AudioManager", "Boom sound played");
        }
    }

    /**
     * Play stun sound effect
     */
    public void playStunSound() {
        if (stunSound != null && soundEnabled) {
            stunSound.play(soundVolume);
            Gdx.app.log("AudioManager", "Stun sound played");
        }
    }

    /**
     * Set music volume (0.0 to 1.0)
     */
    public void setMusicVolume(float volume) {
        this.musicVolume = Math.max(0f, Math.min(1f, volume));
        if (backgroundMusic != null) {
            backgroundMusic.setVolume(this.musicVolume);
        }
    }

    /**
     * Set sound effects volume (0.0 to 1.0)
     */
    public void setSoundVolume(float volume) {
        this.soundVolume = Math.max(0f, Math.min(1f, volume));
    }

    /**
     * Enable or disable music
     */
    public void setMusicEnabled(boolean enabled) {
        this.musicEnabled = enabled;
        if (!enabled && backgroundMusic != null && backgroundMusic.isPlaying()) {
            backgroundMusic.pause();
        } else if (enabled && backgroundMusic != null && !backgroundMusic.isPlaying()) {
            backgroundMusic.play();
        }
    }

    /**
     * Enable or disable sound effects
     */
    public void setSoundEnabled(boolean enabled) {
        this.soundEnabled = enabled;
    }

    /**
     * Check if music is enabled
     */
    public boolean isMusicEnabled() {
        return musicEnabled;
    }

    /**
     * Check if sound effects are enabled
     */
    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    /**
     * Get current music volume
     */
    public float getMusicVolume() {
        return musicVolume;
    }

    /**
     * Get current sound volume
     */
    public float getSoundVolume() {
        return soundVolume;
    }

    @Override
    public void dispose() {
        if (backgroundMusic != null) {
            backgroundMusic.dispose();
            backgroundMusic = null;
        }
        if (boomSound != null) {
            boomSound.dispose();
            boomSound = null;
        }
        if (stunSound != null) {
            stunSound.dispose();
            stunSound = null;
        }
        Gdx.app.log("AudioManager", "Audio resources disposed");
    }
}
