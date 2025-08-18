package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;

public class Player {
    // Position and movement
    private Vector2 position;
    private Vector2 velocity;
    private float speed = 200f;
    private float jumpForce = 400f;
    private boolean isOnGround = false;

    // Physics
    private float gravity = -800f;
    private Rectangle bounds;

    // Animation
    private AnimationManager animationManager;
    private PlayerState currentState = PlayerState.IDLE;
    private float stateTime = 0f;

    // Player properties
    private int health = 100;
    private int maxHealth = 100;
    private boolean facingRight = true;

    // Input handling
    private boolean moveLeft = false;
    private boolean moveRight = false;
    private boolean jumpPressed = false;

    public Player(float x, float y) {
        position = new Vector2(x, y);
        velocity = new Vector2(0, 0);
        bounds = new Rectangle(x, y, 32, 32); // Default size, will be updated based on sprite

        // Initialize animation manager
        animationManager = new AnimationManager();
    }

    public void update(float deltaTime) {
        handleInput();
        updateMovement(deltaTime);
        updateAnimation(deltaTime);
        updateBounds();
    }

    private void handleInput() {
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
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || Gdx.input.isKeyJustPressed(Input.Keys.W) || Gdx.input.isKeyJustPressed(Input.Keys.UP)) {
            jumpPressed = true;
        }
    }

    private void updateMovement(float deltaTime) {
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

        // Update state based on movement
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

        // Update animation
        animationManager.update(deltaTime, currentState);
    }

    private void updateBounds() {
        bounds.x = position.x;
        bounds.y = position.y;
    }

    public void render(SpriteBatch batch) {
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
    }

    public void takeDamage(int damage) {
        health = Math.max(0, health - damage);
        if (health <= 0) {
            currentState = PlayerState.DEAD;
        }
    }

    public void heal(int amount) {
        health = Math.min(maxHealth, health + amount);
    }

    // Getters
    public Vector2 getPosition() { return position; }
    public Vector2 getVelocity() { return velocity; }
    public Rectangle getBounds() { return bounds; }
    public int getHealth() { return health; }
    public int getMaxHealth() { return maxHealth; }
    public PlayerState getCurrentState() { return currentState; }
    public boolean isFacingRight() { return facingRight; }

    // Setters
    public void setPosition(float x, float y) {
        position.set(x, y);
        updateBounds();
    }
    public void setSpeed(float speed) { this.speed = speed; }
    public void setJumpForce(float jumpForce) { this.jumpForce = jumpForce; }

    public enum PlayerState {
        IDLE, RUN, JUMP, FALL, HIT, DEAD, DOOR_IN, DOOR_OUT
    }
}
