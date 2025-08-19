package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.HashSet;
import java.util.Set;

public class Player {
    // Position and movement - Optimized for higher FPS
    private Vector2 position;
    private Vector2 velocity;
    private float speed = 300f; // Increased from 200f for smoother movement
    private float jumpForce = 500f; // Increased from 400f for better jump feel
    private boolean isOnGround = false;

    // Physics - Optimized for higher FPS
    private float gravity = -1000f; // Increased from -800f for more responsive physics
    private Rectangle bounds;

    // Animation
    private AnimationManager animationManager;
    private PlayerState currentState = PlayerState.IDLE;
    private float stateTime = 0f;
    private float deadTimer = 0f; // Timer for death state

    // Player properties
    private int health = 100;
    private int maxHealth = 100;
    private boolean facingRight = true;

    // Hit effect properties - REMOVED

    // Bomb system
    private int bombCount = 999; // Unlimited bombs
    private int maxBombCount = 999; // Unlimited bombs
    private float bombCooldown = 0f;
    private static final float BOMB_COOLDOWN_TIME = 2.0f; // 2 seconds between bombs
    private ArrayList<Bomb> bombs;
    private Set<Bomb> damagedBombs; // Track which bombs have already damaged the player
    private boolean placeBombPressed = false;

    // Input handling
    private boolean moveLeft = false;
    private boolean moveRight = false;
    private boolean jumpPressed = false;

    public Player(float x, float y) {
        position = new Vector2(x, y);
        velocity = new Vector2(0, 0);
        bounds = new Rectangle(x, y, 64, 64); // Increased size from 32x32 to 64x64
        bombs = new ArrayList<Bomb>();
        damagedBombs = new HashSet<Bomb>();

        // Initialize animation manager
        animationManager = new AnimationManager();

        // Debug: Check initial health values
        System.out.println("Player created - Initial Health: " + health + ", MaxHealth: " + maxHealth);
    }

    public void update(float deltaTime) {
        handleInput();
        updateMovement(deltaTime);
        updateAnimation(deltaTime);
        updateBounds();
        updateBombs(deltaTime);
    }

    private void handleInput() {
        // Don't handle input if player is dead
        if (currentState == PlayerState.DEAD) {
            return;
        }

        // Reset movement flags
        moveLeft = false;
        moveRight = false;

        // Keyboard input
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) {
            moveLeft = true;
            facingRight = false;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) {
            moveRight = true;
            facingRight = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            placeBombPressed = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.W) || Gdx.input.isKeyJustPressed(Input.Keys.UP)) {
            jumpPressed = true;
        }
    }

    private void updateMovement(float deltaTime) {
        // Don't update movement if player is dead
        if (currentState == PlayerState.DEAD) {
            return;
        }

        // Horizontal movement
        if (moveLeft) {
            velocity.x = -speed;
        } else if (moveRight) {
            velocity.x = speed;
        } else {
            velocity.x = 0;
        }

        // Jumping
        if (jumpPressed && isOnGround) {
            velocity.y = jumpForce;
            isOnGround = false;
            jumpPressed = false;
        }

        // Apply gravity
        if (!isOnGround) {
            velocity.y += gravity * deltaTime;
        }

        // Update position
        position.x += velocity.x * deltaTime;
        position.y += velocity.y * deltaTime;

        // Simple ground collision (you can expand this later)
        if (position.y <= 0) {
            position.y = 0;
            velocity.y = 0;
            isOnGround = true;
        }

        // Screen boundaries
        if (position.x < 0) position.x = 0;
        if (position.x > Gdx.graphics.getWidth() - bounds.width) {
            position.x = Gdx.graphics.getWidth() - bounds.width;
        }
    }

        private void updateAnimation(float deltaTime) {
        stateTime += deltaTime;

        // Update state based on movement (only if not hitting, dead, or disappeared)
        if (currentState == PlayerState.DEAD) {
            // Handle death state
            deadTimer += deltaTime;
            if (deadTimer >= 1.0f) { // After 1 second
                System.out.println("Player disappearing after death...");
                currentState = PlayerState.DISAPPEARED; // Set to disappeared state
                deadTimer = 0f;
            }
        } else if (currentState == PlayerState.DISAPPEARED) {
            // Stay in DISAPPEARED state - don't change
            System.out.println("Player is disappeared, staying in disappeared state");
        } else if (currentState == PlayerState.HIT) {
            // Check if HIT animation is finished (8 frames * 0.05s = 0.4s + 0.5s extra = 0.9s total)
            if (stateTime >= 0.9f) {
                System.out.println("HIT animation finished, returning to movement state");
                // HIT animation finished, return to normal movement
                if (!isOnGround) {
                    if (velocity.y > 0) {
                        currentState = PlayerState.JUMP;
                    } else {
                        currentState = PlayerState.FALL;
                    }
                } else if (Math.abs(velocity.x) > 0.1f) {
                    currentState = PlayerState.RUN;
                } else {
                    currentState = PlayerState.IDLE;
                }
                stateTime = 0f; // Reset state time for next animation
            } else {
                System.out.println("HIT animation still playing, time: " + stateTime + "/0.9s");
            }
            // If HIT animation is still playing, stay in HIT state
        } else {
            // Normal movement states
            if (!isOnGround) {
                if (velocity.y > 0) {
                    currentState = PlayerState.JUMP;
                } else {
                    currentState = PlayerState.FALL;
                }
            } else if (Math.abs(velocity.x) > 0.1f) {
                currentState = PlayerState.RUN;
            } else {
                currentState = PlayerState.IDLE;
            }
        }

        // Update animation
        animationManager.update(deltaTime, currentState);
    }

    private void updateBombs(float deltaTime) {
        // Update bomb cooldown
        if (bombCooldown > 0) {
            bombCooldown -= deltaTime;
        }

        // Handle bomb placement - only when on ground
        if (placeBombPressed && bombCooldown <= 0 && isOnGround) {
            placeBomb();
            bombCooldown = BOMB_COOLDOWN_TIME;
            placeBombPressed = false;
        }

        // Update existing bombs and check collision
        Iterator<Bomb> iterator = bombs.iterator();
        while (iterator.hasNext()) {
            Bomb bomb = iterator.next();
            bomb.update(deltaTime);

            // Check if player is hit by bomb explosion
            if (bomb.getCurrentState() == Bomb.BombState.EXPLODING) {
                if (bomb.isPlayerInExplosionRange(position, bounds.width, bounds.height)) {
                    // Only damage player once per bomb explosion
                    if (!damagedBombs.contains(bomb)) {
                        System.out.println("Player hit by bomb explosion!");
                        System.out.println("Current health before explosion: " + health);
                        takeDamage(20); // Take damage from explosion
                        // HIT state is now set in takeDamage() method
                        System.out.println("Current health after explosion: " + health);

                        // Mark this bomb as having damaged the player
                        damagedBombs.add(bomb);
                    } else {
                        System.out.println("Player already damaged by this bomb, skipping...");
                    }
                }
            }

            // Remove exploded bombs
            if (bomb.isExploded()) {
                // Remove from damaged bombs set when bomb is removed
                damagedBombs.remove(bomb);
                iterator.remove();
            }
        }
    }

        private void placeBomb() {
        // Place bomb at player's feet (unlimited bombs)
        float bombX = position.x + bounds.width / 2 - 40; // Center bomb on player (adjusted for 80x80 bomb)
        float bombY = position.y;

        // Create a new bomb with assets
        Bomb newBomb = new Bomb(bombX, bombY);
        bombs.add(newBomb);
        System.out.println("Bomb placed at: (" + bombX + ", " + bombY + ")");
    }

    private void updateBounds() {
        bounds.x = position.x;
        bounds.y = position.y;
    }

            public void render(SpriteBatch batch) {
        // Don't render player if disappeared
        if (currentState == PlayerState.DISAPPEARED) {
            // Only render bombs when player disappeared
            for (Bomb bomb : bombs) {
                bomb.render(batch);
            }
            return;
        }

        // Render player (including when dead for Dead Hit animation)
        TextureRegion currentFrame = animationManager.getCurrentFrame();
        if (currentFrame != null) {
            float drawX = facingRight ? position.x : position.x + bounds.width;
            float drawY = position.y;

            batch.draw(currentFrame,
                facingRight ? position.x : position.x + bounds.width,
                position.y,
                facingRight ? bounds.width : -bounds.width,
                bounds.height);
        }

        // Render bombs
        for (Bomb bomb : bombs) {
            bomb.render(batch);
        }
    }

        public void takeDamage(int damage) {
        int oldHealth = health;

        // Debug: Check current health before damage
        System.out.println("Before damage - Health: " + health + ", MaxHealth: " + maxHealth);

        // Normal damage calculation - no more "leave 1 HP" logic
        health = Math.max(0, health - damage);

        System.out.println("Damage calculation - Requested: " + damage + ", Actual: " + damage);
        System.out.println("Player took " + damage + " damage. Health: " + oldHealth + " -> " + health);

        if (health <= 0) {
            currentState = PlayerState.DEAD;
            stateTime = 0f; // Reset animation time for death animation
            System.out.println("Player is DEAD!");
        } else if (oldHealth > health) {
            // Only set HIT state if we actually took damage and survived
            currentState = PlayerState.HIT;
            stateTime = 0f; // Reset animation time for hit animation
            System.out.println("Player is HIT! State changed to HIT");
        }
    }

    public void heal(int amount) {
        health = Math.min(maxHealth, health + amount);
    }

    public void addBomb() {
        bombCount = Math.min(maxBombCount, bombCount + 1);
    }

    public void refillBombs() {
        bombCount = maxBombCount;
    }

    public void resetPlayer() {
        health = maxHealth;
        currentState = PlayerState.IDLE;
        stateTime = 0f;
        deadTimer = 0f; // Reset death timer
        // Clear all bombs
        bombs.clear();
        // Clear damaged bombs tracking
        damagedBombs.clear();
        // Reset position to starting position
        setPosition(400, 100); // You can adjust these coordinates

        System.out.println("Player reset - Health: " + health + ", MaxHealth: " + maxHealth);
    }

    // Getters
    public Vector2 getPosition() { return position; }
    public Vector2 getVelocity() { return velocity; }
    public Rectangle getBounds() { return bounds; }
    public int getHealth() { return health; }
    public int getMaxHealth() { return maxHealth; }
    public PlayerState getCurrentState() { return currentState; }
    public boolean isFacingRight() { return facingRight; }
    public int getBombCount() { return bombCount; }
    public int getMaxBombCount() { return maxBombCount; }
    public float getBombCooldown() { return bombCooldown; }
    public ArrayList<Bomb> getBombs() { return bombs; }

    // Setters
    public void setPosition(float x, float y) {
        position.set(x, y);
        updateBounds();
    }
    public void setSpeed(float speed) { this.speed = speed; }
    public void setJumpForce(float jumpForce) { this.jumpForce = jumpForce; }

    public enum PlayerState {
        IDLE, RUN, JUMP, FALL, HIT, DEAD, DISAPPEARED, DOOR_IN, DOOR_OUT
    }
}
