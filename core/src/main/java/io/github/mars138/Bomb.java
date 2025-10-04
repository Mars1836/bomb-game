package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;

public class Bomb implements Disposable {
        // Position and bounds
    private Vector2 position;
    private Rectangle bounds;
    private static final float BOMB_SIZE = 48f; // Smaller bomb size

    // Bomb states
    private BombState currentState = BombState.ON; // Start directly in ON state
    private float stateTime = 0f;
    private float explosionTimer = 3.0f; // 3 seconds until explosion
    private boolean exploded = false;

    // Explosion properties
    private static final float EXPLOSION_RADIUS = 96f; // Larger damage radius
    private static final float EXPLOSION_SIZE = 128f; // Visual size of explosion animation
    private boolean hasExploded = false; // Track if explosion has already happened
    // Knockback control
    private float lastKnockTime = -1f;

    // Animations
    private Animation<TextureRegion> bombOnAnimation;
    private Animation<TextureRegion> bombOffAnimation;
    private Animation<TextureRegion> explosionAnimation;

    // Animation timing - Optimized for higher FPS
    private static final float BOMB_FRAME_DURATION = 0.08f;      // slightly faster idle/on animation
    private static final float EXPLOSION_FRAME_DURATION = 0.02f; // faster, shorter explosion animation

    public enum BombState {
        ON, EXPLODING, EXPLODED, BOMB_BLOWN
    }

    private final Object owner; // who placed this bomb (player or enemy); used for friendly-fire rules
    private Body body; // optional Box2D body for physics fall/inertia
    private Box2DWorld box2DWorld; // Reference to physics world for explosion effects
    private boolean hasHitGround = false; // Track if bomb has hit ground
    private boolean blown = false; // Track if bomb has been blown by Cucumber
    private boolean canBeReignited = true; // Track if blown bomb can be reignited by nearby explosions

    public Bomb(float x, float y) {
        this(x, y, null, null, 0f, 0f);
    }

    public Bomb(float x, float y, Object owner) {
        this(x, y, owner, null, 0f, 0f);
    }

    public Bomb(float x, float y, Object owner, Box2DWorld world, float initialVelX, float initialVelY) {
        position = new Vector2(x, y);
        bounds = new Rectangle(x, y, BOMB_SIZE, BOMB_SIZE);
        this.owner = owner;
        this.box2DWorld = world;
        if (world != null) {
            // Create a dynamic body for bomb with initial velocity
            this.body = world.createBombBody(x, y, BOMB_SIZE, initialVelX, initialVelY);
        }
        loadAnimations();
    }

    private void loadAnimations() {
        try {
            // Load bomb on animation (active bomb) - start directly in ON state
            bombOnAnimation = loadAnimation("Pirate Bomb/Sprites/7-Objects/1-BOMB/2-Bomb On2/", 10, BOMB_FRAME_DURATION);

            // Load bomb off animation (blown bomb)
            bombOffAnimation = loadAnimation("Pirate Bomb/Sprites/7-Objects/1-BOMB/1-Bomb Off/", 1, BOMB_FRAME_DURATION);

            // Load explosion animation
            explosionAnimation = loadAnimation("Pirate Bomb/Sprites/7-Objects/1-BOMB/3-Explotion/", 9, EXPLOSION_FRAME_DURATION);

        } catch (Exception e) {
            Gdx.app.error("Bomb", "Error loading bomb animations: " + e.getMessage());
            createFallbackAnimations();
        }
    }

    private Animation<TextureRegion> loadAnimation(String path, int frameCount, float frameDuration) {
        TextureRegion[] frames = new TextureRegion[frameCount];

        for (int i = 0; i < frameCount; i++) {
            String framePath = path + (i + 1) + ".png";
            Texture texture = new Texture(Gdx.files.internal(framePath));
            frames[i] = new TextureRegion(texture);
        }

        return new Animation<>(frameDuration, frames);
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

        // Sync physics position if using Box2D
        if (body != null) {
            Vector2 wp = body.getPosition();
            // body position is center in meters; convert to pixel bottom-left
            float px = wp.x * 64f - BOMB_SIZE / 2f;
            float py = wp.y * 64f - BOMB_SIZE / 2f;
            position.set(px, py);
            bounds.setPosition(px, py);

            // Check velocity for force stop
            Vector2 velocity = body.getLinearVelocity();

            // Sau khi bị sút, giữ damping thấp trong một khoảng ngắn để nảy/bay tự nhiên hơn
            boolean inKnockWindow = (lastKnockTime >= 0f) && ((stateTime - lastKnockTime) < 0.6f);
            // Tăng lực hãm khi lăn thẳng trên mặt đất để dừng nhanh hơn (ngoài cửa sổ sút)
            boolean rollingOnGround = Math.abs(velocity.y) < 0.15f; // gần như không bay lên/xuống
            if (inKnockWindow) {
                body.setLinearDamping(0.05f);
                body.setAngularDamping(0.05f);
            } else if (rollingOnGround) {
                body.setLinearDamping(8.0f);   // hãm mạnh theo phương ngang
                body.setAngularDamping(8.0f);  // giảm quay để không lăn lâu
            } else {
                body.setLinearDamping(0.2f);   // mặc định khi đang bay/nảy
                body.setAngularDamping(0.2f);
            }

            // Force stop bomb khi velocity rất nhỏ (cho phép nảy trước đó)
            if (!inKnockWindow && velocity.len() < 0.4f && rollingOnGround) {
                body.setLinearVelocity(0f, 0f);
                body.setAngularVelocity(0f);
                // Chuyển thành StaticBody để dừng hoàn toàn
                body.setType(com.badlogic.gdx.physics.box2d.BodyDef.BodyType.StaticBody);
            }
        }

        switch (currentState) {
            case ON:
                // Countdown to explosion (only if not blown)
                if (!blown) {
                    explosionTimer -= deltaTime;
                    if (explosionTimer <= 0) {
                        currentState = BombState.EXPLODING;
                        stateTime = 0f;
                        // Freeze movement during explosion
                        if (body != null) {
                            body.setLinearVelocity(0f, 0f);
                            body.setAngularVelocity(0f);
                            body.setType(BodyDef.BodyType.StaticBody);
                        }
                    }
                }
                break;

            case BOMB_BLOWN:
                // Blown bombs don't explode and don't move
                if (body != null) {
                    body.setLinearVelocity(0f, 0f);
                    body.setAngularVelocity(0f);
                    body.setType(BodyDef.BodyType.StaticBody);
                }
                break;

            case EXPLODING:
                // Apply explosion force to dynamic objects (only once)
                if (!hasExploded && box2DWorld != null) {
                    float bombCenterX = position.x + BOMB_SIZE / 2f;
                    float bombCenterY = position.y + BOMB_SIZE / 2f;
					// Boost force a bit so enemies bounce noticeably
					box2DWorld.applyExplosionForce(bombCenterX, bombCenterY, EXPLOSION_RADIUS, 12.0f);
                    // Play boom sound effect
                    AudioManager.getInstance().playBoomSound();
                    hasExploded = true;
                }

                // Play explosion animation
                if (explosionAnimation.isAnimationFinished(stateTime)) {
                    currentState = BombState.EXPLODED;
                    exploded = true;
                    // Destroy physics body once finished
                    if (body != null) {
                        try { body.getWorld().destroyBody(body); } catch (Exception ignored) {}
                        body = null;
                    }
                }
                break;

            case EXPLODED:
                // Bomb has finished exploding
                break;
        }
    }

    // Apply a one-shot knock-away when hit by an enemy attack
    public boolean knockAway(float fromX, float fromY, float speedPxPerSec) {
        if (currentState != BombState.ON) return false;
        if (body == null) return false;
        // Debounce repeated hits within short window
        if (lastKnockTime >= 0f && (stateTime - lastKnockTime) < 0.6f) return false;

        float bombCenterX = position.x + BOMB_SIZE / 2f;
        float bombCenterY = position.y + BOMB_SIZE / 2f;
        float dirX = bombCenterX - fromX;
        float dirY = bombCenterY - fromY;
        float len = (float)Math.sqrt(dirX * dirX + dirY * dirY);
        if (len < 0.0001f) { dirX = 1f; dirY = 0f; len = 1f; }
        dirX /= len; dirY /= len;

        // Ensure dynamic so it can move
        if (body.getType() != com.badlogic.gdx.physics.box2d.BodyDef.BodyType.DynamicBody) {
            body.setType(com.badlogic.gdx.physics.box2d.BodyDef.BodyType.DynamicBody);
        }
        // Reduce damping right after hit so it flies out and spins
        body.setLinearDamping(0.05f);
        body.setAngularDamping(0.05f);

        // Convert px/s to m/s
        float speedMs = speedPxPerSec / 64f;
        // Cho quỹ đạo bay cao và có xoáy
        float vx = dirX * speedMs;
        float vy = (dirY * 0.5f) * speedMs + 6.0f; // đẩy lên mạnh hơn, kể cả khi dirY nhỏ/âm
        body.setLinearVelocity(vx, vy);
        body.setAngularVelocity((dirX >= 0f ? 1f : -1f) * 8.0f); // thêm xoáy để nảy nhiều hơn
        lastKnockTime = stateTime;
        return true;
    }

    // Expose whether the bomb is effectively stopped (good candidate to be kicked)
    public boolean isStationary() {
        if (currentState != BombState.ON) return false;
        if (body == null) return true; // no physics → treat as stationary
        if (body.getType() == com.badlogic.gdx.physics.box2d.BodyDef.BodyType.StaticBody) return true;
        Vector2 v = body.getLinearVelocity();
        return v.len() < 0.08f; // nearly stopped
    }

    // Check if bomb has been blown by Cucumber
    public boolean isBlown() {
        return blown;
    }

    // Set bomb as blown (called by Cucumber)
    public void setBlown(boolean blown) {
        this.blown = blown;
        if (blown) {
            currentState = BombState.BOMB_BLOWN;
            stateTime = 0f;
        }
    }

    // Reignite blown bomb (called when nearby bomb explodes)
    public void reignite() {
        if (blown && canBeReignited) {
            blown = false;
            currentState = BombState.ON;
            stateTime = 0f;
            // Reset explosion timer to give it a chance to explode
            explosionTimer = 1.5f; // 1.5 seconds to explode after reignition
        }
    }

    // Check if bomb can be reignited
    public boolean canBeReignited() {
        return canBeReignited;
    }

    public void render(SpriteBatch batch) {
        if (exploded) return;

        TextureRegion currentFrame = null;

        switch (currentState) {
            case ON:
                currentFrame = bombOnAnimation.getKeyFrame(stateTime, true);
                break;
            case BOMB_BLOWN:
                // Show bomb off animation
                currentFrame = bombOffAnimation.getKeyFrame(0f, true);
                break;
            case EXPLODING:
                currentFrame = explosionAnimation.getKeyFrame(stateTime, false);
                break;
        }

        if (currentFrame != null) {
            if (currentState == BombState.EXPLODING) {
                // Center the explosion around the bomb position
                float explosionX = position.x - (EXPLOSION_SIZE - BOMB_SIZE) / 2f;
                float explosionY = position.y - (EXPLOSION_SIZE - BOMB_SIZE) / 2f;
                batch.draw(currentFrame, explosionX, explosionY, EXPLOSION_SIZE, EXPLOSION_SIZE);
            } else if (currentState == BombState.BOMB_BLOWN) {
                // Draw bomb off animation normally (no dimming)
                batch.draw(currentFrame, position.x, position.y, BOMB_SIZE, BOMB_SIZE);
            } else {
                batch.draw(currentFrame, position.x, position.y, BOMB_SIZE, BOMB_SIZE);
            }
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

    // Allow caller to customize explosion time window
    public void setExplosionTimer(float seconds) {
        explosionTimer = Math.max(0f, seconds);
    }

    // Force this bomb to start exploding immediately (for chain reactions)
    public void triggerImmediateExplosion() {
        if (currentState == BombState.EXPLODED) return;
        // Move to EXPLODING state right away
        currentState = BombState.EXPLODING;
        stateTime = 0f;
        explosionTimer = 0f;
        // Freeze movement so it doesn't bounce while exploding
        if (body != null) {
            try {
                body.setLinearVelocity(0f, 0f);
                body.setAngularVelocity(0f);
                body.setType(BodyDef.BodyType.StaticBody);
            } catch (Exception ignore) {}
        }
        // Mark so explosion force will be applied once in update()
        hasExploded = false;
    }

    // Generic explosion range check for any actor-like rectangle
    public boolean isInExplosionRange(Vector2 targetPosition, float targetWidth, float targetHeight) {
        if (currentState != BombState.EXPLODING) return false;
        float bombCenterX = position.x + BOMB_SIZE / 2f;
        float bombCenterY = position.y + BOMB_SIZE / 2f;
        float targetCenterX = targetPosition.x + targetWidth / 2f;
        float targetCenterY = targetPosition.y + targetHeight / 2f;
        float dx = bombCenterX - targetCenterX;
        float dy = bombCenterY - targetCenterY;
        float distance = (float)Math.sqrt(dx * dx + dy * dy);
        return distance <= EXPLOSION_RADIUS;
    }

    // Friendly fire policy: bombs damage any actor, including the owner
    public boolean canDamage(Object actor) {
        return true;
    }

    @Override
    public void dispose() {
        // Dispose of textures if needed
        // Note: In a real game, you might want to use a texture manager
        // to avoid disposing textures that might be reused
    }
}
