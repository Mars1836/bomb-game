package io.github.mars138;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;

/**
 * Simple AI: follow the player horizontally with smoothing and obstacle probe.
 * Assumes speed is in px/s; converts to Box2D m/s with 64 px per meter.
 */
public class FollowAI implements BotAI {
    private static final float PIXELS_PER_METER = 64f;
    private static final float DEADZONE_PX = 6f; // avoid jitter when very close
    private Vector2 playerPosRef = null;
    private static final float JUMP_SPEED_MPS = 6.5f; // upward jump speed in m/s

    @Override
    public boolean update(float delta, TileMap tileMap, Vector2 position, Rectangle bounds, Body body, boolean facingRight, float speed) {
        // Prefer injected player position
        Vector2 playerPos = playerPosRef;
        // Fallbacks if not injected
        if (playerPos == null && tileMap != null && tileMap.getBox2DWorld() != null) {
            // If your engine provides an accessor, wire it here; otherwise movement will pause until injected
            // playerPos = tileMap.getBox2DWorld().getPlayerPixelPosSafe();
        }
        if (playerPos == null) {
            if (body != null) body.setLinearVelocity(0, body.getLinearVelocity().y);
            return facingRight;
        }

        // Decide facing by comparing against bot center
        float botCenterX = position.x + bounds.width * 0.5f;
        if (playerPos.x > botCenterX) facingRight = true; else if (playerPos.x < botCenterX) facingRight = false;

        // Horizontal follow with deadzone
        float dx = playerPos.x - botCenterX;
        float desiredVelPx = Math.abs(dx) <= DEADZONE_PX ? 0f : (dx > 0f ? speed : -speed);

        // Obstacle/edge probes: decide wall/ground and whether we should jump or drop
        boolean movingRight = desiredVelPx >= 0f;
        float probeX = position.x + (movingRight ? bounds.width + 2f : -2f);
        float feetY = position.y + 2f;
        boolean wallAhead = tileMap != null && (tileMap.isSolidAtPixel(probeX, feetY) || tileMap.isSolidAtPixel(probeX, feetY + bounds.height * 0.5f));
        // ground checks (a few pixels ahead, slightly below feet)
        float groundProbeX = position.x + (movingRight ? bounds.width + 2f : -2f);
        float groundProbeY = position.y - 2f;
        boolean groundAhead = tileMap != null && (
            tileMap.isSolidAtPixel(groundProbeX, groundProbeY) ||
            tileMap.isSolidAtPixel(groundProbeX + (movingRight ? 16f : -16f), groundProbeY) ||
            tileMap.isSolidAtPixel(groundProbeX + (movingRight ? 32f : -32f), groundProbeY)
        );
        // grounded check at current feet
        boolean grounded = tileMap != null && tileMap.isSolidAtPixel(position.x + bounds.width * 0.5f, position.y - 2f);

        // Allow dropping off ledges unconditionally when chasing (always drop across gaps)
        boolean allowDrop = !groundAhead;
        if (wallAhead) {
            // Try to jump over small obstacles if on ground and player is not far below
            if (grounded && body != null && playerPos.y > position.y + 12f) {
                // perform jump by setting upward velocity
                body.setLinearVelocity(body.getLinearVelocity().x, JUMP_SPEED_MPS);
            } else {
                desiredVelPx = 0f;
            }
        } // if no ground ahead but allowDrop == true, keep desiredVelPx to walk off the ledge

        if (body != null) {
            float vxMps = desiredVelPx / PIXELS_PER_METER;
            body.setLinearVelocity(vxMps, body.getLinearVelocity().y);
        }

        return facingRight;
    }

    public void setPlayerPosition(Vector2 playerPos) {
        this.playerPosRef = playerPos;
    }
}


