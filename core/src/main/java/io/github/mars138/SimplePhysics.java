package io.github.mars138;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayList;
import java.util.List;

public class SimplePhysics {
    private List<Rectangle> tileRects;
    private Rectangle playerBounds;
    private Vector2 playerPosition;
    private Vector2 playerVelocity;
    private boolean isOnGround;

    // Physics constants
    private static final float GRAVITY = -1000f;
    private static final float GROUND_FRICTION = 0.8f;
    private static final float AIR_RESISTANCE = 0.95f;

    public SimplePhysics() {
        tileRects = new ArrayList<>();
        playerBounds = new Rectangle();
        playerPosition = new Vector2();
        playerVelocity = new Vector2();
        isOnGround = false;

        System.out.println("Simple Physics system created");
    }

    public void createTileCollisions(int[][] mapData, int tileSize) {
        tileRects.clear();

        // Create collision rectangles for each solid tile (value 1)
        for (int y = 0; y < mapData.length; y++) {
            for (int x = 0; x < mapData[y].length; x++) {
                if (mapData[y][x] == 1) { // Solid tile
                    Rectangle tileRect = new Rectangle(
                        x * tileSize,
                        (mapData.length - 1 - y) * tileSize,
                        tileSize,
                        tileSize
                    );
                    tileRects.add(tileRect);
                }
            }
        }

        System.out.println("Created " + tileRects.size() + " tile collision rectangles");
    }

    public void setPlayerBounds(float x, float y, float width, float height) {
        playerBounds.set(x, y, width, height);
        playerPosition.set(x, y);
    }

    public void update(float deltaTime) {
        // Apply gravity
        if (!isOnGround) {
            playerVelocity.y += GRAVITY * deltaTime;
        }

        // Apply air resistance
        if (!isOnGround) {
            playerVelocity.x *= AIR_RESISTANCE;
        } else {
            // Ground friction
            playerVelocity.x *= GROUND_FRICTION;
        }

        // Update position
        Vector2 newPosition = new Vector2(playerPosition);
        newPosition.x += playerVelocity.x * deltaTime;
        newPosition.y += playerVelocity.y * deltaTime;

        // Check collisions
        Rectangle newBounds = new Rectangle(newPosition.x, newPosition.y, playerBounds.width, playerBounds.height);

        // Horizontal collision
        if (checkCollision(newBounds)) {
            newPosition.x = playerPosition.x; // Revert X movement
            playerVelocity.x = 0; // Stop horizontal movement
        }

        // Vertical collision (ground check)
        Rectangle groundCheck = new Rectangle(newPosition.x, newPosition.y - 1, playerBounds.width, 1);
        isOnGround = checkCollision(groundCheck);

        if (isOnGround && playerVelocity.y < 0) {
            // Snap to ground
            float groundY = findGroundY(newPosition.x);
            newPosition.y = groundY + playerBounds.height;
            playerVelocity.y = 0;
        }

        // Update final position
        playerPosition.set(newPosition);
        playerBounds.x = playerPosition.x;
        playerBounds.y = playerPosition.y;
    }

        public boolean checkCollision(Rectangle rect) {
        for (Rectangle tileRect : tileRects) {
            if (rect.overlaps(tileRect)) {
                return true;
            }
        }
        return false;
    }

    public float findGroundY(float playerX) {
        // Find the highest ground tile at player's X position
        for (Rectangle tileRect : tileRects) {
            if (playerX >= tileRect.x && playerX < tileRect.x + tileRect.width) {
                return tileRect.y;
            }
        }
        return 0; // Default ground level
    }

    public void applyForce(float forceX, float forceY) {
        playerVelocity.x += forceX;
        playerVelocity.y += forceY;
    }

    public void setVelocity(float velocityX, float velocityY) {
        playerVelocity.set(velocityX, velocityY);
    }

    public Vector2 getPosition() {
        return new Vector2(playerPosition);
    }

    public Vector2 getVelocity() {
        return new Vector2(playerVelocity);
    }

    public boolean isOnGround() {
        return isOnGround;
    }

    public Rectangle getPlayerBounds() {
        return new Rectangle(playerBounds);
    }

    // Getters
    public List<Rectangle> getTileRects() { return tileRects; }
}
