package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Map;

public class AnimationManager implements Disposable {
    private Map<Player.PlayerState, Animation<TextureRegion>> animations;
    private Map<Player.PlayerState, TextureRegion[]> animationFrames;
    private Player.PlayerState currentState = Player.PlayerState.IDLE;
    private float stateTime = 0f;

    // Animation frame durations (in seconds) - Optimized for higher FPS
    private static final float FRAME_DURATION = 0.05f; // Reduced from 0.1f to 0.05f for smoother animation

    public AnimationManager() {
        animations = new HashMap<>();
        animationFrames = new HashMap<>();
        loadAnimations();
    }

    private void loadAnimations() {
        try {
            // Load idle animation
            loadAnimation(Player.PlayerState.IDLE, "Pirate Bomb/Sprites/1-Player-Bomb Guy/1-Idle/", 26);

            // Load run animation
            loadAnimation(Player.PlayerState.RUN, "Pirate Bomb/Sprites/1-Player-Bomb Guy/2-Run/", 14);

            // Load jump anticipation
            loadAnimation(Player.PlayerState.JUMP, "Pirate Bomb/Sprites/1-Player-Bomb Guy/3-Jump Anticipation/", 1);

            // Load fall animation
            loadAnimation(Player.PlayerState.FALL, "Pirate Bomb/Sprites/1-Player-Bomb Guy/5-Fall/", 2);

            // Load hit animation (when player is hit but alive)
            loadAnimation(Player.PlayerState.HIT, "Pirate Bomb/Sprites/1-Player-Bomb Guy/7-Hit/", 8);

            // Load dead animation
            loadAnimation(Player.PlayerState.DEAD, "Pirate Bomb/Sprites/1-Player-Bomb Guy/8-Dead Hit/", 6);

            // Load door animations
            loadAnimation(Player.PlayerState.DOOR_IN, "Pirate Bomb/Sprites/1-Player-Bomb Guy/10-Door In/", 14);
            loadAnimation(Player.PlayerState.DOOR_OUT, "Pirate Bomb/Sprites/1-Player-Bomb Guy/11-Door Out/", 14);

        } catch (Exception e) {
            Gdx.app.error("AnimationManager", "Error loading animations: " + e.getMessage());
            // Create fallback animations with placeholder textures
            createFallbackAnimations();
        }
    }

    private void loadAnimation(Player.PlayerState state, String path, int frameCount) {
        try {
            TextureRegion[] frames = new TextureRegion[frameCount];

            for (int i = 0; i < frameCount; i++) {
                String framePath = path + (i + 1) + ".png";
                Texture texture = new Texture(Gdx.files.internal(framePath));
                frames[i] = new TextureRegion(texture);
            }

            animationFrames.put(state, frames);
            animations.put(state, new Animation<>(FRAME_DURATION, frames));

        } catch (Exception e) {
            Gdx.app.error("AnimationManager", "Failed to load animation for state: " + state + " at path: " + path);
            // Create a single frame animation as fallback
            createSingleFrameAnimation(state);
        }
    }

            private void createSingleFrameAnimation(Player.PlayerState state) {
        // Create a 1x1 white texture as fallback using Pixmap
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(1f, 1f, 1f, 1f); // White color
        pixmap.fill();

        Texture fallbackTexture = new Texture(pixmap);
        pixmap.dispose(); // Dispose pixmap after creating texture

        TextureRegion[] frames = new TextureRegion[1];
        frames[0] = new TextureRegion(fallbackTexture);

        animationFrames.put(state, frames);
        animations.put(state, new Animation<>(FRAME_DURATION, frames));
    }

    private void createFallbackAnimations() {
        // Create fallback animations for all states
        for (Player.PlayerState state : Player.PlayerState.values()) {
            createSingleFrameAnimation(state);
        }
    }

    public void update(float deltaTime, Player.PlayerState newState) {
        if (newState != currentState) {
            currentState = newState;
            stateTime = 0f;
        }
        stateTime += deltaTime;
    }

    public TextureRegion getCurrentFrame() {
        Animation<TextureRegion> animation = animations.get(currentState);
        if (animation != null) {
            return animation.getKeyFrame(stateTime, true); // true for looping
        }
        return null;
    }

    public TextureRegion getCurrentFrame(Player.PlayerState state) {
        Animation<TextureRegion> animation = animations.get(state);
        if (animation != null) {
            return animation.getKeyFrame(stateTime, true);
        }
        return null;
    }

    public boolean isAnimationFinished(Player.PlayerState state) {
        Animation<TextureRegion> animation = animations.get(state);
        if (animation != null) {
            return animation.isAnimationFinished(stateTime);
        }
        return true;
    }

    public float getAnimationDuration(Player.PlayerState state) {
        Animation<TextureRegion> animation = animations.get(state);
        if (animation != null) {
            return animation.getAnimationDuration();
        }
        return 0f;
    }

    public Player.PlayerState getCurrentState() {
        return currentState;
    }

    public void setCurrentState(Player.PlayerState state) {
        if (this.currentState != state) {
            this.currentState = state;
            stateTime = 0f;
        }
    }

    public void resetStateTime() {
        stateTime = 0f;
    }

    @Override
    public void dispose() {
        // Dispose of all textures
        for (TextureRegion[] frames : animationFrames.values()) {
            for (TextureRegion frame : frames) {
                if (frame != null && frame.getTexture() != null) {
                    frame.getTexture().dispose();
                }
            }
        }

        animations.clear();
        animationFrames.clear();
    }
}
