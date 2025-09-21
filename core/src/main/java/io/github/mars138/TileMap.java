package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.utils.Disposable;

public class TileMap implements Disposable {
	private int TILE_SIZE = 32; // Default tile size, will be updated from TMX
	private int MAP_WIDTH = 30; // TMX map is 30x20
	private int MAP_HEIGHT = 20;

	private int[][] mapData;
	private Box2DWorld box2DWorld;

	// TMX map support
	private TiledMap tiledMap;
	private OrthogonalTiledMapRenderer mapRenderer;
	private boolean useTmxMap = false;
	private int backgroundLayerIndex = -1;
	private int foregroundLayerIndex = -1; // main collision/tiles layer

	// Debug overlay for carpet tiles
	private Texture debugRedTexture;
	private TextureRegion debugRedRegion;
	private boolean showCarpetDebug = true;
	private boolean showOneWayPhysicsDebug = true;
	private static final float DEBUG_PPM = 64f;

	private Float playerSpawnX = null; // in pixels (center)
	private Float playerSpawnY = null;
	private Float enemyCucumberSpawnX = null;
	private Float enemyCucumberSpawnY = null;
	private Float enemyBaldPirateSpawnX = null;
	private Float enemyBaldPirateSpawnY = null;
	private java.util.List<com.badlogic.gdx.math.Vector2> enemyCucumberSpawns = new java.util.ArrayList<>();
	private java.util.List<com.badlogic.gdx.math.Vector2> enemyBaldPirateSpawns = new java.util.ArrayList<>();
	private java.util.List<com.badlogic.gdx.math.Vector2> enemyWhaleSpawns = new java.util.ArrayList<>();

	public TileMap() {
		box2DWorld = new Box2DWorld();
		box2DWorld.createTileBodies(mapData, TILE_SIZE);
		box2DWorld.createDecorativeObjects(this);
		box2DWorld.createOneWayPlatformsFromTmx(this);
	}

	public TileMap(String tmxFilePath) {
		useTmxMap = true;
		loadTmxMap(tmxFilePath);
		box2DWorld = new Box2DWorld();
		box2DWorld.createTileBodies(mapData, TILE_SIZE);
		box2DWorld.createDecorativeObjects(this);
		box2DWorld.createOneWayPlatformsFromTmx(this);
	}

	private void loadTmxMap(String tmxFilePath) {
						try {
			TmxMapLoader loader = new TmxMapLoader();
			tiledMap = loader.load(tmxFilePath);

			// Extract map dimensions and tile size
			MAP_WIDTH = tiledMap.getProperties().get("width", Integer.class);
			MAP_HEIGHT = tiledMap.getProperties().get("height", Integer.class);
			int originalTileSize = tiledMap.getProperties().get("tilewidth", Integer.class);

			// Apply much smaller scale to make map appear smaller
			float scale;
			if (originalTileSize == 16) {
				scale = 1.0f; // Scale 16x16 to 16x16 (keep original)
				TILE_SIZE = 16;
			} else {
				scale = 0.5f; // Scale down 32x32 to 16x16
				TILE_SIZE = 16;
			}
			mapRenderer = new OrthogonalTiledMapRenderer(tiledMap, scale);
			// map scaled

			// Cache layer indices for rendering order
			backgroundLayerIndex = tiledMap.getLayers().getIndex("background");
			foregroundLayerIndex = tiledMap.getLayers().getIndex("Tile Layer 1");

			// Reset offsets for all tile layers to (0,0) to align physics and spawns
			for (com.badlogic.gdx.maps.MapLayer mapLayer : tiledMap.getLayers()) {
				if (mapLayer instanceof TiledMapTileLayer) {
					TiledMapTileLayer tl = (TiledMapTileLayer) mapLayer;
					if (tl.getOffsetX() != 0 || tl.getOffsetY() != 0) {
						tl.setOffsetX(0);
						tl.setOffsetY(0);
					}
				}
			}

			// Convert TMX data to our internal format for collision detection
			convertTmxToMapData();
			// Detect player spawn from a special tile (player tileset) and clear it from the map render
			findAndClearPlayerSpawn();
			// Detect enemy spawns and clear them from the map render
			findAndClearEnemySpawns();
			// Detect whale spawns from object layers if present
			findWhaleObjectSpawns();

			// Prepare debug 1x1 red texture for carpet overlay
			try {
				Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
				pm.setColor(1f, 0f, 0f, 0.35f);
				pm.fill();
				debugRedTexture = new Texture(pm);
				pm.dispose();
				debugRedRegion = new TextureRegion(debugRedTexture);
			} catch (Exception ignore) {}

		} catch (Exception e) {
			throw e;
		}
	}

	private void convertTmxToMapData() {
		// converting TMX to mapData
		mapData = new int[MAP_HEIGHT][MAP_WIDTH];

		// Use the named collision layer (foreground) instead of assuming index 0
		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");

		if (layer != null) {
			for (int y = 0; y < MAP_HEIGHT; y++) {
				for (int x = 0; x < MAP_WIDTH; x++) {
					TiledMapTileLayer.Cell cell = layer.getCell(x, y);
					if (cell != null && cell.getTile() != null) {
											// Convert TMX tile IDs to our collision system for map2.tmx
						int tileId = cell.getTile().getId();

														// Collision logic for map3.tmx:
						boolean isSolid = false;

						// Collision logic based on actual map structure
						if (tileId >= 10 && tileId <= 42) {
							// "set" tileset tiles (ID 10-42) - solid platforms
							isSolid = true;
							// solid set tile
					} else if (tileId >= 43 && tileId <= 46) {
						// carpet tiles (ID 43-46) - one-way platforms (not solid in main tile map)
						isSolid = false;
						// one-way carpet handled separately in physics
						} else if (tileId >= 50 && tileId <= 85) {
							// tile1..tile9 variations (IDs 50-85) - treat as solid bricks
							isSolid = true;
						}
						// Non-solid decorative objects (ID 1-9): tile-up, barrel, bottles, chair, skull, table, windows
						// All other tiles are non-solid (can walk through):
						// ID 1: tile-up, ID 2: barrier, ID 3: barrel, ID 4: blue bottle,
						// ID 5: chair, ID 6: green bottle, ID 7: red bottle, ID 8: skull,
						// ID 9: table, ID 10: windows
						// These will be isSolid = false (default)
						mapData[MAP_HEIGHT - 1 - y][x] = isSolid ? 1 : 0; // Flip Y coordinate
					} else {
						mapData[MAP_HEIGHT - 1 - y][x] = 0; // Empty tile
					}
				}
			}
		}

		// Count total solid tiles converted
		int totalSolid = 0;
		for (int y = 0; y < MAP_HEIGHT; y++) {
			for (int x = 0; x < MAP_WIDTH; x++) {
				if (mapData[y][x] == 1) totalSolid++;
			}
		}
		// tmX conversion complete
	}

	private void findAndClearPlayerSpawn() {
		if (tiledMap == null) return;
		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");
		if (layer == null) return;
		float offsetX = layer.getOffsetX();
		float offsetY = layer.getOffsetY();
		for (int y = 0; y < MAP_HEIGHT; y++) {
			for (int x = 0; x < MAP_WIDTH; x++) {
				TiledMapTileLayer.Cell cell = layer.getCell(x, y);
				if (cell == null || cell.getTile() == null) continue;
				int tileId = cell.getTile().getId();
				// Player tileset starts at firstgid=47, so tile ID 47 = player spawn
				if (tileId == 47) {
					// Convert tile coordinates to pixel coordinates (align with TMX renderer)
					float pixelCenterX = x * TILE_SIZE + TILE_SIZE / 2f + offsetX;
					float pixelCenterY = y * TILE_SIZE + TILE_SIZE / 2f + offsetY;
					playerSpawnX = pixelCenterX;
					playerSpawnY = pixelCenterY;
					cell.setTile(null);
					// player spawn
					return;
				}
			}
		}
	}

	private void findAndClearEnemySpawns() {
		if (tiledMap == null) return;
		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");
		if (layer == null) return;
		float offsetX = layer.getOffsetX();
		float offsetY = layer.getOffsetY();
		for (int y = 0; y < MAP_HEIGHT; y++) {
			for (int x = 0; x < MAP_WIDTH; x++) {
				TiledMapTileLayer.Cell cell = layer.getCell(x, y);
				if (cell == null || cell.getTile() == null) continue;
				int tileId = cell.getTile().getId();
				// EnemyCucumber tileset starts at firstgid=49, so tile ID 49 = enemy cucumber spawn
				if (tileId == 49) {
					float pixelCenterX = x * TILE_SIZE + TILE_SIZE / 2f + offsetX;
					float pixelCenterY = y * TILE_SIZE + TILE_SIZE / 2f + offsetY;
					enemyCucumberSpawnX = pixelCenterX;
					enemyCucumberSpawnY = pixelCenterY;
					enemyCucumberSpawns.add(new com.badlogic.gdx.math.Vector2(pixelCenterX, pixelCenterY));
					cell.setTile(null);
					// enemy cucumber spawn
				}
				// EnemyBaldPirate tileset starts at firstgid=48, so tile ID 48 = enemy bald pirate spawn
				else if (tileId == 48) {
					float pixelCenterX = x * TILE_SIZE + TILE_SIZE / 2f + offsetX;
					float pixelCenterY = y * TILE_SIZE + TILE_SIZE / 2f + offsetY;
					enemyBaldPirateSpawnX = pixelCenterX;
					enemyBaldPirateSpawnY = pixelCenterY;
					enemyBaldPirateSpawns.add(new com.badlogic.gdx.math.Vector2(pixelCenterX, pixelCenterY));
					cell.setTile(null);
					// enemy bald pirate spawn
				}
				// EnemyWhale tileset starts at firstgid=86 (see TMX). Use tile ID 86 as whale spawn
				else if (tileId == 86) {
					float pixelCenterX = x * TILE_SIZE + TILE_SIZE / 2f + offsetX;
					float pixelCenterY = y * TILE_SIZE + TILE_SIZE / 2f + offsetY;
					enemyWhaleSpawns.add(new com.badlogic.gdx.math.Vector2(pixelCenterX, pixelCenterY));
					cell.setTile(null);
					// enemy whale spawn
				}
			}
		}
	}

	// Look for object layers that define whale spawn positions
	private void findWhaleObjectSpawns() {
		if (tiledMap == null) return;
		for (com.badlogic.gdx.maps.MapLayer layer : tiledMap.getLayers()) {
			String name = layer.getName() != null ? layer.getName().toLowerCase() : "";
			if (!(name.contains("whale"))) continue;
			if (layer.getObjects() == null) continue;
			for (com.badlogic.gdx.maps.MapObject obj : layer.getObjects()) {
				if (obj instanceof com.badlogic.gdx.maps.objects.RectangleMapObject) {
					com.badlogic.gdx.maps.objects.RectangleMapObject r = (com.badlogic.gdx.maps.objects.RectangleMapObject) obj;
					com.badlogic.gdx.math.Rectangle rect = r.getRectangle();
					float cx = rect.x + rect.width / 2f;
					float cy = rect.y + rect.height / 2f;
					enemyWhaleSpawns.add(new com.badlogic.gdx.math.Vector2(cx, cy));
				}
			}
		}
	}

	public void render(SpriteBatch batch) {
		if (useTmxMap && mapRenderer != null) {
			// Keep existing method as background-only for use before entity rendering
			renderBackground(batch);
		}
	}

	public boolean isValidSpawnPosition(float x, float y) {
		if (!useTmxMap || tiledMap == null) return true; // Default to valid if no map

		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");
		if (layer == null) return true;

		// Convert pixel coordinates to tile coordinates
		int tileX = (int) (x / TILE_SIZE);
		int tileY = (int) (y / TILE_SIZE);

		// Check bounds
		if (tileX < 0 || tileX >= MAP_WIDTH || tileY < 0 || tileY >= MAP_HEIGHT) {
			return false;
		}

		// Check if tile is solid
		TiledMapTileLayer.Cell cell = layer.getCell(tileX, tileY);
		if (cell == null || cell.getTile() == null) {
			return true; // Empty tile is valid
		}

		int tileId = cell.getTile().getId();
		// Check if it's a solid tile (you may need to adjust these IDs based on your tileset)
		// For now, assume tiles 1-50 are solid (adjust based on your actual solid tile IDs)
		boolean isSolid = (tileId >= 1 && tileId <= 50);

		System.out.println("DEBUG: Checking spawn at tile " + tileX + ", " + tileY + " (pixel " + x + ", " + y + ") - tileId: " + tileId + " - solid: " + isSolid);

		return !isSolid;
	}

	public void renderBackground(SpriteBatch batch) {
		if (!useTmxMap || mapRenderer == null) return;
		batch.end();
		for (com.badlogic.gdx.maps.MapLayer mapLayer : tiledMap.getLayers()) {
			if (mapLayer instanceof TiledMapTileLayer) {
				TiledMapTileLayer tl = (TiledMapTileLayer) mapLayer;
				tl.setOffsetX(0);
				tl.setOffsetY(0);
			}
		}
		if (backgroundLayerIndex >= 0) {
			mapRenderer.render(new int[]{ backgroundLayerIndex });
		} else {
			// Fallback: render all layers before entities
			mapRenderer.render();
		}
		batch.begin();
	}

	public void renderForeground(SpriteBatch batch) {
		if (!useTmxMap || mapRenderer == null) return;
		batch.end();
		if (foregroundLayerIndex >= 0) {
			mapRenderer.render(new int[]{ foregroundLayerIndex });
		}
		batch.begin();
	}

	// Debug: draw semi-transparent red overlay over carpet tiles (IDs 43-46)
	public void renderCarpetDebug(SpriteBatch batch) {
		if (!useTmxMap || !showCarpetDebug) return;
		if (debugRedRegion == null) return;
		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");
		if (layer == null) return;
		float offsetX = layer.getOffsetX();
		float offsetY = layer.getOffsetY();
		for (int y = 0; y < MAP_HEIGHT; y++) {
			for (int x = 0; x < MAP_WIDTH; x++) {
				TiledMapTileLayer.Cell cell = layer.getCell(x, y);
				if (cell == null || cell.getTile() == null) continue;
				int tileId = cell.getTile().getId();
				if (tileId >= 43 && tileId <= 46) {
					float px = x * TILE_SIZE + offsetX;
					float py = y * TILE_SIZE + offsetY;
					batch.draw(debugRedRegion, px, py, TILE_SIZE, TILE_SIZE);
				}
			}
		}
	}

	// Debug: draw physics ONE_WAY bodies (red bars) where Box2D created them
	public void renderOneWayPhysicsDebug(SpriteBatch batch) {
		if (!useTmxMap || !showOneWayPhysicsDebug) return;
		if (debugRedRegion == null) return;
		if (box2DWorld == null) return;
		java.util.List<com.badlogic.gdx.physics.box2d.Body> tileBodies = box2DWorld.getTileBodies();
		if (tileBodies == null) return;
		for (com.badlogic.gdx.physics.box2d.Body body : tileBodies) {
			if (!"ONE_WAY".equals(body.getUserData())) continue;
			com.badlogic.gdx.math.Vector2 p = body.getPosition();
			float cx = p.x * DEBUG_PPM;
			float cy = p.y * DEBUG_PPM;
			// Draw bar with tile width and 8px height centered at body
			float w = TILE_SIZE;
			float h = 8f;
			batch.draw(debugRedRegion, cx - w / 2f, cy - h / 2f, w, h);
		}
	}

	public void setView(com.badlogic.gdx.graphics.OrthographicCamera camera) {
		if (useTmxMap && mapRenderer != null) {
			mapRenderer.setView(camera);
		}
	}

	// World query helpers
	public boolean isSolidAtPixel(float pixelX, float pixelY) {
		if (pixelX < 0 || pixelY < 0) return false;

		if (useTmxMap && tiledMap != null) {
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");
			if (layer != null) {
				// Adjust for layer offset
				float adjustedX = pixelX - layer.getOffsetX();
				float adjustedY = pixelY - layer.getOffsetY();

				int tileX = (int)(adjustedX / TILE_SIZE);
				int tileY = (int)(adjustedY / TILE_SIZE);

				// TMX uses bottom-left origin, LibGDX uses top-left
				int tmxY = MAP_HEIGHT - 1 - tileY;

				if (tileX >= 0 && tileX < MAP_WIDTH && tmxY >= 0 && tmxY < MAP_HEIGHT) {
					return mapData[tmxY][tileX] == 1;
				}
			}
		}
		return false;
	}

	// Expose Box2D world for player to use
	public Box2DWorld getBox2DWorld() { return box2DWorld; }
	public boolean useTmxMap() { return useTmxMap; }
	public TiledMap getTiledMap() { return tiledMap; }

	// Getters
	public int getTileSize() { return TILE_SIZE; }
	public int getMapWidth() { return MAP_WIDTH; }
	public int getMapHeight() { return MAP_HEIGHT; }
				public boolean isUsingTmxMap() { return useTmxMap; }

	public boolean hasPlayerSpawn() { return playerSpawnX != null && playerSpawnY != null; }
	public float getPlayerSpawnCenterX() { return playerSpawnX != null ? playerSpawnX : (Gdx.graphics.getWidth() / 2f); }
	public float getPlayerSpawnCenterY() { return playerSpawnY != null ? playerSpawnY : 200f; }
	public boolean hasEnemyCucumberSpawn() { return enemyCucumberSpawnX != null && enemyCucumberSpawnY != null; }
	public float getEnemyCucumberSpawnCenterX() { return enemyCucumberSpawnX != null ? enemyCucumberSpawnX : 0f; }
	public float getEnemyCucumberSpawnCenterY() { return enemyCucumberSpawnY != null ? enemyCucumberSpawnY : 0f; }
	public boolean hasEnemyBaldPirateSpawn() { return enemyBaldPirateSpawnX != null && enemyBaldPirateSpawnY != null; }
	public float getEnemyBaldPirateSpawnCenterX() { return enemyBaldPirateSpawnX != null ? enemyBaldPirateSpawnX : 0f; }
	public float getEnemyBaldPirateSpawnCenterY() { return enemyBaldPirateSpawnY != null ? enemyBaldPirateSpawnY : 0f; }

	public java.util.List<com.badlogic.gdx.math.Vector2> getEnemyCucumberSpawns() { return enemyCucumberSpawns; }
	public java.util.List<com.badlogic.gdx.math.Vector2> getEnemyBaldPirateSpawns() { return enemyBaldPirateSpawns; }
	public java.util.List<com.badlogic.gdx.math.Vector2> getEnemyWhaleSpawns() { return enemyWhaleSpawns; }


	public String getLayerOffset() {
		if (useTmxMap && tiledMap != null) {
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");
			if (layer != null) {
				return "(" + layer.getOffsetX() + ", " + layer.getOffsetY() + ")";
			}
		}
		return "(0, 0)";
	}

		// Debug method to get tile ID at specific position
	public int getTileIdAtPixel(float pixelX, float pixelY) {
		if (pixelX < 0 || pixelY < 0) return 0;

		if (useTmxMap && tiledMap != null) {
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get("Tile Layer 1");
			if (layer != null) {
				// Adjust for layer offset
				float adjustedX = pixelX - layer.getOffsetX();
				float adjustedY = pixelY - layer.getOffsetY();

				int tileX = (int)(adjustedX / TILE_SIZE);
				int tileY = (int)(adjustedY / TILE_SIZE);

				// TMX uses bottom-left origin, LibGDX uses top-left
				int tmxY = MAP_HEIGHT - 1 - tileY;

				if (tileX >= 0 && tileX < MAP_WIDTH && tmxY >= 0 && tmxY < MAP_HEIGHT) {
					TiledMapTileLayer.Cell cell = layer.getCell(tileX, tmxY);
					if (cell != null && cell.getTile() != null) {
						return cell.getTile().getId();
					}
				}
			}
		}
		return 0;
	}

	@Override
	public void dispose() {
		if (tiledMap != null) {
			tiledMap.dispose();
		}
		if (mapRenderer != null) {
			mapRenderer.dispose();
		}
		if (box2DWorld != null) {
			box2DWorld.dispose();
		}
		if (debugRedTexture != null) {
			debugRedTexture.dispose();
			debugRedTexture = null;
		}

	}
}
