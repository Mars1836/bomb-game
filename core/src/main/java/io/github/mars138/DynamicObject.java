package io.github.mars138;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.utils.Disposable;

public class DynamicObject implements Disposable {
    private Body body;
    private Texture texture;
    private int tileId;
    private float width, height;
    private float originalPixelX, originalPixelY; // Store original pixel position
    private static final float PIXELS_PER_METER = 64f;

    public DynamicObject(Body body, int tileId) {
        this.body = body;
        this.tileId = tileId;
        loadTexture();
    }

    public DynamicObject(Body body, int tileId, float actualWidth, float actualHeight, float pixelX, float pixelY) {
        this.body = body;
        this.tileId = tileId;
        this.width = actualWidth;
        this.height = actualHeight;
        this.originalPixelX = pixelX;
        this.originalPixelY = pixelY;
        loadTextureOnly();
    }

    private void loadTexture() {
        try {
            String texturePath = getTexturePathForTileId(tileId);
            if (texturePath != null) {
                texture = new Texture(texturePath);
                // Set size based on texture, but scale down to fit tile size
                width = Math.min(texture.getWidth(), 32f);
                height = Math.min(texture.getHeight(), 32f);
            }
        } catch (Exception e) {
            System.err.println("Failed to load texture for tileId " + tileId + ": " + e.getMessage());
            // Create fallback colored texture
            createFallbackTexture();
        }
    }

    private void loadTextureOnly() {
        try {
            String texturePath = getTexturePathForTileId(tileId);
            if (texturePath != null) {
                texture = new Texture(texturePath);
                // Don't override width/height - use the ones passed in constructor
            }
        } catch (Exception e) {
            System.err.println("Failed to load texture for tileId " + tileId + ": " + e.getMessage());
            createFallbackTexture();
        }
    }

    private void createFallbackTexture() {
        // Create a simple colored texture as fallback
        com.badlogic.gdx.graphics.Pixmap pixmap = new com.badlogic.gdx.graphics.Pixmap(16, 16, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        pixmap.setColor(getFallbackColor(tileId));
        pixmap.fill();
        texture = new Texture(pixmap);
        pixmap.dispose();
        width = 16f;
        height = 16f;
    }

    private com.badlogic.gdx.graphics.Color getFallbackColor(int tileId) {
        switch (tileId) {
            case 2: return com.badlogic.gdx.graphics.Color.BROWN;    // Barrel
            case 3: return com.badlogic.gdx.graphics.Color.BLUE;     // Blue Bottle
            case 4: return com.badlogic.gdx.graphics.Color.YELLOW;   // Chair
            case 5: return com.badlogic.gdx.graphics.Color.GREEN;    // Green Bottle
            case 6: return com.badlogic.gdx.graphics.Color.RED;      // Red Bottle
            case 7: return com.badlogic.gdx.graphics.Color.WHITE;    // Skull
            case 8: return com.badlogic.gdx.graphics.Color.ORANGE;   // Table
            case 9: return com.badlogic.gdx.graphics.Color.CYAN;     // Windows
            default: return com.badlogic.gdx.graphics.Color.GRAY;
        }
    }

    private String getTexturePathForTileId(int tileId) {
        switch (tileId) {
            case 2: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Barrel.png";
            case 3: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Blue Bottle.png";
            case 4: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Chair.png";
            case 5: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Green Bottle.png";
            case 6: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Red Bottle.png";
            case 7: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Skull.png";
            case 8: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Table.png";
            case 9: return "Pirate Bomb/Sprites/7-Objects/12-Other Objects/Windows.png";
            default: return null;
        }
    }

    public void render(SpriteBatch batch) {
        if (texture != null && body != null) {
            float renderX, renderY;
            
            // Get current physics position
            Vector2 pos = body.getPosition();
            float physicsPixelX = pos.x * PIXELS_PER_METER - width / 2f;
            float physicsPixelY = pos.y * PIXELS_PER_METER - height / 2f;
            
            // Check if physics position is significantly different from original position
            float deltaX = Math.abs(physicsPixelX - originalPixelX);
            float deltaY = Math.abs(physicsPixelY - originalPixelY);
            
            // If object has moved more than 2 pixels, use physics position
            if (deltaX > 2f || deltaY > 2f) {
                renderX = physicsPixelX;
                renderY = physicsPixelY;
            } else {
                // If object hasn't moved much, use original position for precision
                renderX = originalPixelX;
                renderY = originalPixelY;
            }

            batch.draw(texture, renderX, renderY, width, height);
        }
    }

    public Body getBody() {
        return body;
    }

    public int getTileId() {
        return tileId;
    }

    @Override
    public void dispose() {
        if (texture != null) {
            texture.dispose();
            texture = null;
        }
    }
}
