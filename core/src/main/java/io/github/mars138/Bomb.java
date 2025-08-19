package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;

public class Bomb implements Disposable {
        // Position and bounds
    private Vector2 position;
    private Rectangle bounds;
    private static final float BOMB_SIZE = 80f; // Increased from 64f to 80f for bigger bomb

    // Bomb states
    private BombState currentState = BombState.ON; // Start directly in ON state
    private float stateTime = 0f;
    private float explosionTimer = 3.0f; // 3 seconds until explosion
    private boolean exploded = false;

    // Explosion properties
    private static final float EXPLOSION_RADIUS = 120f; // Explosion damage radius
    private boolean hasExploded = false; // Track if explosion has already happened

    // Animations
    private Animation<TextureRegion> bombOnAnimation;
    private Animation<TextureRegion> explosionAnimation;

    // Animation timing - Optimized for higher FPS
    private static final float BOMB_FRAME_DURATION = 0.1f; // Reduced from 0.2f to 0.1f
    private static final float EXPLOSION_FRAME_DURATION = 0.05f; // Reduced from 0.1f to 0.05f

    public enum BombState {
        ON, EXPLODING, EXPLODED
    }

    public Bomb(float x, float y) {
        position = new Vector2(x, y);
        bounds = new Rectangle(x, y, BOMB_SIZE, BOMB_SIZE);
        loadAnimations();
    }

    private void loadAnimations() {
        try {
            // Load bomb on animation (active bomb) - start directly in ON state
            bombOnAnimation = loadAnimation("Pirate Bomb/Sprites/7-Objects/1-BOMB/2-Bomb On/", 10);

            // Load explosion animation
            explosionAnimation = loadAnimation("Pirate Bomb/Sprites/7-Objects/1-BOMB/3-Explotion/", 9);

        } catch (Exception e) {
            Gdx.app.error("Bomb", "Error loading bomb animations: " + e.getMessage());
            createFallbackAnimations();
        }
    }

    private Animation<TextureRegion> loadAnimation(String path, int frameCount) {
        TextureRegion[] frames = new TextureRegion[frameCount];

        for (int i = 0; i < frameCount; i++) {
            String framePath = path + (i + 1) + ".png";
            Texture texture = new Texture(Gdx.files.internal(framePath));
            frames[i] = new TextureRegion(texture);
        }

        return new Animation<>(BOMB_FRAME_DURATION, frames);
    }

    private void createFallbackAnimations() {
        // Create fallback animations with colored rectangles
        TextureRegion[] fallbackFrames = new TextureRegion[1];

        // Create a simple colored texture
        com.badlogic.gdx.graphics.Pixmap pixmap = new com.badlogic.gdx.graphics.Pixmap(1, 1, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        pixmap.setColor(0.2f, 0.2f, 0.2f, 1f); // Dark gray
        pixmap.fill();
        Texture fallbackTexture = new Texture(pixmap);
        pixmap.dispose();

        fallbackFrames[0] = new TextureRegion(fallbackTexture);

        bombOnAnimation = new Animation<>(BOMB_FRAME_DURATION, fallbackFrames);
        explosionAnimation = new Animation<>(EXPLOSION_FRAME_DURATION, fallbackFrames);
    }

    public void update(float deltaTime) {
        stateTime += deltaTime;

        switch (currentState) {
            case ON:
                // Countdown to explosion
                explosionTimer -= deltaTime;
                if (explosionTimer <= 0) {
                    currentState = BombState.EXPLODING;
                    stateTime = 0f;
                }
                break;

            case EXPLODING:
                // Play explosion animation
                if (explosionAnimation.isAnimationFinished(stateTime)) {
                    currentState = BombState.EXPLODED;
                    exploded = true;
                }
                break;

            case EXPLODED:
                // Bomb has finished exploding
                break;
        }
    }

    public void render(SpriteBatch batch) {
        if (exploded) return;

        TextureRegion currentFrame = null;

        switch (currentState) {
            case ON:
                currentFrame = bombOnAnimation.getKeyFrame(stateTime, true);
                break;
            case EXPLODING:
                currentFrame = explosionAnimation.getKeyFrame(stateTime, false);
                break;
        }

        if (currentFrame != null) {
            batch.draw(currentFrame, position.x, position.y, BOMB_SIZE, BOMB_SIZE);
        }
    }

    // Getters
    public Vector2 getPosition() { return position; }
    public Rectangle getBounds() { return bounds; }
    public boolean isExploded() { return exploded; }
    public BombState getCurrentState() { return currentState; }
    public float getExplosionTimer() { return explosionTimer; }
    public float getExplosionRadius() { return EXPLOSION_RADIUS; }
    public boolean hasExploded() { return hasExploded; }

    // Check if player is in explosion range
    public boolean isPlayerInExplosionRange(Vector2 playerPosition, float playerWidth, float playerHeight) {
        if (currentState != BombState.EXPLODING) return false;

        // Calculate distance between bomb center and player center
        float bombCenterX = position.x + BOMB_SIZE / 2;
        float bombCenterY = position.y + BOMB_SIZE / 2;
        float playerCenterX = playerPosition.x + playerWidth / 2;
        float playerCenterY = playerPosition.y + playerHeight / 2;

        float distance = (float) Math.sqrt(
            Math.pow(bombCenterX - playerCenterX, 2) +
            Math.pow(bombCenterY - playerCenterY, 2)
        );

        return distance <= EXPLOSION_RADIUS;
    }

    @Override
    public void dispose() {
        // Dispose of textures if needed
        // Note: In a real game, you might want to use a texture manager
        // to avoid disposing textures that might be reused
    }
}
