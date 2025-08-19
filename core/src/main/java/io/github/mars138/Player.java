package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.physics.box2d.Body;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.HashSet;
import java.util.Set;

public class Player {
    // Position and movement - Optimized for higher FPS
    private Vector2 position;
    private Vector2 velocity;
    private float speed = 300f; // pixels/sec horizontal
    private float jumpForce = 500f; // pixels force for jump
    private boolean isOnGround = false;

    // Use Box2D physics
    private Rectangle bounds;
    private TileMap tileMap;
    private Body playerBody;

    // Animation
    private AnimationManager animationManager;
    private PlayerState currentState = PlayerState.IDLE;
    private float stateTime = 0f;
    private float deadTimer = 0f; // Timer for death state

    // Player properties
    private int health = 100;
    private int maxHealth = 100;
    private boolean facingRight = true;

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

    public Player(float x, float y, TileMap tileMap) {
        position = new Vector2(x, y);
        velocity = new Vector2(0, 0);
        bounds = new Rectangle(x, y, 64, 64);
        bombs = new ArrayList<Bomb>();
        damagedBombs = new HashSet<Bomb>();
        this.tileMap = tileMap;

        // Create Box2D body for player
        if (tileMap != null && tileMap.getBox2DWorld() != null) {
            playerBody = tileMap.getBox2DWorld().createPlayerBody(x, y, bounds.width, bounds.height);
        }

        // Initialize animation manager
        animationManager = new AnimationManager();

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

        moveLeft = false;
        moveRight = false;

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

        // Horizontal velocity (pixels/sec)
        float xVel = 0f;
        if (moveLeft) xVel = -speed;
        else if (moveRight) xVel = speed;

        // Apply horizontal velocity via Box2D (conversion done inside helper)
        if (tileMap != null && tileMap.getBox2DWorld() != null) {
            // Jump
            if (jumpPressed && isOnGround) {
                tileMap.getBox2DWorld().applyPlayerForce(0, jumpForce);
                isOnGround = false;
                jumpPressed = false;
            }

            // Set horizontal velocity preserving current vertical velocity
            Vector2 currVel = tileMap.getBox2DWorld().getPlayerVelocity();
            tileMap.getBox2DWorld().setPlayerVelocity(xVel, currVel.y);

            // Step world and sync position/velocity
            tileMap.getBox2DWorld().update(deltaTime);
            Vector2 boxPos = tileMap.getBox2DWorld().getPlayerPosition();
            Vector2 boxVel = tileMap.getBox2DWorld().getPlayerVelocity();
            position.set(boxPos);
            velocity.set(boxVel);
            bounds.x = position.x;
            bounds.y = position.y;
            isOnGround = tileMap.getBox2DWorld().isPlayerOnGround();
        } else {
            // Fallback simple motion if Box2D not present
            position.x += xVel * deltaTime;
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
            deadTimer += deltaTime;
            if (deadTimer >= 1.0f) {
                System.out.println("Player disappearing after death...");
                currentState = PlayerState.DISAPPEARED;
                deadTimer = 0f;
            }
        } else if (currentState == PlayerState.DISAPPEARED) {
            System.out.println("Player is disappeared, staying in disappeared state");
        } else if (currentState == PlayerState.HIT) {
            if (stateTime >= 0.9f) {
                System.out.println("HIT animation finished, returning to movement state");
                if (!isOnGround) {
                    if (velocity.y > 0) currentState = PlayerState.JUMP;
                    else currentState = PlayerState.FALL;
                } else if (Math.abs(velocity.x) > 0.1f) {
                    currentState = PlayerState.RUN;
                } else {
                    currentState = PlayerState.IDLE;
                }
                stateTime = 0f;
            } else {
                System.out.println("HIT animation still playing, time: " + stateTime + "/0.9s");
            }
        } else {
            if (!isOnGround) {
                if (velocity.y > 0) currentState = PlayerState.JUMP;
                else currentState = PlayerState.FALL;
            } else if (Math.abs(velocity.x) > 0.1f) {
                currentState = PlayerState.RUN;
            } else {
                currentState = PlayerState.IDLE;
            }
        }

        animationManager.update(deltaTime, currentState);
    }

    private void updateBombs(float deltaTime) {
        if (bombCooldown > 0) bombCooldown -= deltaTime;

        if (placeBombPressed && bombCooldown <= 0 && isOnGround) {
            placeBomb();
            bombCooldown = BOMB_COOLDOWN_TIME;
            placeBombPressed = false;
        }

        Iterator<Bomb> iterator = bombs.iterator();
        while (iterator.hasNext()) {
            Bomb bomb = iterator.next();
            bomb.update(deltaTime);

            if (bomb.getCurrentState() == Bomb.BombState.EXPLODING) {
                if (bomb.isPlayerInExplosionRange(position, bounds.width, bounds.height)) {
                    if (!damagedBombs.contains(bomb)) {
                        System.out.println("Player hit by bomb explosion!");
                        System.out.println("Current health before explosion: " + health);
                        takeDamage(20);
                        System.out.println("Current health after explosion: " + health);
                        damagedBombs.add(bomb);
                    } else {
                        System.out.println("Player already damaged by this bomb, skipping...");
                    }
                }
            }

            if (bomb.isExploded()) {
                damagedBombs.remove(bomb);
                iterator.remove();
            }
        }
    }

    private void placeBomb() {
        float bombX = position.x + bounds.width / 2 - 40;
        float bombY = position.y;
        Bomb newBomb = new Bomb(bombX, bombY);
        bombs.add(newBomb);
        System.out.println("Bomb placed at: (" + bombX + ", " + bombY + ")");
    }

    private void updateBounds() {
        bounds.x = position.x;
        bounds.y = position.y;
    }

    public void render(SpriteBatch batch) {
        if (currentState == PlayerState.DISAPPEARED) {
            for (Bomb bomb : bombs) {
                bomb.render(batch);
            }
            return;
        }

        TextureRegion currentFrame = animationManager.getCurrentFrame();
        if (currentFrame != null) {
            batch.draw(currentFrame,
                facingRight ? position.x : position.x + bounds.width,
                position.y,
                facingRight ? bounds.width : -bounds.width,
                bounds.height);
        }

        for (Bomb bomb : bombs) {
            bomb.render(batch);
        }
    }

    public void takeDamage(int damage) {
        int oldHealth = health;
        System.out.println("Before damage - Health: " + health + ", MaxHealth: " + maxHealth);
        health = Math.max(0, health - damage);
        System.out.println("Damage calculation - Requested: " + damage + ", Actual: " + damage);
        System.out.println("Player took " + damage + " damage. Health: " + oldHealth + " -> " + health);
        if (health <= 0) {
            currentState = PlayerState.DEAD;
            stateTime = 0f;
            System.out.println("Player is DEAD!");
        } else if (oldHealth > health) {
            currentState = PlayerState.HIT;
            stateTime = 0f;
            System.out.println("Player is HIT! State changed to HIT");
        }
    }

    public void heal(int amount) { health = Math.min(maxHealth, health + amount); }
    public void addBomb() { bombCount = Math.min(maxBombCount, bombCount + 1); }
    public void refillBombs() { bombCount = maxBombCount; }
    public void resetPlayer() {
        health = maxHealth;
        currentState = PlayerState.IDLE;
        stateTime = 0f;
        deadTimer = 0f;
        bombs.clear();
        damagedBombs.clear();
        setPosition(400, 100);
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
    public void setPosition(float x, float y) { position.set(x, y); updateBounds(); }
    public void setSpeed(float speed) { this.speed = speed; }
    public void setJumpForce(float jumpForce) { this.jumpForce = jumpForce; }

    public enum PlayerState {
        IDLE, RUN, JUMP, FALL, HIT, DEAD, DISAPPEARED, DOOR_IN, DOOR_OUT
    }
}
