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
    private Vector2 playerPosRef = null;
    private static final float JUMP_SPEED_MPS = 5.0f; // reduced upward jump speed in m/s
    private float debugTimer = 0f;
    private static final float JUMP_COOLDOWN = 0.25f; // seconds between jumps
    private float jumpCd = 0f;
    // Single control: stop distance from player (pixels)
    private static final float STOP_DIST_PX = 24;
    // Detection range (pixels)
    private static final float DETECT_RANGE_PX = 400f;
    // Facing hysteresis to avoid flip-flop
    private static final float FACING_THRESHOLD_PX = 12f;
    private static final float FACING_LOCK_TIME = 0.45f; // seconds
    private float faceLockTimer = 0f;

    @Override
    public boolean update(float delta, TileMap tileMap, Vector2 position, Rectangle bounds, Body body, boolean facingRight, float speed) {
        // Update timers
        if (jumpCd > 0f) jumpCd -= delta;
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
        float dx = playerPos.x - botCenterX;
        if (Math.abs(dx) > STOP_DIST_PX) facingRight = dx > 0f;

        // Horizontal follow: single stop distance
        float adx = Math.abs(dx);
        // Only detect/follow within detection range
        if (adx > DETECT_RANGE_PX) {
            if (body != null) {
                body.setLinearVelocity(0f, body.getLinearVelocity().y);
            }
            // debug
            debugTimer += delta;
            if (debugTimer >= 1.0f) {
                debugTimer = 0f;
                System.out.println("FOLLOW DEBUG | OUT OF RANGE adx=" + (int)adx);
            }
            return facingRight;
        }
        float desiredVelPx = (adx <= STOP_DIST_PX) ? 0f : (dx > 0f ? speed : -speed);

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
            // Try to jump over small obstacles; allow consecutive jumps with a small cooldown
            if (body != null && jumpCd <= 0f) {
                float vy = body.getLinearVelocity().y;
                if (grounded || vy <= 0.2f) {
                    body.setLinearVelocity(body.getLinearVelocity().x, JUMP_SPEED_MPS);
                    jumpCd = JUMP_COOLDOWN;
                }
            }
        } // if no ground ahead but allowDrop == true, keep desiredVelPx to walk off the ledge

        // Prevent overshoot: if intended step this frame would pass the player, stop instead
        float stepPx = Math.abs(desiredVelPx) * delta;
        if (stepPx > adx) desiredVelPx = 0f;

        if (body != null) {
            float vxMps = desiredVelPx / PIXELS_PER_METER;
            if (desiredVelPx == 0f) {
                body.setLinearVelocity(0f, body.getLinearVelocity().y);
            } else {
                body.setLinearVelocity(vxMps, body.getLinearVelocity().y);
            }
        }

        // Debug log each 1s
        debugTimer += delta;
        if (debugTimer >= 1.0f) {
            debugTimer = 0f;
            System.out.println(
                "FOLLOW DEBUG | BotX=" + (int)position.x +
                " BotY=" + (int)position.y +
                " CenterX=" + (int)botCenterX +
                " PlayerX=" + (int)playerPos.x +
                " PlayerY=" + (int)playerPos.y +
                " dX=" + (int)(playerPos.x - botCenterX) +
                " velPx=" + (int)desiredVelPx +
                " wallAhead=" + wallAhead +
                " groundAhead=" + groundAhead +
                " grounded=" + grounded
            );
        }

        return facingRight;
    }

    public void setPlayerPosition(Vector2 playerPos) {
        this.playerPosRef = playerPos;
    }
}


