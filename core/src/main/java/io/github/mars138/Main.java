package io.github.mars138;

import com.badlogic.gdx.Game; // High-level LibGDX application that manages Screens and delegating render()
import io.github.mars138.MenuScreen;


/** {@link com.badlogic.gdx.Game} implementation shared by all platforms. */
public class Main extends Game {

    @Override
    public void create() {
        // Set the initial Screen. Game will call screen.show() and then, every frame, screen.render(delta)
        setScreen(new MenuScreen());
    }

    @Override
    public void render() {
        // Game.render() automatically forwards to the current Screen's render(delta)
        // and also manages Screen lifecycle (resize/pause/resume) as needed.
        super.render();
    }

    @Override
    public void dispose() {
        super.dispose();
    }
}
