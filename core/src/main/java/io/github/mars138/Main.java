package io.github.mars138;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.Color;

/** {@link com.badlogic.gdx.Game} implementation shared by all platforms. */
public class Main extends Game {
    private BitmapFont font;

    @Override
    public void create() {
        font = new BitmapFont();
        font.setColor(Color.WHITE);
        font.getData().setScale(1.5f);

        // Set the game screen
        setScreen(new GameScreen());
    }

    @Override
    public void render() {
        // The Game class handles rendering by delegating to the current screen
        super.render();
    }

    @Override
    public void dispose() {
        font.dispose();
        super.dispose();
    }
}
