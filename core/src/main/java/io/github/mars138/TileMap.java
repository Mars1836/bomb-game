package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayList;
import java.util.List;

public class TileMap {
    private static final int TILE_SIZE = 64; // Match player size
    private int MAP_WIDTH = 20; // 20 tiles wide (removed final)
    private int MAP_HEIGHT = 15; // 15 tiles tall (removed final)

    private TextureRegion[] tileTextures;
    private int[][] mapData;
    private Box2DWorld box2DWorld;

    public TileMap() {
        loadTileTextures();
        createMap();

        // Create Box2D world and tile bodies
        box2DWorld = new Box2DWorld();
        box2DWorld.createTileBodies(mapData, TILE_SIZE);
    }

    private void loadTileTextures() {
        tileTextures = new TextureRegion[2]; // Only 2 tile types

        try {
            // Load only 2 tile textures: 4 (solid) and 5 (empty)
            String path4 = "Pirate Bomb/Sprites/8-Tile-Sets/Variations/4.png";
            String path5 = "Pirate Bomb/Sprites/8-Tile-Sets/Variations/5.png";

            Texture texture4 = new Texture(Gdx.files.internal(path4));
            Texture texture5 = new Texture(Gdx.files.internal(path5));

            tileTextures[0] = new TextureRegion(texture4); // Index 0 = solid tile (4.png)
            tileTextures[1] = new TextureRegion(texture5); // Index 1 = empty tile (5.png)

            System.out.println("Successfully loaded 2 tile textures: 4 (solid) and 5 (empty)");
        } catch (Exception e) {
            Gdx.app.error("TileMap", "Error loading tile textures: " + e.getMessage());
            // Create fallback textures
            createFallbackTextures();
        }
    }

    private void createFallbackTextures() {
        // Create simple colored tiles as fallback using Pixmap
        for (int i = 0; i < 2; i++) {
            // Create a simple colored tile using Pixmap
            Pixmap pixmap = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
            pixmap.setColor(0.5f, 0.3f, 0.2f, 1f); // Brown color
            pixmap.fill();
            Texture fallbackTexture = new Texture(pixmap);
            pixmap.dispose();

            tileTextures[i] = new TextureRegion(fallbackTexture);
        }
    }

    private void createMap() {
        // Define map directly using 2D array
        int[][] map = {
            {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1}
        };

        // Copy map data to mapData array
        mapData = new int[map.length][map[0].length];
        for (int y = 0; y < map.length; y++) {
            for (int x = 0; x < map[y].length; x++) {
                mapData[y][x] = map[y][x];
            }
        }

        // Update MAP dimensions to match the new map
        MAP_HEIGHT = map.length;
        MAP_WIDTH = map[0].length;

        System.out.println("Map created with dimensions: " + MAP_WIDTH + "x" + MAP_HEIGHT);
    }

    public void render(SpriteBatch batch) {
        for (int y = 0; y < MAP_HEIGHT; y++) {
            for (int x = 0; x < MAP_WIDTH; x++) {
                int tileType = mapData[y][x];
                if (tileType == 1) { // Draw brick (4.png) when value is 1
                    TextureRegion tileTexture = tileTextures[0]; // Index 0 = solid tile
                    if (tileTexture != null) {
                        float drawX = x * TILE_SIZE;
                        float drawY = (MAP_HEIGHT - 1 - y) * TILE_SIZE;

                        batch.draw(tileTexture, drawX, drawY, TILE_SIZE, TILE_SIZE);
                    }
                }
                // tileType == 0 (empty) is not rendered - just skip
            }
        }
    }

    // Expose Box2D world for player to use
    public Box2DWorld getBox2DWorld() { return box2DWorld; }

    // Getters
    public int getTileSize() { return TILE_SIZE; }
    public int getMapWidth() { return MAP_WIDTH; }
    public int getMapHeight() { return MAP_HEIGHT; }
}
