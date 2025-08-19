package io.github.mars138;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;

public interface BotAI {
	// Returns updated facingRight after applying movement
	boolean update(float delta,
				 TileMap tileMap,
				 Vector2 position,
				 Rectangle bounds,
				 Body body,
				 boolean facingRight,
				 float speed);
}


