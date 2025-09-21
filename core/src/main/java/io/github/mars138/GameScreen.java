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
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Rectangle;
import java.util.ArrayList;

public class GameScreen implements Screen { // Main gameplay screen controlling update/render order
    private SpriteBatch batch;
    private BitmapFont font;
    private Player player;
    private TileMap tileMap;
    private ArrayList<EnemyCucumber> cucumbers = new ArrayList<>();
    private ArrayList<EnemyBaldPirate> pirates = new ArrayList<>();
    private ArrayList<EnemyWhale> whales = new ArrayList<>();
    private float gameTime = 0f;
    private float enemyAttackCooldown = 0f;
    private OrthographicCamera camera;
    private OrthographicCamera uiCamera;
    private Viewport worldViewport;
    private Viewport uiViewport;
    private Stage uiStage;
    private Skin uiSkin;
    private TextButton btnLeft, btnRight, btnJump, btnBomb, btnPause;
    private boolean isPaused = false;
    private com.badlogic.gdx.scenes.scene2d.ui.Table pauseTable;
    private boolean isGameOver = false;
    private com.badlogic.gdx.scenes.scene2d.ui.Table gameOverTable;
    private ArrayList<Texture> uiDisposables = new ArrayList<>();
    private int mobileBtnSize = 200; // diameter of circular buttons (increased for mobile)

    // Map selection support
    private String selectedMapFile;
    private boolean isVictory = false;
    private com.badlogic.gdx.scenes.scene2d.ui.Table victoryTable;

    public GameScreen() {
        this("map/map_big_1.tmx"); // Default map
    }

    public GameScreen(String mapFile) {
        this.selectedMapFile = mapFile;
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
        btnPause = new TextButton("Pause", roundStyle);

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

        // Pause button (top-right small)
        com.badlogic.gdx.scenes.scene2d.ui.Table pauseBtnTable = new com.badlogic.gdx.scenes.scene2d.ui.Table();
        pauseBtnTable.setFillParent(true);
        pauseBtnTable.top().right().pad(10);
        pauseBtnTable.add(btnPause).width(mobileBtnSize * 0.6f).height(mobileBtnSize * 0.6f);
        uiStage.addActor(pauseBtnTable);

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
            @Override public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                player.releaseTouchBomb();
            }
        });

        btnPause.addListener(new ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                isPaused = true;
                if (pauseTable != null) pauseTable.setVisible(true);
                return true;
            }
        });
        // Build a simple pause overlay with Cancel (resume) and Exit (to menu)
        pauseTable = new com.badlogic.gdx.scenes.scene2d.ui.Table();
        pauseTable.setFillParent(true);
        pauseTable.setVisible(false);
        uiStage.addActor(pauseTable);

        com.badlogic.gdx.scenes.scene2d.ui.TextButton btnCancel = new com.badlogic.gdx.scenes.scene2d.ui.TextButton("Resume", roundStyle);
        com.badlogic.gdx.scenes.scene2d.ui.TextButton btnExitMenu = new com.badlogic.gdx.scenes.scene2d.ui.TextButton("Exit to Menu", roundStyle);

        pauseTable.center();
        pauseTable.add(btnCancel).width(mobileBtnSize * 1.6f).height(mobileBtnSize * 0.8f).pad(10); pauseTable.row();
        pauseTable.add(btnExitMenu).width(mobileBtnSize * 1.6f).height(mobileBtnSize * 0.8f).pad(10);

        btnCancel.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                isPaused = false;
                pauseTable.setVisible(false);
                return true;
            }
        });
        btnExitMenu.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                isPaused = false;
                pauseTable.setVisible(false);
                ((Main) Gdx.app.getApplicationListener()).setScreen(new MenuScreen());
                return true;
            }
        });

        // Build Game Over overlay (hidden by default)
        gameOverTable = new com.badlogic.gdx.scenes.scene2d.ui.Table();
        gameOverTable.setFillParent(true);
        gameOverTable.setVisible(false);
        uiStage.addActor(gameOverTable);

        com.badlogic.gdx.scenes.scene2d.ui.TextButton btnPlayAgain = new com.badlogic.gdx.scenes.scene2d.ui.TextButton("Play Again", roundStyle);
        com.badlogic.gdx.scenes.scene2d.ui.TextButton btnGoMenu = new com.badlogic.gdx.scenes.scene2d.ui.TextButton("Exit to Menu", roundStyle);

        gameOverTable.center();
        gameOverTable.add(btnPlayAgain).width(mobileBtnSize * 1.8f).height(mobileBtnSize * 0.9f).pad(12); gameOverTable.row();
        gameOverTable.add(btnGoMenu).width(mobileBtnSize * 1.8f).height(mobileBtnSize * 0.9f).pad(12);

        btnPlayAgain.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                ((Main) Gdx.app.getApplicationListener()).setScreen(new GameScreen());
                return true;
            }
        });
        btnGoMenu.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                ((Main) Gdx.app.getApplicationListener()).setScreen(new MenuScreen());
                return true;
            }
        });

        // Build Victory overlay (hidden by default)
        victoryTable = new com.badlogic.gdx.scenes.scene2d.ui.Table();
        victoryTable.setFillParent(true);
        victoryTable.setVisible(false);
        uiStage.addActor(victoryTable);

        com.badlogic.gdx.scenes.scene2d.ui.TextButton btnNextMap = new com.badlogic.gdx.scenes.scene2d.ui.TextButton("Map Tiep", roundStyle);
        com.badlogic.gdx.scenes.scene2d.ui.TextButton btnVictoryMenu = new com.badlogic.gdx.scenes.scene2d.ui.TextButton("Ve Menu", roundStyle);

        victoryTable.center();
        victoryTable.add(btnNextMap).width(mobileBtnSize * 1.8f).height(mobileBtnSize * 0.9f).pad(12); victoryTable.row();
        victoryTable.add(btnVictoryMenu).width(mobileBtnSize * 1.8f).height(mobileBtnSize * 0.9f).pad(12);

        btnNextMap.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                ((Main) Gdx.app.getApplicationListener()).setScreen(new MapSelectionScreen());
                return true;
            }
        });
        btnVictoryMenu.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                ((Main) Gdx.app.getApplicationListener()).setScreen(new MenuScreen());
                return true;
            }
        });

        // Route input to stage on mobile; desktop will still capture keyboard automatically
        Gdx.input.setInputProcessor(new com.badlogic.gdx.InputMultiplexer(uiStage));
    }

    private void initializeGame() {
        if (tileMap != null) return; // Already initialized

        // Create world first (tile map also builds Box2D world for collisions)
        // Use selected map file
        try {
            System.out.println("DEBUG: GameScreen loading map: " + selectedMapFile);
            tileMap = new TileMap(selectedMapFile);
            System.out.println("DEBUG: Map loaded successfully: " + selectedMapFile);
        } catch (Exception e) {
            System.out.println("DEBUG: Failed to load map: " + selectedMapFile + ", error: " + e.getMessage());
            throw e;
        }

        // Spawn entities
        float playerCenterX = tileMap.hasPlayerSpawn() ? tileMap.getPlayerSpawnCenterX() : (Gdx.graphics.getWidth() / 2f);
        float playerCenterY = tileMap.hasPlayerSpawn() ? tileMap.getPlayerSpawnCenterY() : 200f;
        float playerX = playerCenterX - 32f;
        float playerY = playerCenterY - 32f;
        player = new Player(playerX, playerY, tileMap);
        // Enemy spawns from TMX - ONLY spawn enemies that exist in the map
        java.util.List<com.badlogic.gdx.math.Vector2> cucumberSpawns = tileMap.getEnemyCucumberSpawns();
        java.util.List<com.badlogic.gdx.math.Vector2> pirateSpawns = tileMap.getEnemyBaldPirateSpawns();

        if (cucumberSpawns != null && !cucumberSpawns.isEmpty()) {
            System.out.println("DEBUG: Creating " + cucumberSpawns.size() + " cucumber enemies from map");
            for (com.badlogic.gdx.math.Vector2 p : cucumberSpawns) {
                System.out.println("DEBUG: Creating cucumber at " + p.x + ", " + p.y);
                // Check if spawn position is valid (not in solid tile)
                if (tileMap.isValidSpawnPosition(p.x, p.y)) {
                    cucumbers.add(new EnemyCucumber(p.x - 32f, p.y - 32f, tileMap));
                    System.out.println("DEBUG: Cucumber spawn VALID");
                } else {
                    System.out.println("DEBUG: Cucumber spawn INVALID - skipping");
                }
            }
        } else {
            System.out.println("DEBUG: No cucumber spawns found in map - skipping cucumber creation");
        }

        if (pirateSpawns != null && !pirateSpawns.isEmpty()) {
            System.out.println("DEBUG: Creating " + pirateSpawns.size() + " pirate enemies from map");
            for (com.badlogic.gdx.math.Vector2 p : pirateSpawns) {
                System.out.println("DEBUG: Creating pirate at " + p.x + ", " + p.y);
                // Check if spawn position is valid (not in solid tile)
                if (tileMap.isValidSpawnPosition(p.x, p.y)) {
                    pirates.add(new EnemyBaldPirate(p.x - 32f, p.y - 32f, tileMap));
                    System.out.println("DEBUG: Pirate spawn VALID");
                } else {
                    System.out.println("DEBUG: Pirate spawn INVALID - skipping");
                }
            }
        } else {
            System.out.println("DEBUG: No pirate spawns found in map - skipping pirate creation");
        }

        // Only spawn whales if they exist in the map
        java.util.List<com.badlogic.gdx.math.Vector2> whaleSpawns = tileMap.getEnemyWhaleSpawns();
        if (whaleSpawns != null && !whaleSpawns.isEmpty()) {
            System.out.println("DEBUG: Creating " + whaleSpawns.size() + " whale enemies from map");
            for (com.badlogic.gdx.math.Vector2 p : whaleSpawns) {
                System.out.println("DEBUG: Creating whale at " + p.x + ", " + p.y);
                if (tileMap.isValidSpawnPosition(p.x, p.y)) {
                    whales.add(new EnemyWhale(p.x - 32f, p.y - 32f, tileMap));
                    System.out.println("DEBUG: Whale spawn VALID");
                } else {
                    System.out.println("DEBUG: Whale spawn INVALID - skipping");
                }
            }
        } else {
            System.out.println("DEBUG: No whale spawns found in map - skipping whale creation");
        }
    }

    @Override
    public void show() {
        // Called when this screen becomes the current screen
        initializeGame();
    }

    @Override
    public void render(float delta) {
        // Check if game is initialized
        if (tileMap == null || player == null) {
            // Show loading screen or wait
            ScreenUtils.clear(0.1f, 0.1f, 0.2f, 1f);
            return;
        }

        // Accumulate total elapsed time in this screen
        gameTime += delta;

        // Update game logic
        // Step physics once per frame via TileMap's world
        if (!isPaused) {
            if (tileMap.getBox2DWorld() != null) { // guard if world failed to init
                tileMap.getBox2DWorld().update(delta);
            }
        }

        // Update entities' input/AI and internal state
        if (!isPaused && !isGameOver) {
            player.update(delta);
            for (EnemyCucumber e : cucumbers) { e.update(delta, player.getPosition(), player.getBombs()); }
            for (EnemyBaldPirate e : pirates) {
                // Make pirates prefer interacting with bombs before chasing
                e.prioritizeBombs(player.getBombs());
                e.update(delta, player.getPosition());
            }
            for (EnemyWhale e : whales) { e.update(delta, player.getPosition()); }
        } else {
            // paused: skip game updates
        }
        // Pull render positions from physics bodies (Box2D uses meters; we convert to pixels)
        player.syncFromPhysics();
        for (EnemyCucumber e : cucumbers) { e.syncFromPhysics(); }
        for (EnemyBaldPirate e : pirates) { e.syncFromPhysics(); }
        for (EnemyWhale e : whales) { e.syncFromPhysics(); }

        // Apply bomb damage to enemies
        for (EnemyCucumber e : cucumbers) { e.applyBombs(player.getBombs()); }
        for (EnemyBaldPirate e : pirates) { e.applyBombs(player.getBombs()); }
        for (EnemyWhale e : whales) { e.applyBombs(player.getBombs()); }

        // Check for bomb reignition (blown bombs can be reignited by nearby explosions)
        checkBombReignition(player.getBombs());

        // Apply enemy attack damage to player
        if (!isPaused && !isGameOver) applyEnemyAttacks();

        // Check victory condition (all enemies defeated)
        if (!isPaused && !isGameOver && !isVictory) {
            checkVictoryCondition();
        }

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

        // Render background layers
        tileMap.renderBackground(batch);

        // Render player and enemy
        player.render(batch);
        for (EnemyCucumber e : cucumbers) { e.render(batch); }
        for (EnemyBaldPirate e : pirates) { e.render(batch); }
        for (EnemyWhale e : whales) { e.render(batch); }

        // Render foreground layers (above entities)
        tileMap.renderForeground(batch);

        // Debug overlays disabled as requested
        // tileMap.renderCarpetDebug(batch);
        // tileMap.renderOneWayPhysicsDebug(batch);

        // Switch to UI camera and render HUD
        uiViewport.apply();
        batch.setProjectionMatrix(uiCamera.combined);
        renderUI();
        // Draw mobile controls on top
        uiStage.act(delta);
        uiStage.draw();

        // Show victory overlay if victory condition is met
        if (isVictory && victoryTable != null) {
            victoryTable.setVisible(true);
        }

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

    private void renderUI() { // Draw HUD text with the UI camera
        // Player info
        font.setColor(Color.WHITE);
        font.draw(batch, "Player Position: (" + (int)player.getPosition().x + ", " + (int)player.getPosition().y + ")", 10, Gdx.graphics.getHeight() - 20);
        font.draw(batch, "Player State: " + player.getCurrentState(), 10, Gdx.graphics.getHeight() - 40);
        font.draw(batch, "Health: " + player.getHealth() + "/" + player.getMaxHealth(), 10, Gdx.graphics.getHeight() - 60);

        // debug UI removed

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
            isGameOver = true;
            if (gameOverTable != null) gameOverTable.setVisible(true);
        }

        // Enemy status
        float y = Gdx.graphics.getHeight() - 240;
        font.setColor(Color.CYAN);

        // Count living enemies
        int livingCucumbers = 0, livingPirates = 0, livingWhales = 0;
        for (EnemyCucumber e : cucumbers) {
            if (!e.isDead()) livingCucumbers++;
        }
        for (EnemyBaldPirate e : pirates) {
            if (!e.isDead()) livingPirates++;
        }
        for (EnemyWhale e : whales) {
            if (!e.isDead()) livingWhales++;
        }

        int totalLivingEnemies = livingCucumbers + livingPirates + livingWhales;
        font.setColor(Color.YELLOW);
        font.draw(batch, "Enemy Con Lai: " + totalLivingEnemies, 10, y); y -= 20;

        font.setColor(Color.CYAN);
        font.draw(batch, "Cucumbers: " + livingCucumbers + "/" + cucumbers.size(), 10, y); y -= 20;
        font.draw(batch, "Bald Pirates: " + livingPirates + "/" + pirates.size(), 10, y); y -= 20;
        font.draw(batch, "Whales: " + livingWhales + "/" + whales.size(), 10, y); y -= 20;

        // Debug: Show which enemies have bodies and their positions
        int cucumberBodies = 0;
        int activeCucumbers = 0;
        for (EnemyCucumber e : cucumbers) {
            if (e.getBody() != null) {
                cucumberBodies++;
                // Check if enemy is moving (has velocity)
                if (e.getBody().getLinearVelocity().x != 0 || e.getBody().getLinearVelocity().y != 0) {
                    activeCucumbers++;
                }
            }
        }
        int pirateBodies = 0;
        int activePirates = 0;
        for (EnemyBaldPirate e : pirates) {
            if (e.getBody() != null) {
                pirateBodies++;
                // Check if enemy is moving (has velocity)
                if (e.getBody().getLinearVelocity().x != 0 || e.getBody().getLinearVelocity().y != 0) {
                    activePirates++;
                }
            }
        }
        font.draw(batch, "Cucumber Bodies: " + cucumberBodies, 10, y); y -= 20;
        font.draw(batch, "Pirate Bodies: " + pirateBodies, 10, y); y -= 20;
        font.draw(batch, "Active Cucumbers: " + activeCucumbers, 10, y); y -= 20;
        font.draw(batch, "Active Pirates: " + activePirates, 10, y); y -= 20;
        font.setColor(Color.WHITE);
        if (isPaused) {
            font.setColor(Color.YELLOW);
            font.draw(batch, "PAUSED", Gdx.graphics.getWidth()/2f - 40, Gdx.graphics.getHeight() - 80);
            font.setColor(Color.WHITE);
        }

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

    private void applyEnemyAttacks() {
        if (player == null) return;

        // Update cooldown
        if (enemyAttackCooldown > 0f) {
            enemyAttackCooldown -= Gdx.graphics.getDeltaTime();
            return;
        }

        Vector2 playerPos = player.getPosition();
        Rectangle playerBounds = player.getBounds();
        boolean tookDamage = false;

        // Check cucumber attacks (apply hit mid-attack only once)
        for (EnemyCucumber e : cucumbers) {
            if (e.canDamagePlayer(playerPos, playerBounds)) {
                player.takeDamage(e.getAttackDamage());
                // Light 45-degree knockback
                Vector2 ec = new Vector2(e.getPosition().x + e.getBounds().width * 0.5f, e.getPosition().y + e.getBounds().height * 0.5f);
                player.knockbackFrom(ec.x, ec.y, 260f);
                tookDamage = true;
                break;
            }
        }

        // Check pirate attacks
        if (!tookDamage) {
            for (EnemyBaldPirate e : pirates) {
                if (e.canDamagePlayer(playerPos, playerBounds)) {
                    player.takeDamage(e.getAttackDamage());
                    Vector2 ec = new Vector2(e.getPosition().x + e.getBounds().width * 0.5f, e.getPosition().y + e.getBounds().height * 0.5f);
                    player.knockbackFrom(ec.x, ec.y, 300f);
                    tookDamage = true;
                    break;
                }
                // Also allow pirate to hit away nearby bombs while attacking
                if (player != null && player.getBombs() != null) {
                    e.tryHitNearbyBombs(player.getBombs());
                }
            }
        }

        // Check whale attacks
        if (!tookDamage) {
            for (EnemyWhale e : whales) {
                if (e.canDamagePlayer(playerPos, playerBounds)) {
                    player.takeDamage(e.getAttackDamage());
                    Vector2 ec = new Vector2(e.getPosition().x + e.getBounds().width * 0.5f, e.getPosition().y + e.getBounds().height * 0.5f);
                    player.knockbackFrom(ec.x, ec.y, 280f);
                    tookDamage = true;
                    break;
                }
            }
        }

        // Set cooldown if player took damage
        if (tookDamage) {
            enemyAttackCooldown = 1.0f; // 1 second cooldown
        }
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

    private void checkVictoryCondition() {
        // Count living enemies
        int livingEnemies = 0;

        // Check cucumbers
        for (EnemyCucumber e : cucumbers) {
            if (!e.isDead()) {
                livingEnemies++;
            }
        }

        // Check pirates
        for (EnemyBaldPirate e : pirates) {
            if (!e.isDead()) {
                livingEnemies++;
            }
        }

        // Check whales
        for (EnemyWhale e : whales) {
            if (!e.isDead()) {
                livingEnemies++;
            }
        }

        // If no living enemies, player wins
        if (livingEnemies == 0) {
            isVictory = true;
            if (victoryTable != null) {
                victoryTable.setVisible(true);
            }
        }
    }

    private void checkBombReignition(java.util.List<Bomb> bombs) {
        if (bombs == null || bombs.isEmpty()) return;

        // For each bomb that is currently exploding
        for (Bomb explodingBomb : bombs) {
            if (explodingBomb.getCurrentState() == Bomb.BombState.EXPLODING) {
                // Check all other bombs to see if they can be reignited
                for (Bomb otherBomb : bombs) {
                    if (otherBomb != explodingBomb &&
                        otherBomb.isBlown() &&
                        otherBomb.canBeReignited() &&
                        otherBomb.getCurrentState() == Bomb.BombState.BOMB_BLOWN) {

                        // Check if the blown bomb is within explosion range
                        if (explodingBomb.isInExplosionRange(otherBomb.getPosition(), otherBomb.getBounds().width, otherBomb.getBounds().height)) {
                            System.out.println("DEBUG: Reigniting blown bomb!");
                            otherBomb.reignite();
                        }
                    }
                }
            }
        }
    }
}
