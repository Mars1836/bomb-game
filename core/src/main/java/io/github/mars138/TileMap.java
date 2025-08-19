package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

public class TileMap {
	private static final int TILE_SIZE = 64;
	private int MAP_WIDTH = 20;
	private int MAP_HEIGHT = 15;

	private TextureRegion[] tileTextures;
	private int[][] mapData;
	private Box2DWorld box2DWorld;

	public TileMap() {
		loadTileTextures();
		createMap();
		box2DWorld = new Box2DWorld();
		box2DWorld.createTileBodies(mapData, TILE_SIZE);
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

	public void render(SpriteBatch batch) {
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

	// World query helpers
	public boolean isSolidAtPixel(float pixelX, float pixelY) {
		if (pixelX < 0 || pixelY < 0) return false;
		int tileX = (int)(pixelX / TILE_SIZE);
		int tileYFromBottom = (int)(pixelY / TILE_SIZE);
		int mapY = MAP_HEIGHT - 1 - tileYFromBottom; // convert world-bottom origin to map's top-left origin
		if (tileX < 0 || tileX >= MAP_WIDTH || mapY < 0 || mapY >= MAP_HEIGHT) return false;
		return mapData[mapY][tileX] == 1;
	}

	// Expose Box2D world for player to use
	public Box2DWorld getBox2DWorld() { return box2DWorld; }

	// Getters
	public int getTileSize() { return TILE_SIZE; }
	public int getMapWidth() { return MAP_WIDTH; }
	public int getMapHeight() { return MAP_HEIGHT; }
}
