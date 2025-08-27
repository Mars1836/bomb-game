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

	private TextureRegion[] tileTextures;
	private int[][] mapData;
	private Box2DWorld box2DWorld;

	// TMX map support
	private TiledMap tiledMap;
	private OrthogonalTiledMapRenderer mapRenderer;
	private boolean useTmxMap = false;

	private Float playerSpawnX = null; // in pixels (center)
	private Float playerSpawnY = null;
	private Float enemyCucumberSpawnX = null;
	private Float enemyCucumberSpawnY = null;
	private Float enemyBaldPirateSpawnX = null;
	private Float enemyBaldPirateSpawnY = null;

	public TileMap() {
		loadTileTextures();
		createMap();
		box2DWorld = new Box2DWorld();
		box2DWorld.createTileBodies(mapData, TILE_SIZE);
		box2DWorld.createDecorativeObjects(this);
	}

	public TileMap(String tmxFilePath) {
		useTmxMap = true;
		loadTmxMap(tmxFilePath);
		box2DWorld = new Box2DWorld();
		box2DWorld.createTileBodies(mapData, TILE_SIZE);
		box2DWorld.createDecorativeObjects(this);
	}

	private void loadTileTextures() {
		tileTextures = new TextureRegion[2];
		String path4 = "Pirate Bomb/Sprites/8-Tile-Sets/Variations/4.png";
		String path5 = "Pirate Bomb/Sprites/8-Tile-Sets/Variations/5.png";
		try {
			Texture texture4 = new Texture(Gdx.files.internal(path4));
			Texture texture5 = new Texture(Gdx.files.internal(path5));
			texture4.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
			texture5.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
			tileTextures[0] = new TextureRegion(texture4);
			tileTextures[1] = new TextureRegion(texture5);
		} catch (Exception e) {
			createFallbackTextures();
		}
	}

	private void createFallbackTextures() {
		for (int i = 0; i < 2; i++) {
			Pixmap pixmap = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
			pixmap.setColor(0.5f, 0.3f, 0.2f, 1f);
			pixmap.fill();
			Texture fallbackTexture = new Texture(pixmap);
			pixmap.dispose();
			tileTextures[i] = new TextureRegion(fallbackTexture);
		}
	}

	private void createMap() {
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
			{1,0,0,0,0,0,0,0,1,0,0,0,0,0,0,0,0,0,0,1},
			{1,0,0,0,0,0,0,1,1,0,0,0,0,0,0,0,0,0,0,1},
			{1,1,1,1,1,1,1,1,1,1,1,1,0,0,1,1,1,1,1,1}
		};
		mapData = new int[map.length][map[0].length];
		for (int y = 0; y < map.length; y++) {
			for (int x = 0; x < map[y].length; x++) {
				mapData[y][x] = map[y][x];
			}
		}
		MAP_HEIGHT = map.length;
		MAP_WIDTH = map[0].length;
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
			System.out.println("Map scaled: " + originalTileSize + "px -> " + TILE_SIZE + "px (scale: " + scale + ")");

			// Check for layer offset and warn
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
			if (layer != null) {
				float offsetX = layer.getOffsetX();
				float offsetY = layer.getOffsetY();
				if (offsetX != 0 || offsetY != 0) {
					System.out.println("WARNING: Map layer has offset (" + offsetX + ", " + offsetY + ") - forcing to (0,0) to align physics and spawns.");
					layer.setOffsetX(0);
					layer.setOffsetY(0);
				}
			}

			// Convert TMX data to our internal format for collision detection
			convertTmxToMapData();
			// Detect player spawn from a special tile (player tileset) and clear it from the map render
			findAndClearPlayerSpawn();
			// Detect enemy spawns and clear them from the map render
			findAndClearEnemySpawns();

		} catch (Exception e) {
			System.err.println("Failed to load TMX map: " + tmxFilePath);
			e.printStackTrace();
			// Fall back to hardcoded map
			useTmxMap = false;
			loadTileTextures();
			createMap();
		}
	}

	private void convertTmxToMapData() {
		System.out.println("=== Converting TMX to mapData ===");
		mapData = new int[MAP_HEIGHT][MAP_WIDTH];

		// Get the first layer (assuming it's the collision layer)
		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);

		if (layer != null) {
			for (int y = 0; y < MAP_HEIGHT; y++) {
				for (int x = 0; x < MAP_WIDTH; x++) {
					TiledMapTileLayer.Cell cell = layer.getCell(x, y);
					if (cell != null && cell.getTile() != null) {
												// Convert TMX tile IDs to our collision system for map2.tmx
						int tileId = cell.getTile().getId();

																		// Collision logic for map3.tmx:
						boolean isSolid = false;

						// Collision logic based on actual map3.tmx structure
						if (tileId >= 10 && tileId <= 42) {
							// "set" tileset tiles (ID 10-42) - solid platforms
							isSolid = true;
							System.out.println("Found solid SET tile at (" + x + "," + y + ") with ID: " + tileId);
						} else if (tileId >= 43 && tileId <= 46) {
							// carpet tiles (ID 43-46) - solid platforms
							isSolid = true;
							System.out.println("Found solid CARPET tile at (" + x + "," + y + ") with ID: " + tileId);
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
		System.out.println("=== TMX conversion complete: " + totalSolid + " solid tiles converted ===");
	}

	private void findAndClearPlayerSpawn() {
		if (tiledMap == null) return;
		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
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
					System.out.println("Found Player spawn at tile (" + x + "," + y + ") -> pixels center (" + playerSpawnX + "," + playerSpawnY + ")");
					return;
				}
			}
		}
	}

	private void findAndClearEnemySpawns() {
		if (tiledMap == null) return;
		TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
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
					cell.setTile(null);
					System.out.println("Found EnemyCucumber spawn at tile (" + x + "," + y + ") -> pixels center (" + enemyCucumberSpawnX + "," + enemyCucumberSpawnY + ")");
				}
				// EnemyBaldPirate tileset starts at firstgid=48, so tile ID 48 = enemy bald pirate spawn
				else if (tileId == 48) {
					float pixelCenterX = x * TILE_SIZE + TILE_SIZE / 2f + offsetX;
					float pixelCenterY = y * TILE_SIZE + TILE_SIZE / 2f + offsetY;
					enemyBaldPirateSpawnX = pixelCenterX;
					enemyBaldPirateSpawnY = pixelCenterY;
					cell.setTile(null);
					System.out.println("Found EnemyBaldPirate spawn at tile (" + x + "," + y + ") -> pixels center (" + enemyBaldPirateSpawnX + "," + enemyBaldPirateSpawnY + ")");
				}
			}
		}
	}

	public void render(SpriteBatch batch) {
		if (useTmxMap && mapRenderer != null) {
			// End current batch to let TMX renderer handle its own rendering
			batch.end();

			// Reset layer offset to 0 to align with collision
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
			if (layer != null) {
				layer.setOffsetX(0);
				layer.setOffsetY(0);
			}

			mapRenderer.render();
			batch.begin();
		} else {
			// Fallback to manual tile rendering
			for (int y = 0; y < MAP_HEIGHT; y++) {
				for (int x = 0; x < MAP_WIDTH; x++) {
					int tileType = mapData[y][x];
					if (tileType == 1) {
						TextureRegion tileTexture = tileTextures[0];
						if (tileTexture != null) {
							float drawX = x * TILE_SIZE;
							float drawY = (MAP_HEIGHT - 1 - y) * TILE_SIZE;
							batch.draw(tileTexture, drawX, drawY, TILE_SIZE, TILE_SIZE);
						}
					}
				}
			}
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
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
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
		} else {
			// Fallback for hardcoded map
			int tileX = (int)(pixelX / TILE_SIZE);
			int tileYFromBottom = (int)(pixelY / TILE_SIZE);
			int mapY = MAP_HEIGHT - 1 - tileYFromBottom;
			if (tileX >= 0 && tileX < MAP_WIDTH && mapY >= 0 && mapY < MAP_HEIGHT) {
				return mapData[mapY][tileX] == 1;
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


	public String getLayerOffset() {
		if (useTmxMap && tiledMap != null) {
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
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
			TiledMapTileLayer layer = (TiledMapTileLayer) tiledMap.getLayers().get(0);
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
		} else {
			// Fallback for hardcoded map
			int tileX = (int)(pixelX / TILE_SIZE);
			int tileYFromBottom = (int)(pixelY / TILE_SIZE);
			int mapY = MAP_HEIGHT - 1 - tileYFromBottom;

			if (tileX >= 0 && tileX < MAP_WIDTH && mapY >= 0 && mapY < MAP_HEIGHT) {
				return mapData[mapY][tileX];
			}
		}
		return 0;
	}

	// Helper method to describe what each tile ID represents (for map3.tmx)
	private String getTileDescription(int tileId) {
		switch (tileId) {
			case 1:
				return "Tile-up (decorative - can walk through)";
			case 2:
				return "Barrier (decorative - can walk through)";
			case 3:
				return "Barrel (decorative - can walk through)";
			case 4:
				return "Blue Bottle (decorative - can walk through)";
			case 5:
				return "Chair (decorative - can walk through)";
			case 6:
				return "Green Bottle (decorative - can walk through)";
			case 7:
				return "Red Bottle (decorative - can walk through)";
			case 8:
				return "Skull (decorative - can walk through)";
			case 9:
				return "Table (decorative - can walk through)";
			case 10:
				return "Windows (decorative - can walk through)";
			default:
				if (tileId >= 11 && tileId <= 42) {
					return "Set tile " + tileId + " (SOLID - platform)";
				} else if (tileId >= 43 && tileId <= 46) {
					return "Carpet tile " + tileId + " (SOLID - platform)";
				}
				return "Unknown tile ID: " + tileId;
		}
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
		// Dispose texture regions if they were created
		if (tileTextures != null && !useTmxMap) {
			for (TextureRegion region : tileTextures) {
				if (region != null && region.getTexture() != null) {
					region.getTexture().dispose();
				}
			}
		}
	}
}
