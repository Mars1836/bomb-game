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
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

public class MenuScreen implements Screen {
    private SpriteBatch batch;
    private BitmapFont titleFont;
    private BitmapFont buttonFont;
    private BitmapFont instructionFont;
    private OrthographicCamera camera;
    private Viewport viewport;
    private Rectangle btnBot;
    private Rectangle btnPvp;
    private Rectangle btnLeaderboard;
    private Rectangle btnExit;
    private Vector3 touchPos;
    private boolean buttonHovered = false;
    private Texture whiteTexture;
    private Stage uiStage;
    private ImageButton btnAudioToggle;
    private boolean audioEnabled = true;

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

        // Create buttons
        btnBot = new Rectangle();
        btnPvp = new Rectangle();
        btnLeaderboard = new Rectangle();
        btnExit = new Rectangle();
        touchPos = new Vector3();

        // Create white texture for button background
        whiteTexture = createWhiteTexture();

        // Initialize UI stage for audio button
        uiStage = new Stage(viewport);
        createAudioToggleButton();

        // Set input processor
        Gdx.input.setInputProcessor(uiStage);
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

        // Update button positions and sizes
        float buttonWidth = 380;
        float buttonHeight = 96;
        float centerX = (Gdx.graphics.getWidth() - buttonWidth) / 2f;
        float gap = 24f;
        float topY = Gdx.graphics.getHeight() * 0.55f;
        btnBot.set(centerX, topY, buttonWidth, buttonHeight);
        btnLeaderboard.set(centerX, topY - (buttonHeight + gap), buttonWidth, buttonHeight);
        btnExit.set(centerX, topY - 2 * (buttonHeight + gap), buttonWidth, buttonHeight);

        // Helper to draw a button
        drawButton(batch, btnBot, "START GAME");
        drawButton(batch, btnLeaderboard, "LEADERBOARD");
        drawButton(batch, btnExit, "THOAT");

        // Draw instructions
        String instruction = "Chon che do choi";
        float instructionWidth = instructionFont.draw(batch, instruction, 0, 0).width;
        float instructionX = (Gdx.graphics.getWidth() - instructionWidth) / 2f;
        float instructionY = btnExit.y - 50f;
        instructionFont.draw(batch, instruction, instructionX, instructionY);

        batch.end();

        // Render UI stage (audio button)
        uiStage.act(Gdx.graphics.getDeltaTime());
        uiStage.draw();
    }

    private void handleInput() {
        // Check if mouse/touch is over button
        if (Gdx.input.justTouched()) {
            touchPos.set(Gdx.input.getX(), Gdx.input.getY(), 0);
            viewport.unproject(touchPos);
            if (btnBot.contains(touchPos.x, touchPos.y)) {
                ((Main) Gdx.app.getApplicationListener()).setScreen(new MapSelectionScreen());
            } else if (btnLeaderboard.contains(touchPos.x, touchPos.y)) {
                ((Main) Gdx.app.getApplicationListener()).setScreen(new LeaderboardScreen());
            } else if (btnExit.contains(touchPos.x, touchPos.y)) {
                Gdx.app.exit();
            }
        }

        // Check for mouse hover (optional)
        float mouseX = Gdx.input.getX();
        float mouseY = Gdx.graphics.getHeight() - Gdx.input.getY();

        if ((mouseX >= btnBot.x && mouseX <= btnBot.x + btnBot.width &&
             mouseY >= btnBot.y && mouseY <= btnBot.y + btnBot.height) ||
            (mouseX >= btnLeaderboard.x && mouseX <= btnLeaderboard.x + btnLeaderboard.width &&
             mouseY >= btnLeaderboard.y && mouseY <= btnLeaderboard.y + btnLeaderboard.height) ||
            (mouseX >= btnExit.x && mouseX <= btnExit.x + btnExit.width &&
             mouseY >= btnExit.y && mouseY <= btnExit.y + btnExit.height)) {
            buttonHovered = true;
        } else {
            buttonHovered = false;
        }
    }

    private void drawButton(SpriteBatch batch, Rectangle rect, String text) {
        // background
        batch.setColor(buttonHovered ? new Color(0.8f,0.8f,1f,1f) : new Color(0.6f,0.6f,0.8f,1f));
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

    private void createAudioToggleButton() {
        // Load audio button textures
        Texture audioOnTexture = new Texture(Gdx.files.internal("audio/audio-on-v2.png"));
        Texture audioOffTexture = new Texture(Gdx.files.internal("audio/audio-off-v2.png"));

        // Create drawables
        Drawable audioOnDrawable = new TextureRegionDrawable(new TextureRegion(audioOnTexture));
        Drawable audioOffDrawable = new TextureRegionDrawable(new TextureRegion(audioOffTexture));

        // Create ImageButton style
        com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle audioStyle = new com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle();
        audioStyle.imageUp = audioEnabled ? audioOnDrawable : audioOffDrawable;
        audioStyle.imageDown = audioEnabled ? audioOffDrawable : audioOnDrawable;

        // Create the button
        btnAudioToggle = new ImageButton(audioStyle);

        // Position the button (top-left, positioned lower to avoid conflicts)
        btnAudioToggle.setPosition(20, Gdx.graphics.getHeight() - 180);
        btnAudioToggle.setSize(80, 80);

        // Add click listener
        btnAudioToggle.addListener(new ClickListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                toggleAudio();
                return true;
            }
        });

        // Add to stage
        uiStage.addActor(btnAudioToggle);
    }

    private void toggleAudio() {
        audioEnabled = !audioEnabled;

        // Update AudioManager if available
        AudioManager audioManager = AudioManager.getInstance();
        if (audioManager != null) {
            audioManager.setMusicEnabled(audioEnabled);
            audioManager.setSoundEnabled(audioEnabled);
        }

        // Update button appearance
        updateAudioButtonAppearance();

        Gdx.app.log("MenuScreen", "Audio " + (audioEnabled ? "enabled" : "disabled"));
    }

    private void updateAudioButtonAppearance() {
        if (btnAudioToggle != null) {
            // Load textures again to create new drawables
            Texture audioOnTexture = new Texture(Gdx.files.internal("audio/audio-on-v2.png"));
            Texture audioOffTexture = new Texture(Gdx.files.internal("audio/audio-off-v2.png"));

            Drawable audioOnDrawable = new TextureRegionDrawable(new TextureRegion(audioOnTexture));
            Drawable audioOffDrawable = new TextureRegionDrawable(new TextureRegion(audioOffTexture));

            com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle audioStyle = new com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle();
            audioStyle.imageUp = audioEnabled ? audioOnDrawable : audioOffDrawable;
            audioStyle.imageDown = audioEnabled ? audioOffDrawable : audioOnDrawable;

            btnAudioToggle.setStyle(audioStyle);
        }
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
        if (uiStage != null) {
            uiStage.dispose();
        }
    }
}
