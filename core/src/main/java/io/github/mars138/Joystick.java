package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.MathUtils;

/**
 * Simple joystick for left/right movement control (digital only)
 */
public class Joystick {
    private Texture joystickTexture;
    private Texture knobTexture;
    private Vector2 joystickCenter;
    private Vector2 knobPosition;
    private Vector2 knobCenter;
    private float joystickRadius;
    private float knobRadius;

    // Input handling
    private boolean isPressed = false;
    private int pointer = -1;
    private Vector2 touchPosition = new Vector2();

    // Output values (digital only)
    private boolean moveLeft = false;
    private boolean moveRight = false;

    public Joystick(float centerX, float centerY, float radius) {
        this.joystickCenter = new Vector2(centerX, centerY);
        this.knobCenter = new Vector2(centerX, centerY);
        this.knobPosition = new Vector2(centerX, centerY);
        this.joystickRadius = radius;
        this.knobRadius = radius * 0.4f; // Knob is 40% of joystick size

        // Load textures
        loadTextures();
    }

    private void loadTextures() {
        try {
            // Load joystick background (controller.png)
            joystickTexture = new Texture(Gdx.files.internal("add/controller.png"));

            // Create knob texture (simple circle)
            knobTexture = createKnobTexture();
        } catch (Exception e) {
            Gdx.app.error("Joystick", "Failed to load textures: " + e.getMessage());
            // Create fallback textures
            joystickTexture = createFallbackJoystickTexture();
            knobTexture = createKnobTexture();
        }
    }

    private Texture createKnobTexture() {
        int size = (int)(knobRadius * 2);
        com.badlogic.gdx.graphics.Pixmap pixmap = new com.badlogic.gdx.graphics.Pixmap(size, size, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        pixmap.setColor(1f, 1f, 1f, 0.8f); // White with transparency
        pixmap.fillCircle(size / 2, size / 2, size / 2);

        // Add border
        pixmap.setColor(0.2f, 0.2f, 0.2f, 1f); // Dark border
        pixmap.drawCircle(size / 2, size / 2, size / 2);

        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    private Texture createFallbackJoystickTexture() {
        int size = (int)(joystickRadius * 2);
        com.badlogic.gdx.graphics.Pixmap pixmap = new com.badlogic.gdx.graphics.Pixmap(size, size, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);

        // Outer ring
        pixmap.setColor(0.3f, 0.3f, 0.3f, 0.7f);
        pixmap.fillCircle(size / 2, size / 2, size / 2);

        // Inner area
        pixmap.setColor(0.1f, 0.1f, 0.1f, 0.5f);
        pixmap.fillCircle(size / 2, size / 2, (int)(size / 2 * 0.8f));

        // Center dot
        pixmap.setColor(0.5f, 0.5f, 0.5f, 0.8f);
        pixmap.fillCircle(size / 2, size / 2, 3);

        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    public void update() {
        // Handle touch input (works for both touch and mouse)
        boolean isTouching = Gdx.input.isTouched();

        if (isTouching) {
            if (!isPressed) {
                // Check if touch is within joystick area
                Vector2 touchPos = getTouchPosition();
                float distance = joystickCenter.dst(touchPos);

                if (distance <= joystickRadius * 1.5f) { // Slightly larger activation area
                    isPressed = true;
                    touchPosition.set(touchPos);
                    updateKnobPosition(touchPos);
                }
            } else {
                // Continue tracking
                Vector2 touchPos = getTouchPosition();
                updateKnobPosition(touchPos);
            }
        } else {
            // Touch released
            if (isPressed) {
                isPressed = false;
                // Return knob to center
                knobPosition.set(joystickCenter);
                knobCenter.set(joystickCenter);
                moveLeft = false;
                moveRight = false;
            }
        }
    }

    private Vector2 getTouchPosition() {
        // Get screen coordinates (LibGDX coordinate system: bottom-left origin)
        float screenX = Gdx.input.getX();
        float screenY = Gdx.graphics.getHeight() - Gdx.input.getY(); // Flip Y coordinate
        return new Vector2(screenX, screenY);
    }

    private void updateKnobPosition(Vector2 touchPos) {
        Vector2 direction = new Vector2(touchPos).sub(joystickCenter);
        float distance = direction.len();

        if (distance > joystickRadius) {
            // Clamp to joystick boundary
            direction.nor().scl(joystickRadius);
            knobPosition.set(joystickCenter).add(direction);
        } else {
            knobPosition.set(touchPos);
        }

        knobCenter.set(knobPosition);

        // Simple digital output - only left/right
        float threshold = joystickRadius * 0.3f; // 30% of joystick radius as threshold

        if (direction.x < -threshold) {
            moveLeft = true;
            moveRight = false;
        } else if (direction.x > threshold) {
            moveLeft = false;
            moveRight = true;
        } else {
            // In center zone - no movement
            moveLeft = false;
            moveRight = false;
        }
    }

    public void render(SpriteBatch batch) {
        if (joystickTexture != null) {
            // Render joystick background
            batch.draw(joystickTexture,
                joystickCenter.x - joystickRadius,
                joystickCenter.y - joystickRadius,
                joystickRadius * 2,
                joystickRadius * 2);
        }

        if (knobTexture != null) {
            // Render knob
            batch.draw(knobTexture,
                knobPosition.x - knobRadius,
                knobPosition.y - knobRadius,
                knobRadius * 2,
                knobRadius * 2);
        }
    }

    // Getters for output values
    public boolean getMoveLeft() {
        return moveLeft;
    }

    public boolean getMoveRight() {
        return moveRight;
    }

    public boolean isActive() {
        return isPressed;
    }

    public void setPosition(float x, float y) {
        joystickCenter.set(x, y);
        knobCenter.set(x, y);
        knobPosition.set(x, y);
    }

    public void setRadius(float radius) {
        this.joystickRadius = radius;
        this.knobRadius = radius * 0.4f;
    }

    public void dispose() {
        if (joystickTexture != null) {
            joystickTexture.dispose();
        }
        if (knobTexture != null) {
            knobTexture.dispose();
        }
    }
}
