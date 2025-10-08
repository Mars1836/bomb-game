package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.util.List;

/**
 * Screen displaying leaderboard for fastest times on each level
 */
public class LeaderboardScreen implements Screen {
    private SpriteBatch batch;
    private OrthographicCamera camera;
    private Viewport viewport;
    private Stage stage;
    private Skin skin;
    private BitmapFont titleFont;
    private BitmapFont headerFont;
    private BitmapFont entryFont;

    private LeaderboardManager leaderboardManager;
    private String selectedMapFile = "";

    public LeaderboardScreen() {
        initialize();
        createUI();

        // Debug: Print leaderboard status on load
        if (leaderboardManager != null) {
            System.out.println("LeaderboardScreen loaded - checking file accessibility:");
            leaderboardManager.isLeaderboardFileAccessible();
            leaderboardManager.printLeaderboardStatus();
        }
    }

    private void initialize() {
        batch = new SpriteBatch();
        camera = new OrthographicCamera();
        viewport = new ScreenViewport(camera);
        stage = new Stage(viewport);
        leaderboardManager = new LeaderboardManager();

        // Create fonts
        titleFont = new BitmapFont();
        titleFont.getData().setScale(2.5f);
        titleFont.setColor(Color.YELLOW);

        headerFont = new BitmapFont();
        headerFont.getData().setScale(1.8f);
        headerFont.setColor(Color.ORANGE);

        entryFont = new BitmapFont();
        entryFont.getData().setScale(1.2f);
        entryFont.setColor(Color.WHITE);

        // Create skin
        skin = createSkin();
    }

    private Skin createSkin() {
        Skin skin = new Skin();

        // Create button style
        TextButton.TextButtonStyle buttonStyle = new TextButton.TextButtonStyle();
        buttonStyle.font = entryFont;
        buttonStyle.up = createButtonDrawable(new Color(0.2f, 0.4f, 0.8f, 1f));
        buttonStyle.down = createButtonDrawable(new Color(0.1f, 0.3f, 0.7f, 1f));
        skin.add("default", buttonStyle);

        // Create label style
        Label.LabelStyle labelStyle = new Label.LabelStyle();
        labelStyle.font = entryFont;
        skin.add("default", labelStyle);

        return skin;
    }

    private TextureRegionDrawable createButtonDrawable(Color color) {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(color);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return new TextureRegionDrawable(new TextureRegion(texture));
    }

    private void createUI() {
        Table mainTable = new Table();
        mainTable.setFillParent(true);
        mainTable.pad(20);

        // Title
        Label titleLabel = new Label("LEADERBOARD", skin);
        titleLabel.setStyle(new Label.LabelStyle(titleFont, Color.YELLOW));
        mainTable.add(titleLabel).colspan(3).padBottom(30).row();

        // Level selection buttons
        Table levelButtonsTable = new Table();

        TextButton level1Btn = new TextButton("Level 1", skin);
        TextButton level2Btn = new TextButton("Level 2", skin);
        TextButton level3Btn = new TextButton("Level 3", skin);

        level1Btn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                selectedMapFile = "map_big_1.tmx";
                refreshLeaderboard();
            }
        });

        level2Btn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                selectedMapFile = "map_big_2.tmx";
                refreshLeaderboard();
            }
        });

        level3Btn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                selectedMapFile = "map_big_3.tmx";
                refreshLeaderboard();
            }
        });

        levelButtonsTable.add(level1Btn).pad(5).width(120).height(50);
        levelButtonsTable.add(level2Btn).pad(5).width(120).height(50);
        levelButtonsTable.add(level3Btn).pad(5).width(120).height(50);

        mainTable.add(levelButtonsTable).colspan(3).padBottom(20).row();

        // Leaderboard display
        leaderboardTable = new Table();
        leaderboardTable.setBackground(createButtonDrawable(new Color(0.1f, 0.1f, 0.2f, 0.8f)));

        ScrollPane scrollPane = new ScrollPane(leaderboardTable);
        scrollPane.setScrollingDisabled(false, true);
        scrollPane.setFadeScrollBars(false);

        mainTable.add(scrollPane).colspan(3).fill().expand().padBottom(20).row();

        // Back button
        TextButton backBtn = new TextButton("Back to Menu", skin);
        backBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                ((Main) Gdx.app.getApplicationListener()).setScreen(new MenuScreen());
            }
        });

        mainTable.add(backBtn).colspan(3).width(200).height(60);

        stage.addActor(mainTable);

        // Default to Level 1
        selectedMapFile = "map_big_1.tmx";
        refreshLeaderboard();

        Gdx.input.setInputProcessor(stage);
    }

    private Table leaderboardTable;

    private void refreshLeaderboard() {
        leaderboardTable.clear();

        if (selectedMapFile.isEmpty()) {
            return;
        }

        // Header
        Label headerLabel = new Label("Fastest Times - " + getMapName(selectedMapFile), skin);
        headerLabel.setStyle(new Label.LabelStyle(headerFont, Color.ORANGE));
        leaderboardTable.add(headerLabel).colspan(3).padBottom(15).row();

        // Column headers
        Label rankHeader = new Label("Rank", skin);
        Label timeHeader = new Label("Time", skin);
        Label dateHeader = new Label("Date", skin);

        rankHeader.setStyle(new Label.LabelStyle(headerFont, Color.LIGHT_GRAY));
        timeHeader.setStyle(new Label.LabelStyle(headerFont, Color.LIGHT_GRAY));
        dateHeader.setStyle(new Label.LabelStyle(headerFont, Color.LIGHT_GRAY));

        leaderboardTable.add(rankHeader).pad(5).width(80);
        leaderboardTable.add(timeHeader).pad(5).width(120);
        leaderboardTable.add(dateHeader).pad(5).width(100).row();

        // Leaderboard entries
        List<LeaderboardManager.LeaderboardEntry> entries =
            leaderboardManager.getLeaderboard(selectedMapFile);

        if (entries.isEmpty()) {
            Label noDataLabel = new Label("No records yet!", skin);
            noDataLabel.setStyle(new Label.LabelStyle(entryFont, Color.GRAY));
            leaderboardTable.add(noDataLabel).colspan(3).pad(20);
        } else {
            for (int i = 0; i < entries.size(); i++) {
                LeaderboardManager.LeaderboardEntry entry = entries.get(i);

                // Rank with medal emoji
                String rankText = "#" + (i + 1);
                if (i == 0) rankText = "🥇 #1";
                else if (i == 1) rankText = "🥈 #2";
                else if (i == 2) rankText = "🥉 #3";

                Label rankLabel = new Label(rankText, skin);
                Label timeLabel = new Label(entry.getFormattedTime(), skin);
                Label dateLabel = new Label(entry.getFormattedDate(), skin);

                // Highlight top 3
                Color entryColor = i < 3 ? Color.YELLOW : Color.WHITE;
                rankLabel.setStyle(new Label.LabelStyle(entryFont, entryColor));
                timeLabel.setStyle(new Label.LabelStyle(entryFont, entryColor));
                dateLabel.setStyle(new Label.LabelStyle(entryFont, entryColor));

                leaderboardTable.add(rankLabel).pad(3).width(80);
                leaderboardTable.add(timeLabel).pad(3).width(120);
                leaderboardTable.add(dateLabel).pad(3).width(100).row();
            }
        }
    }

    private String getMapName(String mapFile) {
        if (mapFile.contains("map_big_1")) return "Level 1";
        if (mapFile.contains("map_big_2")) return "Level 2";
        if (mapFile.contains("map_big_3")) return "Level 3";
        return mapFile;
    }

    @Override
    public void render(float delta) {
        ScreenUtils.clear(0.1f, 0.1f, 0.3f, 1f);

        stage.act(delta);
        stage.draw();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(stage);
    }

    @Override
    public void hide() {
    }

    @Override
    public void pause() {
    }

    @Override
    public void resume() {
    }

    @Override
    public void dispose() {
        batch.dispose();
        stage.dispose();
        skin.dispose();
        titleFont.dispose();
        headerFont.dispose();
        entryFont.dispose();
    }
}
