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

public class MenuScreen implements Screen {
    private SpriteBatch batch;
    private BitmapFont titleFont;
    private BitmapFont buttonFont;
    private BitmapFont instructionFont;
    private OrthographicCamera camera;
    private Viewport viewport;
    private Rectangle startButton;
    private Vector3 touchPos;
    private boolean buttonHovered = false;
    private Texture whiteTexture;

    public MenuScreen() {
        // Create render tools
        batch = new SpriteBatch();

        // Create fonts
        titleFont = new BitmapFont();
        titleFont.setColor(Color.YELLOW);
        titleFont.getData().setScale(3.0f);

        buttonFont = new BitmapFont();
        buttonFont.setColor(Color.WHITE);
        buttonFont.getData().setScale(2.0f);

        instructionFont = new BitmapFont();
        instructionFont.setColor(Color.LIGHT_GRAY);
        instructionFont.getData().setScale(1.0f);

        // Create camera and viewport
        camera = new OrthographicCamera();
        viewport = new ScreenViewport(camera);

        // Create start button
        startButton = new Rectangle();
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
        // Clear screen
        ScreenUtils.clear(0.1f, 0.1f, 0.3f, 1f);

        // Update camera
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);

        // Handle input
        handleInput();

        // Begin rendering
        batch.begin();

        // Draw title
        String title = "KMA BOOM";
        float titleWidth = titleFont.draw(batch, title, 0, 0).width;
        float titleX = (Gdx.graphics.getWidth() - titleWidth) / 2f;
        float titleY = Gdx.graphics.getHeight() * 0.7f;
        titleFont.draw(batch, title, titleX, titleY);

        // Update button position and size
        float buttonWidth = 300;
        float buttonHeight = 80;
        float buttonX = (Gdx.graphics.getWidth() - buttonWidth) / 2f;
        float buttonY = Gdx.graphics.getHeight() * 0.4f;
        startButton.set(buttonX, buttonY, buttonWidth, buttonHeight);

        // Draw button background using a simple colored rectangle
        if (buttonHovered) {
            batch.setColor(0.8f, 0.8f, 1.0f, 1.0f);
        } else {
            batch.setColor(0.6f, 0.6f, 0.8f, 1.0f);
        }

        // Draw button as a filled rectangle using a white pixel texture
        batch.draw(whiteTexture, buttonX, buttonY, buttonWidth, buttonHeight);
        batch.setColor(Color.WHITE);

        // Draw button text
        String buttonText = "START GAME";
        float textWidth = buttonFont.draw(batch, buttonText, 0, 0).width;
        float textX = buttonX + (buttonWidth - textWidth) / 2f;
        float textY = buttonY + (buttonHeight + buttonFont.getData().lineHeight) / 2f;
        buttonFont.draw(batch, buttonText, textX, textY);

        // Draw instructions
        String instruction = "Click button to start playing";
        float instructionWidth = instructionFont.draw(batch, instruction, 0, 0).width;
        float instructionX = (Gdx.graphics.getWidth() - instructionWidth) / 2f;
        float instructionY = buttonY - 50;
        instructionFont.draw(batch, instruction, instructionX, instructionY);

        batch.end();
    }

    private void handleInput() {
        // Check if mouse/touch is over button
        if (Gdx.input.isTouched()) {
            touchPos.set(Gdx.input.getX(), Gdx.input.getY(), 0);
            viewport.unproject(touchPos);

            if (startButton.contains(touchPos.x, touchPos.y)) {
                // Start the game
                ((Main) Gdx.app.getApplicationListener()).setScreen(new GameScreen());
            }
        }

        // Check for mouse hover (optional)
        float mouseX = Gdx.input.getX();
        float mouseY = Gdx.graphics.getHeight() - Gdx.input.getY();

        if (mouseX >= startButton.x && mouseX <= startButton.x + startButton.width &&
            mouseY >= startButton.y && mouseY <= startButton.y + startButton.height) {
            buttonHovered = true;
        } else {
            buttonHovered = false;
        }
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
