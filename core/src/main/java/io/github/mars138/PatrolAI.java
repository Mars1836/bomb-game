package io.github.mars138;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;

/**
 * Patrol AI: follows player when detected, otherwise moves randomly around the map.
 * Simple random direction changes for unique bot behavior.
 * Assumes speed is in px/s; converts to Box2D m/s with 64 px per meter.
 */
public class PatrolAI implements BotAI {
    private static final float PIXELS_PER_METER = 64f;
    private Vector2 playerPosRef = null;
    private static final float JUMP_SPEED_MPS = 5.0f; // upward jump speed in m/s
    private static final float JUMP_COOLDOWN = 0.25f; // seconds between jumps
    private float jumpCd = 0f;

    // Player detection and follow
    private static final float STOP_DIST_PX = 24;
    private static final float DETECT_RANGE_PX = 400f;

    // Simple patrol behavior
    private float patrolTimer = 0f;
    private static final float PATROL_DURATION = 2.0f; // seconds to move in one direction
    private float idleTimer = 0f;
    private static final float IDLE_DURATION = 1.5f; // seconds to idle between patrol movements
    private boolean isIdle = false;
    private boolean patrolDirection = true; // true = right, false = left
    private static final float PATROL_SPEED = 0.7f; // multiplier for patrol speed

    // Stuck detection
    private float stuckTimer = 0f;
    private static final float STUCK_DURATION = 1.0f; // seconds before considering stuck (increased)
    private Vector2 lastPosition = new Vector2();

    // Facing hysteresis to avoid flip-flop
    private static final float FACING_THRESHOLD_PX = 12f;
    private static final float FACING_LOCK_TIME = 0.45f; // seconds
    private float faceLockTimer = 0f;

    // Constructor to initialize random direction for each bot
    public PatrolAI() {
        // Randomize initial direction so bots don't all face the same way
        patrolDirection = Math.random() > 0.5f;

        // Randomize initial timers so bots don't all start at the same time
        patrolTimer = (float) Math.random() * PATROL_DURATION;
        idleTimer = (float) Math.random() * IDLE_DURATION;
        isIdle = Math.random() > 0.5f;
    }

    @Override
    public boolean update(float delta, TileMap tileMap, Vector2 position, Rectangle bounds, Body body, boolean facingRight, float speed) {
        // Update timers
        if (jumpCd > 0f) jumpCd -= delta;
        if (faceLockTimer > 0f) faceLockTimer -= delta;

        // Check if player is detected
        Vector2 playerPos = playerPosRef;
        boolean playerDetected = false;
        float distanceToPlayer = Float.MAX_VALUE;

        if (playerPos != null) {
            float botCenterX = position.x + bounds.width * 0.5f;
            float dx = playerPos.x - botCenterX;
            distanceToPlayer = Math.abs(dx);
            playerDetected = distanceToPlayer <= DETECT_RANGE_PX;
        }

        float desiredVelPx = 0f;

        if (playerDetected) {
            // Follow player behavior (similar to FollowAI)
            float botCenterX = position.x + bounds.width * 0.5f;
            float dx = playerPos.x - botCenterX;

            // Update facing direction
            if (faceLockTimer <= 0f && Math.abs(dx) > FACING_THRESHOLD_PX) {
                facingRight = dx > 0f;
                faceLockTimer = FACING_LOCK_TIME;
            }

            // Calculate movement towards player
            float adx = Math.abs(dx);
            if (adx <= STOP_DIST_PX) {
                desiredVelPx = 0f;
            } else {
                desiredVelPx = (dx > 0f ? speed : -speed);
            }

            // Reset patrol timers when following player
            patrolTimer = 0f;
            idleTimer = 0f;
            isIdle = false;

        } else {
            // Patrol behavior - random movement when player not detected
            if (isIdle) {
                idleTimer -= delta;
                desiredVelPx = 0f;

                if (idleTimer <= 0f) {
                    isIdle = false;
                    patrolTimer = PATROL_DURATION;
                    // Random direction choice
                    patrolDirection = Math.random() > 0.5f;
                }
            } else {
                patrolTimer -= delta;

                if (patrolTimer <= 0f) {
                    // Start idle period
                    isIdle = true;
                    idleTimer = IDLE_DURATION;
                    desiredVelPx = 0f;
                } else {
                    // Move in patrol direction
                    float patrolVel = speed * PATROL_SPEED;
                    desiredVelPx = patrolDirection ? patrolVel : -patrolVel;

                    // Update facing direction
                    if (faceLockTimer <= 0f) {
                        facingRight = patrolDirection;
                        faceLockTimer = FACING_LOCK_TIME;
                    }
                }
            }
        }

        // Obstacle/edge detection and handling
        boolean movingRight = desiredVelPx >= 0f;
        float probeX = position.x + (movingRight ? bounds.width + 2f : -2f);
        float feetY = position.y + 2f;
        boolean wallAhead = tileMap != null && (tileMap.isSolidAtPixel(probeX, feetY) || tileMap.isSolidAtPixel(probeX, feetY + bounds.height * 0.5f));

        // Ground checks
        float groundProbeX = position.x + (movingRight ? bounds.width + 2f : -2f);
        float groundProbeY = position.y - 2f;
        boolean groundAhead = tileMap != null && (
            tileMap.isSolidAtPixel(groundProbeX, groundProbeY) ||
            tileMap.isSolidAtPixel(groundProbeX + (movingRight ? 16f : -16f), groundProbeY) ||
            tileMap.isSolidAtPixel(groundProbeX + (movingRight ? 32f : -32f), groundProbeY)
        );

        // Grounded check
        boolean grounded = tileMap != null && tileMap.isSolidAtPixel(position.x + bounds.width * 0.5f, position.y - 2f);

        // Handle obstacles
        if (wallAhead) {
            // Try to jump over small obstacles - only when grounded
            if (body != null && jumpCd <= 0f && grounded) {
                body.setLinearVelocity(body.getLinearVelocity().x, JUMP_SPEED_MPS);
                jumpCd = JUMP_COOLDOWN;
            }
            // Note: Don't change direction here - let the stuck detection handle it
        }

        // If no ground ahead during patrol, change direction
        if (!playerDetected && !groundAhead && !isIdle) {
            patrolDirection = Math.random() > 0.5f;
            patrolTimer = PATROL_DURATION * 0.5f; // Shorter duration for direction change
        }

        // Prevent overshoot when following player
        if (playerDetected) {
            float stepPx = Math.abs(desiredVelPx) * delta;
            if (stepPx > Math.abs(playerPos.x - (position.x + bounds.width * 0.5f))) {
                desiredVelPx = 0f;
            }
        }

        // Check if bot is stuck (only when NOT detecting player)
        if (!playerDetected && desiredVelPx != 0f && !isIdle) {
            float distanceMoved = Math.abs(position.x - lastPosition.x);
            if (distanceMoved < 2f) { // Less than 2 pixel movement (increased threshold)
                stuckTimer += delta;
                if (stuckTimer >= STUCK_DURATION) {
                    // Bot is truly stuck, change direction
                    patrolDirection = Math.random() > 0.5f;
                    patrolTimer = PATROL_DURATION * 0.5f;
                    stuckTimer = 0f; // Reset stuck timer
                }
            } else {
                stuckTimer = 0f; // Reset if moving
            }
        } else {
            stuckTimer = 0f; // Reset if player detected, not moving, or idle
        }
        lastPosition.set(position);

        // Apply movement
        if (body != null) {
            float vxMps = desiredVelPx / PIXELS_PER_METER;
            if (desiredVelPx == 0f) {
                body.setLinearVelocity(0f, body.getLinearVelocity().y);
            } else {
                body.setLinearVelocity(vxMps, body.getLinearVelocity().y);
            }
        }

        return facingRight;
    }

    public void setPlayerPosition(Vector2 playerPos) {
        this.playerPosRef = playerPos;
    }
}
