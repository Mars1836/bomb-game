package io.github.mars138;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.List;

public class Box2DWorld implements Disposable {
    private World world;
    private List<Body> tileBodies;
    private Body playerBody;

    // Box2D uses meters, so we need to convert from pixels
    private static final float PIXELS_PER_METER = 64f; // 64 pixels = 1 meter

    public Box2DWorld() {
        // Create world with gravity (0, -9.8f) - negative Y for downward gravity
        world = new World(new Vector2(0, -9.8f), true);
        tileBodies = new ArrayList<>();

        System.out.println("Box2D World created with gravity: (0, -9.8)");
    }

    public void createTileBodies(int[][] mapData, int tileSize) {
        // Clear existing tile bodies
        for (Body body : tileBodies) {
            world.destroyBody(body);
        }
        tileBodies.clear();

        // Create static bodies for each solid tile (value 1)
        for (int y = 0; y < mapData.length; y++) {
            for (int x = 0; x < mapData[y].length; x++) {
                if (mapData[y][x] == 1) { // Solid tile
                    createTileBody(x, y, tileSize, mapData.length);
                }
            }
        }

        System.out.println("Created " + tileBodies.size() + " tile bodies");
    }

    private void createTileBody(int tileX, int tileY, int tileSize, int mapHeight) {
        // Convert tile coordinates to world coordinates (meters)
        float worldX = (tileX * tileSize + tileSize / 2f) / PIXELS_PER_METER;
        float worldY = ((mapHeight - 1 - tileY) * tileSize + tileSize / 2f) / PIXELS_PER_METER;

        // Create body definition for tile
        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.StaticBody; // Static - doesn't move
        bodyDef.position.set(worldX, worldY);

        // Create body in world
        Body body = world.createBody(bodyDef);

        // Create fixture (collision shape) for tile
        PolygonShape tileShape = new PolygonShape();
        float halfWidth = (tileSize / 2f) / PIXELS_PER_METER;
        float halfHeight = (tileSize / 2f) / PIXELS_PER_METER;
        tileShape.setAsBox(halfWidth, halfHeight);

        // Create fixture with no friction
        FixtureDef fixtureDef = new FixtureDef();
        fixtureDef.shape = tileShape;
        fixtureDef.friction = 0.0f;
        fixtureDef.restitution = 0.0f; // No bounce

        body.createFixture(fixtureDef);

        // Clean up shape
        tileShape.dispose();

        // Store body reference
        tileBodies.add(body);
    }

    public Body createPlayerBody(float pixelX, float pixelY, float width, float height) {
        // Convert pixel coordinates to world coordinates (meters)
        float worldX = (pixelX + width / 2f) / PIXELS_PER_METER;
        float worldY = (pixelY + height / 2f) / PIXELS_PER_METER;

        // Create body definition for player
        BodyDef bodyDef = new BodyDef();
        bodyDef.type = BodyDef.BodyType.DynamicBody; // Dynamic - affected by forces
        bodyDef.position.set(worldX, worldY);
        bodyDef.fixedRotation = true; // Prevent player from rotating

        // Create body in world
        playerBody = world.createBody(bodyDef);

        // Create fixture (collision shape) for player
        PolygonShape playerShape = new PolygonShape();
        float halfWidth = (width / 2f) / PIXELS_PER_METER;
        float halfHeight = (height / 2f) / PIXELS_PER_METER;
        playerShape.setAsBox(halfWidth, halfHeight);

        // Create fixture with some friction
        FixtureDef fixtureDef = new FixtureDef();
        fixtureDef.shape = playerShape;
        fixtureDef.friction = 0.3f;
        fixtureDef.restitution = 0.0f; // No bounce
        fixtureDef.density = 1.0f; // Mass = density * area

        playerBody.createFixture(fixtureDef);

        // Clean up shape
        playerShape.dispose();

        System.out.println("Player body created at world position: (" + worldX + ", " + worldY + ")");
        return playerBody;
    }

    public void update(float deltaTime) {
        // Step the physics simulation
        world.step(deltaTime, 6, 2); // 6 velocity iterations, 2 position iterations
    }

    public Vector2 getPlayerPosition() {
        if (playerBody != null) {
            Vector2 worldPos = playerBody.getPosition();
            // Convert back to pixels
            float pixelX = worldPos.x * PIXELS_PER_METER;
            float pixelY = worldPos.y * PIXELS_PER_METER;
            return new Vector2(pixelX, pixelY);
        }
        return new Vector2(0, 0);
    }

    public Vector2 getPlayerVelocity() {
        if (playerBody != null) {
            Vector2 worldVel = playerBody.getLinearVelocity();
            // Convert back to pixels
            float pixelVelX = worldVel.x * PIXELS_PER_METER;
            float pixelVelY = worldVel.y * PIXELS_PER_METER;
            return new Vector2(pixelVelX, pixelVelY);
        }
        return new Vector2(0, 0);
    }

    public boolean isPlayerOnGround() {
        if (playerBody != null) {
            // Check if player's Y velocity is very small (near ground)
            Vector2 velocity = playerBody.getLinearVelocity();
            return Math.abs(velocity.y) < 0.1f;
        }
        return false;
    }

    public void applyPlayerForce(float forceX, float forceY) {
        if (playerBody != null) {
            // Convert pixel forces to world forces
            float worldForceX = forceX / PIXELS_PER_METER;
            float worldForceY = forceY / PIXELS_PER_METER;
            // Use correct method signature: applyForce(Vector2 force, Vector2 point, boolean wake)
            Vector2 force = new Vector2(worldForceX, worldForceY);
            playerBody.applyForce(force, playerBody.getWorldCenter(), true);
        }
    }

    public void setPlayerVelocity(float velocityX, float velocityY) {
        if (playerBody != null) {
            // Convert pixel velocities to world velocities
            float worldVelX = velocityX / PIXELS_PER_METER;
            float worldVelY = velocityY / PIXELS_PER_METER;
            playerBody.setLinearVelocity(worldVelX, worldVelY);
        }
    }

    public void setPlayerPosition(float pixelX, float pixelY) {
        if (playerBody != null) {
            // Convert pixel coordinates to world coordinates
            float worldX = (pixelX + 32f) / PIXELS_PER_METER; // 32 = half player width
            float worldY = (pixelY + 32f) / PIXELS_PER_METER; // 32 = half player height
            playerBody.setTransform(worldX, worldY, 0);
        }
    }

    @Override
    public void dispose() {
        if (world != null) {
            world.dispose();
        }
    }

    // Getters
    public World getWorld() { return world; }
    public Body getPlayerBody() { return playerBody; }
    public List<Body> getTileBodies() { return tileBodies; }
}
