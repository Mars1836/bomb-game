package io.github.mars138;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import java.util.concurrent.ThreadLocalRandom;

public class RandomPatrolAI implements BotAI {
	private float switchTimer = 0f;
	private static final float MIN_SWITCH = 1.5f;
	private static final float MAX_SWITCH = 3.5f;

	@Override
	public boolean update(float delta, TileMap tileMap, Vector2 position, Rectangle bounds, Body body, boolean facingRight, float speed) {
		// random switch direction periodically
		switchTimer -= delta;
		if (switchTimer <= 0f) {
			if (ThreadLocalRandom.current().nextFloat() < 0.4f) facingRight = !facingRight;
			float r = ThreadLocalRandom.current().nextFloat();
			switchTimer = MIN_SWITCH + r * (MAX_SWITCH - MIN_SWITCH);
		}

		float desiredXVel = (facingRight ? speed : -speed);
		// obstacle/edge probes
		float probeX = position.x + (facingRight ? bounds.width + 2f : -2f);
		float feetY = position.y + 2f;
		boolean wallAhead = tileMap.isSolidAtPixel(probeX, feetY) || tileMap.isSolidAtPixel(probeX, feetY + bounds.height * 0.5f);
		float groundProbeX = position.x + (facingRight ? bounds.width + 2f : -2f);
		float groundProbeY = position.y - 2f;
		boolean groundAhead = tileMap.isSolidAtPixel(groundProbeX, groundProbeY);
		if (wallAhead || !groundAhead) {
			facingRight = !facingRight;
			desiredXVel = (facingRight ? speed : -speed);
		}

		if (body != null) {
			body.setLinearVelocity(desiredXVel / 64f, body.getLinearVelocity().y);
		}
		return facingRight;
	}
}


