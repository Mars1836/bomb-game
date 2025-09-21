package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;

public class MapSelectionScreen implements Screen {
    private SpriteBatch batch;
    private BitmapFont titleFont;
    private BitmapFont buttonFont;
    private BitmapFont instructionFont;
    private OrthographicCamera camera;
    private Viewport viewport;

    // Map selection buttons
    private Rectangle btnMap1;
    private Rectangle btnMap2;
    private Rectangle btnMap3;
    private Rectangle btnBack;

    private Vector3 touchPos;
    private Rectangle hoveredButton = null;
    private Texture whiteTexture;

    // Map information
    private String[] mapNames = {"MAP 1", "MAP 2", "MAP 3"};
    private String[] mapFiles = {"map/map_big_1.tmx", "map/map_big_2.tmx", "map/map_big_3.tmx"};

    public MapSelectionScreen() {
        // Create render tools
        batch = new SpriteBatch();

        // Create fonts
        titleFont = new BitmapFont();
        titleFont.setColor(Color.YELLOW);
        titleFont.getData().setScale(2.5f);

        buttonFont = new BitmapFont();
        buttonFont.setColor(Color.WHITE);
        buttonFont.getData().setScale(1.8f);

        instructionFont = new BitmapFont();
        instructionFont.setColor(Color.LIGHT_GRAY);
        instructionFont.getData().setScale(1.2f);

        // Create camera and viewport
        camera = new OrthographicCamera();
        viewport = new ScreenViewport(camera);

        // Create buttons
        btnMap1 = new Rectangle();
        btnMap2 = new Rectangle();
        btnMap3 = new Rectangle();
        btnBack = new Rectangle();
        touchPos = new Vector3();

        // Create white texture for button background
        whiteTexture = createWhiteTexture();
    }

    @Override
    public void show() {
        // Called when this screen becomes the current screen
    }

    @Override
    public void render(float delta) {
        // Clear screen with darker blue background
        ScreenUtils.clear(0.05f, 0.1f, 0.2f, 1f);

        // Update camera
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);

        // Handle input
        handleInput();

        // Begin rendering
        batch.begin();

        // Draw title
        String title = "CHON MAP";
        float titleWidth = titleFont.draw(batch, title, 0, 0).width;
        float titleX = (Gdx.graphics.getWidth() - titleWidth) / 2f;
        float titleY = Gdx.graphics.getHeight() * 0.85f;
        titleFont.draw(batch, title, titleX, titleY);

        // Update button positions and sizes
        float buttonWidth = 320;
        float buttonHeight = 80;
        float centerX = (Gdx.graphics.getWidth() - buttonWidth) / 2f;
        float gap = 20f;
        float topY = Gdx.graphics.getHeight() * 0.65f;

        btnMap1.set(centerX, topY, buttonWidth, buttonHeight);
        btnMap2.set(centerX, topY - (buttonHeight + gap), buttonWidth, buttonHeight);
        btnMap3.set(centerX, topY - 2f * (buttonHeight + gap), buttonWidth, buttonHeight);
        btnBack.set(centerX, topY - 3.5f * (buttonHeight + gap), buttonWidth, buttonHeight);

        // Helper to draw a button
        drawButton(batch, btnMap1, mapNames[0]);
        drawButton(batch, btnMap2, mapNames[1]);
        drawButton(batch, btnMap3, mapNames[2]);
        drawButton(batch, btnBack, "QUAY LAI");

        // Draw instructions
        String instruction = "Chon map de bat dau chien dau";
        float instructionWidth = instructionFont.draw(batch, instruction, 0, 0).width;
        float instructionX = (Gdx.graphics.getWidth() - instructionWidth) / 2f;
        float instructionY = btnBack.y - 40f;
        instructionFont.draw(batch, instruction, instructionX, instructionY);

        batch.end();
    }

    private void handleInput() {
        // Check if mouse/touch is over button
        if (Gdx.input.justTouched()) {
            touchPos.set(Gdx.input.getX(), Gdx.input.getY(), 0);
            viewport.unproject(touchPos);

            if (btnMap1.contains(touchPos.x, touchPos.y)) {
                // Start game with map 1
                System.out.println("DEBUG: Selected map: " + mapFiles[0]);
                ((Main) Gdx.app.getApplicationListener()).setScreen(new GameScreen(mapFiles[0]));
            } else if (btnMap2.contains(touchPos.x, touchPos.y)) {
                // Start game with map 2
                System.out.println("DEBUG: Selected map: " + mapFiles[1]);
                ((Main) Gdx.app.getApplicationListener()).setScreen(new GameScreen(mapFiles[1]));
            } else if (btnMap3.contains(touchPos.x, touchPos.y)) {
                // Start game with map 3
                System.out.println("DEBUG: Selected map: " + mapFiles[2]);
                ((Main) Gdx.app.getApplicationListener()).setScreen(new GameScreen(mapFiles[2]));
            } else if (btnBack.contains(touchPos.x, touchPos.y)) {
                // Go back to menu
                ((Main) Gdx.app.getApplicationListener()).setScreen(new MenuScreen());
            }
        }

        // Check for mouse hover (optional)
        float mouseX = Gdx.input.getX();
        float mouseY = Gdx.graphics.getHeight() - Gdx.input.getY();

        // Reset hovered button
        hoveredButton = null;

        // Check each button individually
        if (mouseX >= btnMap1.x && mouseX <= btnMap1.x + btnMap1.width &&
            mouseY >= btnMap1.y && mouseY <= btnMap1.y + btnMap1.height) {
            hoveredButton = btnMap1;
        } else if (mouseX >= btnMap2.x && mouseX <= btnMap2.x + btnMap2.width &&
                   mouseY >= btnMap2.y && mouseY <= btnMap2.y + btnMap2.height) {
            hoveredButton = btnMap2;
        } else if (mouseX >= btnMap3.x && mouseX <= btnMap3.x + btnMap3.width &&
                   mouseY >= btnMap3.y && mouseY <= btnMap3.y + btnMap3.height) {
            hoveredButton = btnMap3;
        } else if (mouseX >= btnBack.x && mouseX <= btnBack.x + btnBack.width &&
                   mouseY >= btnBack.y && mouseY <= btnBack.y + btnBack.height) {
            hoveredButton = btnBack;
        }
    }

    private void drawButton(SpriteBatch batch, Rectangle rect, String text) {
        // background - check if this specific button is hovered
        boolean isHovered = (hoveredButton != null && hoveredButton.equals(rect));
        batch.setColor(isHovered ? new Color(0.8f,0.8f,1f,1f) : new Color(0.4f,0.4f,0.7f,1f));
        batch.draw(whiteTexture, rect.x, rect.y, rect.width, rect.height);
        batch.setColor(Color.WHITE);
        // text
        float textWidth = buttonFont.draw(batch, text, 0, 0).width;
        float textX = rect.x + (rect.width - textWidth) / 2f;
        float textY = rect.y + (rect.height + buttonFont.getData().lineHeight) / 2f;
        buttonFont.draw(batch, text, textX, textY);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void pause() {
    }

    @Override
    public void resume() {
    }

    @Override
    public void hide() {
    }

    private Texture createWhiteTexture() {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    @Override
    public void dispose() {
        batch.dispose();
        titleFont.dispose();
        buttonFont.dispose();
        instructionFont.dispose();
        if (whiteTexture != null) {
            whiteTexture.dispose();
        }
    }
}
