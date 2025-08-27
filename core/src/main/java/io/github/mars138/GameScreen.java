package io.github.mars138;

import com.badlogic.gdx.Gdx; // Global access to LibGDX environment (graphics, input, etc.)
import com.badlogic.gdx.Screen; // A screen is a self-contained section with its own render/update loop
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera; // 2D camera for world and UI
import com.badlogic.gdx.graphics.g2d.SpriteBatch; // Efficient sprite/text rendering
import com.badlogic.gdx.graphics.g2d.BitmapFont; // Bitmap font for HUD text
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.ScreenUtils; // Helpers to clear screen, etc.
import com.badlogic.gdx.math.MathUtils; // Clamp used for camera bounds
import com.badlogic.gdx.utils.viewport.ScreenViewport; // Viewport to handle resize and camera projection
import com.badlogic.gdx.utils.viewport.Viewport;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.util.ArrayList;

public class GameScreen implements Screen { // Main gameplay screen controlling update/render order
    private SpriteBatch batch;
    private BitmapFont font;
    private Player player;
    private TileMap tileMap;
    private EnemyCucumber enemy;
    private EnemyBaldPirate enemy2;
    private float gameTime = 0f;
    private OrthographicCamera camera;
    private OrthographicCamera uiCamera;
    private Viewport worldViewport;
    private Viewport uiViewport;
    private Stage uiStage;
    private Skin uiSkin;
    private TextButton btnLeft, btnRight, btnJump, btnBomb;
    private ArrayList<Texture> uiDisposables = new ArrayList<>();
    private int mobileBtnSize = 140; // diameter of circular buttons

    public GameScreen() {
        // Create render tools
        batch = new SpriteBatch();
        font = new BitmapFont();
        font.setColor(Color.WHITE);
        font.getData().setScale(1.2f);

        // Cameras: world camera follows player, UI camera stays fixed
        camera = new OrthographicCamera();
        worldViewport = new ScreenViewport(camera);
        uiCamera = new OrthographicCamera();
        uiViewport = new ScreenViewport(uiCamera);
        // UI Stage for mobile on-screen controls
        uiStage = new Stage(uiViewport);
        uiSkin = new Skin();
        uiSkin.add("default-font", font);
        com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle baseStyle = new com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle();
        baseStyle.font = font;
        baseStyle.fontColor = Color.WHITE;
        baseStyle.overFontColor = Color.CYAN;
        baseStyle.downFontColor = Color.YELLOW;
        uiSkin.add("default", baseStyle);

        // Per-button circular styles
        Drawable upBg = makeCircleDrawable(mobileBtnSize, new Color(0.15f, 0.35f, 0.8f, 0.85f));
        Drawable overBg = makeCircleDrawable(mobileBtnSize, new Color(0.20f, 0.45f, 0.95f, 0.95f));
        Drawable downBg = makeCircleDrawable(mobileBtnSize, new Color(0.10f, 0.25f, 0.6f, 0.95f));
        com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle roundStyle = new com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle();
        roundStyle.font = font;
        roundStyle.fontColor = Color.WHITE;
        roundStyle.overFontColor = Color.CYAN;
        roundStyle.downFontColor = Color.YELLOW;
        roundStyle.up = upBg;
        roundStyle.over = overBg;
        roundStyle.down = downBg;

        btnLeft = new TextButton("<", roundStyle);
        btnRight = new TextButton(">", roundStyle);
        btnJump = new TextButton("JUMP", roundStyle);
        btnBomb = new TextButton("BOMB", roundStyle);

        // Left cluster (bottom-left)
        Table leftTable = new Table();
        leftTable.setFillParent(true);
        leftTable.bottom().left().pad(24);
        leftTable.add(btnLeft).width(mobileBtnSize).height(mobileBtnSize).pad(10);
        leftTable.add(btnRight).width(mobileBtnSize).height(mobileBtnSize).pad(10);
        uiStage.addActor(leftTable);

        // Right cluster (bottom-right)
        Table rightTable = new Table();
        rightTable.setFillParent(true);
        rightTable.bottom().right().pad(24);
        rightTable.add(btnJump).width(mobileBtnSize).height(mobileBtnSize).pad(10);
        rightTable.row();
        rightTable.add(btnBomb).width(mobileBtnSize).height(mobileBtnSize).pad(10);
        uiStage.addActor(rightTable);

        // Input listeners (press/hold behavior)
        btnLeft.addListener(new ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                player.setTouchMoveLeft(true);
                return true;
            }
            @Override public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                player.setTouchMoveLeft(false);
            }
        });
        btnRight.addListener(new ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                player.setTouchMoveRight(true);
                return true;
            }
            @Override public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                player.setTouchMoveRight(false);
            }
        });
        btnJump.addListener(new ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                player.pressTouchJump();
                return true;
            }
        });
        btnBomb.addListener(new ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                player.pressTouchBomb();
                return true;
            }
        });

        // Route input to stage on mobile; desktop will still capture keyboard automatically
        Gdx.input.setInputProcessor(new com.badlogic.gdx.InputMultiplexer(uiStage));
    }

    private void initializeGame() {
        if (tileMap != null) return; // Already initialized

        // Create world first (tile map also builds Box2D world for collisions)
        // Use TMX map if available, fallback to hardcoded map
        try {
            tileMap = new TileMap("map/map3.tmx");
            System.out.println("Successfully loaded TMX map: map3.tmx");
        } catch (Exception e) {
            System.out.println("Failed to load TMX map, using fallback hardcoded map");
            tileMap = new TileMap();
        }

        // Spawn entities
        float playerCenterX = tileMap.hasPlayerSpawn() ? tileMap.getPlayerSpawnCenterX() : (Gdx.graphics.getWidth() / 2f);
        float playerCenterY = tileMap.hasPlayerSpawn() ? tileMap.getPlayerSpawnCenterY() : 200f;
        float playerX = playerCenterX - 32f;
        float playerY = playerCenterY - 32f;
        player = new Player(playerX, playerY, tileMap);
        // Enemy spawns from TMX if available
        float enemyCucumberCenterX = tileMap.hasEnemyCucumberSpawn() ? tileMap.getEnemyCucumberSpawnCenterX() : (playerCenterX + 300f);
        float enemyCucumberCenterY = tileMap.hasEnemyCucumberSpawn() ? tileMap.getEnemyCucumberSpawnCenterY() : playerCenterY;
        float enemyCucumberX = enemyCucumberCenterX - 32f;
        float enemyCucumberY = enemyCucumberCenterY - 32f;
        enemy = new EnemyCucumber(enemyCucumberX, enemyCucumberY, tileMap);

        float enemyBaldPirateCenterX = tileMap.hasEnemyBaldPirateSpawn() ? tileMap.getEnemyBaldPirateSpawnCenterX() : (playerCenterX - 300f);
        float enemyBaldPirateCenterY = tileMap.hasEnemyBaldPirateSpawn() ? tileMap.getEnemyBaldPirateSpawnCenterY() : playerCenterY;
        float enemyBaldPirateX = enemyBaldPirateCenterX - 32f;
        float enemyBaldPirateY = enemyBaldPirateCenterY - 32f;
        enemy2 = new EnemyBaldPirate(enemyBaldPirateX, enemyBaldPirateY, tileMap);
    }

    @Override
    public void show() {
        // Called when this screen becomes the current screen
        initializeGame();
    }

    @Override
    public void render(float delta) {
        // Check if game is initialized
        if (tileMap == null || player == null || enemy == null || enemy2 == null) {
            // Show loading screen or wait
            ScreenUtils.clear(0.1f, 0.1f, 0.2f, 1f);
            return;
        }

        // Accumulate total elapsed time in this screen
        gameTime += delta;

        // Update game logic
        // Step physics once per frame via TileMap's world
        if (tileMap.getBox2DWorld() != null) { // guard if world failed to init
            tileMap.getBox2DWorld().update(delta);
        }

        // Update entities' input/AI and internal state
        player.update(delta);
        enemy.update(delta, player.getPosition());
        enemy2.update(delta, player.getPosition());
        // Pull render positions from physics bodies (Box2D uses meters; we convert to pixels)
        player.syncFromPhysics();
        enemy.syncFromPhysics();
        enemy2.syncFromPhysics();

        // Apply bomb damage to enemies
        enemy.applyBombs(player.getBombs());
        enemy2.applyBombs(player.getBombs());

        // Update camera to follow player
        updateCamera();

        // Clear screen
        ScreenUtils.clear(0.1f, 0.1f, 0.2f, 1f);

        // Begin rendering world with world camera
        worldViewport.apply();
        camera.update();
        batch.setProjectionMatrix(camera.combined);

        // Set camera view for TMX renderer if using TMX map
        tileMap.setView(camera);

        batch.begin();

        // Render tile map first (background)
        tileMap.render(batch);

        // Render player and enemy
        player.render(batch);
        enemy.render(batch);
        enemy2.render(batch);

        // Switch to UI camera and render HUD
        uiViewport.apply();
        batch.setProjectionMatrix(uiCamera.combined);
        renderUI();
        // Draw mobile controls on top
        uiStage.act(delta);
        uiStage.draw();

        batch.end();
    }

    private void updateCamera() { // Follow player while clamping inside map bounds
        float viewportWidth = worldViewport.getWorldWidth();
        float viewportHeight = worldViewport.getWorldHeight();

        // Focus camera on player's center
        float targetX = player.getPosition().x + player.getBounds().width / 2f;
        float targetY = player.getPosition().y + player.getBounds().height / 2f;

        // Compute map extents in pixels
        float mapWidthPx = tileMap.getMapWidth() * tileMap.getTileSize();
        float mapHeightPx = tileMap.getMapHeight() * tileMap.getTileSize();

        // Keep camera inside map by clamping its center
        float minX = viewportWidth / 2f;
        float maxX = Math.max(minX, mapWidthPx - viewportWidth / 2f);
        float minY = viewportHeight / 2f;
        float maxY = Math.max(minY, mapHeightPx - viewportHeight / 2f);

        camera.position.x = MathUtils.clamp(targetX, minX, maxX);
        camera.position.y = MathUtils.clamp(targetY, minY, maxY);
    }

    private void enemy2Sync() {
        if (enemy2 == null) return;
        // Pull position from its body
        // The enemy class exposes only update and render; we add sync helper there as well
        try {
            java.lang.reflect.Method m = enemy2.getClass().getMethod("update", float.class, com.badlogic.gdx.math.Vector2.class);
        } catch (Exception ignored) { }
    }

    private void renderUI() { // Draw HUD text with the UI camera
        // Player info
        font.setColor(Color.WHITE);
        font.draw(batch, "Player Position: (" + (int)player.getPosition().x + ", " + (int)player.getPosition().y + ")", 10, Gdx.graphics.getHeight() - 20);
        font.draw(batch, "Player State: " + player.getCurrentState(), 10, Gdx.graphics.getHeight() - 40);
        font.draw(batch, "Health: " + player.getHealth() + "/" + player.getMaxHealth(), 10, Gdx.graphics.getHeight() - 60);

                // Debug: Show tile coordinates and ID at player position
        if (tileMap.isUsingTmxMap()) {
            float playerCenterX = player.getPosition().x + 16; // Player center X
            float playerCenterY = player.getPosition().y + 16; // Player center Y
            int tileX = (int)(playerCenterX / tileMap.getTileSize());
            int tileY = (int)(playerCenterY / tileMap.getTileSize());
            int tileId = tileMap.getTileIdAtPixel(playerCenterX, playerCenterY);

            font.setColor(Color.YELLOW);
            font.draw(batch, "Player Center: (" + (int)playerCenterX + ", " + (int)playerCenterY + ")", 10, Gdx.graphics.getHeight() - 80);
            font.draw(batch, "Tile Coord: (" + tileX + ", " + tileY + ") | ID: " + tileId, 10, Gdx.graphics.getHeight() - 100);

            // Show layer offset info
            font.setColor(Color.CYAN);
            font.draw(batch, "Map Offset: " + tileMap.getLayerOffset(), 10, Gdx.graphics.getHeight() - 120);

            // Show map dimensions and tile size
            font.setColor(Color.ORANGE);
            font.draw(batch, "Map: " + tileMap.getMapWidth() + "x" + tileMap.getMapHeight() + " tiles, tileSize: " + tileMap.getTileSize() + "px", 10, Gdx.graphics.getHeight() - 140);

            // Show camera position
            font.setColor(Color.MAGENTA);
            font.draw(batch, "Camera: (" + (int)camera.position.x + ", " + (int)camera.position.y + ")", 10, Gdx.graphics.getHeight() - 160);

            // Show if current tile is solid
            boolean isSolid = tileMap.isSolidAtPixel(playerCenterX, playerCenterY);
            font.setColor(isSolid ? Color.RED : Color.GREEN);
            font.draw(batch, "Tile is: " + (isSolid ? "SOLID" : "NON-SOLID"), 10, Gdx.graphics.getHeight() - 180);
            font.setColor(Color.WHITE);
        }

        // Show bomb info
        font.setColor(Color.ORANGE);
        font.draw(batch, "Bombs: Unlimited", 10, Gdx.graphics.getHeight() - 200);

        // Show bomb cooldown
        if (player.getBombCooldown() > 0) {
            font.setColor(Color.RED);
            font.draw(batch, "Bomb Cooldown: " + String.format("%.1f", player.getBombCooldown()) + "s", 10, Gdx.graphics.getHeight() - 220);
            font.setColor(Color.WHITE);
        }

        // Show hit/dead status
        if (player.getCurrentState() == Player.PlayerState.HIT) {
            font.setColor(Color.RED);
            font.draw(batch, "HIT! -20 HP", 10, Gdx.graphics.getHeight() - 180);
            font.setColor(Color.WHITE);
        } else if (player.getCurrentState() == Player.PlayerState.DEAD) {
            font.setColor(Color.DARK_GRAY);
            font.draw(batch, "DEAD! Game Over", 10, Gdx.graphics.getHeight() - 180);
            font.setColor(Color.WHITE);
        }

        // Enemy debug states
        float y = Gdx.graphics.getHeight() - 240;
        font.setColor(Color.CYAN);
        if (enemy != null) {
            font.draw(batch, "Enemy Cucumber State: " + enemy.getDebugState() + " | HP: " + enemy.getHealth(), 10, y);
            y -= 20;
        }
        if (enemy2 != null) {
            font.draw(batch, "Enemy Bald Pirate State: " + enemy2.getDebugState() + " | HP: " + enemy2.getHealth(), 10, y);
            y -= 20;
        }
        font.setColor(Color.WHITE);

        // Controls info
        font.setColor(Color.YELLOW);
        font.draw(batch, "Controls:", 10, Gdx.graphics.getHeight() - 120);
        font.setColor(Color.WHITE);
        font.draw(batch, "A/Left Arrow: Move Left", 10, Gdx.graphics.getHeight() - 140);
        font.draw(batch, "D/Right Arrow: Move Right", 10, Gdx.graphics.getHeight() - 160);
        font.draw(batch, "W/Up Arrow: Jump", 10, Gdx.graphics.getHeight() - 180);
        font.draw(batch, "Spacebar: Place Bomb (2s cooldown)", 10, Gdx.graphics.getHeight() - 200);

        // Game time
        font.setColor(Color.CYAN);
        font.draw(batch, "Game Time: " + String.format("%.1f", gameTime) + "s", 10, Gdx.graphics.getHeight() - 220);

        // FPS with target info
        font.setColor(Color.ORANGE);
        font.draw(batch, "FPS: " + Gdx.graphics.getFramesPerSecond() + " / Target: 120", 10, 30);
        font.draw(batch, "Delta: " + String.format("%.3f", Gdx.graphics.getDeltaTime() * 1000) + "ms", 10, 50);

        // Screen info
        font.draw(batch, "Screen: " + Gdx.graphics.getWidth() + "x" + Gdx.graphics.getHeight(), 10, 50);
    }

    private Drawable makeColorDrawable(Color color) {
        Pixmap pm = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pm.setColor(color);
        pm.fill();
        Texture tex = new Texture(pm);
        pm.dispose();
        uiDisposables.add(tex);
        return new TextureRegionDrawable(new TextureRegion(tex));
    }
    private Drawable makeCircleDrawable(int diameter, Color color) {
        Pixmap pm = new Pixmap(diameter, diameter, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.SourceOver);
        pm.setColor(0, 0, 0, 0);
        pm.fill();
        pm.setColor(color);
        int r = diameter / 2;
        pm.fillCircle(r, r, r);
        Texture tex = new Texture(pm);
        pm.dispose();
        uiDisposables.add(tex);
        return new TextureRegionDrawable(new TextureRegion(tex));
    }

    @Override
    public void resize(int width, int height) {
        worldViewport.update(width, height, false);
        uiViewport.update(width, height, true);
        if (uiStage != null) uiStage.getViewport().update(width, height, true);
    }

    @Override
    public void pause() {
        // Called when the game is paused
    }

    @Override
    public void resume() {
        // Called when the game is resumed
    }

    @Override
    public void hide() {
        // Called when this screen is no longer the current screen
    }

    @Override
    public void dispose() {
        batch.dispose();
        font.dispose();
        if (tileMap != null) {
            tileMap.dispose();
        }
        if (uiSkin != null) uiSkin.dispose();
        if (uiStage != null) uiStage.dispose();
        for (Texture t : uiDisposables) { if (t != null) t.dispose(); }
        if (player != null) {
            // The player will dispose its animation manager
        }
    }

    public Player getPlayer() {
        return player;
    }
}
