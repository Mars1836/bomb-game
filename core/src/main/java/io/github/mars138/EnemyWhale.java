package io.github.mars138;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;

public class EnemyWhale {
    private final TileMap tileMap;
    private final EnemyAnimationManager animationManager;
    private final Rectangle bounds;
    private final Vector2 position = new Vector2();
    private Body body;

    private boolean facingRight = true;
    private float speed = 90f;
    private int health = 60;
    private int maxHealth = 60;
    private boolean dead = false;

    // Health bar rendering
    private static Texture healthBarBackground;
    private static Texture healthBarForeground;
    private static boolean healthBarTexturesInitialized = false;
    private java.util.Set<Bomb> damagedBy = new java.util.HashSet<>();
    private float hitTimer = 0f;
	// Stun effect from player explosion skill
	private float stunTimer = 0f;
	private static final float STUN_DURATION = 1f; // 1 second stun
    private boolean hitByExplosion = false; // Track if hit by explosion skill

    // Simple attack state (mirrors EnemyCucumber)
    private float attackTimer = 0f;
    private float attackCooldown = 0f;
    private float attackWindup = 0f;
    private boolean preparingAttack = false;
    private float attackElapsed = 0f;
    private boolean dealtThisAttack = false;
    private static final float ATTACK_DURATION = 0.6f;
    private static final float ATTACK_COOLDOWN = 1.6f;
    private static final float ATTACK_WINDUP = 0.5f;
    private static final float ATTACK_RANGE_PX = 28f;
    private static final int ATTACK_DAMAGE = 25; // damage dealt to player per hit
    private BotAI ai = new FollowAI();
    // Swallow bomb state
    private float swallowTimer = 0f; // plays swallow animation briefly
    private float swallowCooldown = 0f; // cooldown before next swallow
    private static final float SWALLOW_COOLDOWN = 3.0f; // seconds
    private static final float SWALLOW_RANGE_PX = 60f;

    public EnemyWhale(float x, float y, TileMap tileMap) {
        this.tileMap = tileMap;
        this.bounds = new Rectangle(x, y, 64, 64);
        // Use Whale assets
        this.animationManager = new EnemyAnimationManager("Pirate Bomb/Sprites/6-Enemy-Whale");
        if (tileMap.getBox2DWorld() != null) {
            this.body = tileMap.getBox2DWorld().createDynamicBody(x, y, bounds.width, bounds.height);
        }
        this.position.set(x, y);
    }

    public void update(float delta, Vector2 playerPos) {
        if (dead) return;

        // Pass player center to FollowAI
        if (ai instanceof FollowAI) {
            Vector2 playerCenter = new Vector2(playerPos.x + 32f, playerPos.y + 32f);
            ((FollowAI) ai).setPlayerPosition(playerCenter);
        }

        // Timers
        if (attackCooldown > 0f) attackCooldown -= delta;
        if (attackTimer > 0f) { attackTimer -= delta; attackElapsed += delta; }
        else { attackElapsed = 0f; dealtThisAttack = false; }
        if (attackWindup > 0f) attackWindup -= delta;

        // Count down stun timer
        if (stunTimer > 0f) stunTimer = Math.max(0f, stunTimer - delta);

        // During stun, skip AI-driven movement
        if (stunTimer <= 0f) {
            facingRight = ai.update(delta, tileMap, position, bounds, body, facingRight, speed);
        }

        // Start attack flow like cucumber - but not when stunned
        if (stunTimer <= 0f) {
            Vector2 pc = new Vector2(playerPos.x + 32f, playerPos.y + 32f);
            tryStartAttack(pc);
        }

        // Swallow nearby stationary bombs (priority over chasing), similar to pirate kick - but not when stunned
        if (swallowTimer > 0f) {
            swallowTimer -= delta;
        }
        if (swallowCooldown > 0f) {
            swallowCooldown -= delta;
        }
        if (swallowTimer <= 0f && swallowCooldown <= 0f && stunTimer <= 0f) {
            java.util.List<Bomb> bombs = (tileMap != null && tileMap.getBox2DWorld() != null && playerPos != null) ? null : null; // placeholder; GameScreen will call swallow helper
        }

        // Stop while preparing/attacking or stunned
        if (preparingAttack || attackTimer > 0f || stunTimer > 0f) {
            if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
        }
        if (hitTimer > 0f) {
            hitTimer -= delta;
        } else {
            hitByExplosion = false; // Reset explosion hit flag when hit timer ends
        }

        // Anim state
        EnemyAnimationManager.State anim;
        if (dead) anim = EnemyAnimationManager.State.DEAD;
        else if (hitTimer > 0f || hitByExplosion) anim = EnemyAnimationManager.State.HIT;
        else if (swallowTimer > 0f) anim = EnemyAnimationManager.State.SWALLOW;
        else if (attackTimer > 0f) anim = EnemyAnimationManager.State.ATTACK;
        else {
            float vx = (body != null) ? Math.abs(body.getLinearVelocity().x) : 0f;
            anim = (vx > 0.05f ? EnemyAnimationManager.State.RUN : EnemyAnimationManager.State.IDLE);
        }
        animationManager.update(delta, anim);
    }

    public void render(SpriteBatch batch) {
        if (dead) return;

        // Initialize health bar textures if needed
        initializeHealthBarTextures();

        // Render health bar above enemy (always visible)
        float healthBarWidth = 32f;
        float healthBarHeight = 4f;
        float healthBarX = position.x + (bounds.width - healthBarWidth) / 2f;
        float healthBarY = position.y + bounds.height + 2f; // 2 pixels above enemy

        // Draw background (red)
        batch.draw(healthBarBackground, healthBarX, healthBarY, healthBarWidth, healthBarHeight);

        // Draw foreground (green) based on health percentage
        float healthPercentage = (float) health / maxHealth;
        float currentWidth = healthBarWidth * healthPercentage;
        batch.draw(healthBarForeground, healthBarX, healthBarY, currentWidth, healthBarHeight);

        // Render enemy sprite
        TextureRegion frame = animationManager.getCurrentFrame();
        if (frame != null) {
            batch.draw(frame, facingRight ? position.x + bounds.width : position.x, position.y, facingRight ? -bounds.width : bounds.width, bounds.height);
        }
    }

    public void syncFromPhysics() {
        if (body != null) {
            Vector2 worldPos = body.getPosition();
            position.set(worldPos.x * 64f - bounds.width / 2f, worldPos.y * 64f - bounds.height / 2f);
        }
    }

    public void applyBombs(java.util.List<Bomb> bombs) {
        if (dead) return;
        // Try swallow: if bomb is stationary and close, swallow (remove it) and play swallow anim - but not when stunned
        if (stunTimer <= 0f) {
            for (Bomb b : bombs) {
            Vector2 bp = b.getPosition();
            float bx = bp.x + 24f;
            float by = bp.y + 24f;
            float cx = position.x + bounds.width * 0.5f;
            float cy = position.y + bounds.height * 0.5f;
            float dx = bx - cx;
            float dy = by - cy;
            float dist = (float)Math.sqrt(dx*dx + dy*dy);
            if (swallowCooldown <= 0f && dist <= SWALLOW_RANGE_PX && b.getCurrentState() == Bomb.BombState.ON && b.isStationary() && !b.isBlown()) {
                // Face the bomb
                facingRight = bx >= cx;
                // Stop and play swallow
                if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
                swallowTimer = 0.5f; // brief swallow animation window
                swallowCooldown = SWALLOW_COOLDOWN; // start 5s cooldown
                // Mark as exploded so player list cleans it up (no direct getter for body)
                try {
                    java.lang.reflect.Field explodedField = Bomb.class.getDeclaredField("exploded");
                    explodedField.setAccessible(true);
                    explodedField.setBoolean(b, true);
                } catch (Exception ignored) {}
                break;
            }
        }
        }
        boolean tookExplosionDamageThisFrame = false;
        for (Bomb b : bombs) {
            if (b.getCurrentState() == Bomb.BombState.EXPLODING) {
                if (!damagedBy.contains(b) && b.canDamage(this) && b.isInExplosionRange(position, bounds.width, bounds.height)) {
                    if (!tookExplosionDamageThisFrame) { takeDamage(20); tookExplosionDamageThisFrame = true; }
                    damagedBy.add(b);
                }
            }
            if (b.isExploded()) {
                damagedBy.remove(b);
            }
        }
    }

    private boolean tryStartAttack(Vector2 playerCenter) {
        if (attackCooldown > 0f || attackTimer > 0f) return false;
        float botCenterX = position.x + bounds.width * 0.5f;
        float dx = playerCenter.x - botCenterX;
        float dy = playerCenter.y - (position.y + bounds.height * 0.5f);
        boolean inHorizontal = Math.abs(dx) <= ATTACK_RANGE_PX;
        boolean inVertical = Math.abs(dy) <= (bounds.height * 0.6f);
        if (inHorizontal && inVertical && !preparingAttack && attackWindup <= 0f) {
            preparingAttack = true;
            attackWindup = ATTACK_WINDUP;
        }
        if (preparingAttack || attackTimer > 0f) {
            if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
        }
        if (preparingAttack && attackWindup <= 0f && attackTimer <= 0f && attackCooldown <= 0f) {
            attackTimer = ATTACK_DURATION;
            attackCooldown = ATTACK_COOLDOWN;
            attackElapsed = 0f;
            dealtThisAttack = false;
            preparingAttack = false;
            return true;
        }
        return inHorizontal && inVertical;
    }

    public boolean canDamagePlayer(Vector2 playerPos, Rectangle playerBounds) {
        if (attackTimer <= 0f || dealtThisAttack) return false;
        Vector2 playerCenter = new Vector2(playerPos.x + playerBounds.width / 2f, playerPos.y + playerBounds.height / 2f);
        float botCenterX = position.x + bounds.width * 0.5f;
        float botCenterY = position.y + bounds.height * 0.5f;
        float dx = Math.abs(playerCenter.x - botCenterX);
        float dy = Math.abs(playerCenter.y - botCenterY);
        boolean inHorizontal = dx <= ATTACK_RANGE_PX;
        boolean inVertical = dy <= (bounds.height * 0.6f);
        if (inHorizontal && inVertical) { dealtThisAttack = true; return true; }
        return false;
    }

    public int getAttackDamage() { return ATTACK_DAMAGE; }

    public Rectangle getBounds() { return bounds; }
    public Vector2 getPosition() { return position; }
    public Body getBody() { return body; }

    public boolean isDead() { return dead; }

    public int getMaxHealth() { return maxHealth; }

    // Apply stun effect from player explosion skill
    public void applyStun() {
        stunTimer = STUN_DURATION;
        hitByExplosion = true;
        hitTimer = 0.6f; // Show hit animation briefly
    }

    private static void initializeHealthBarTextures() {
        if (healthBarTexturesInitialized) return;

        // Create background texture (red)
        Pixmap bgPixmap = new Pixmap(32, 4, Pixmap.Format.RGBA8888);
        bgPixmap.setColor(Color.RED);
        bgPixmap.fill();
        healthBarBackground = new Texture(bgPixmap);
        bgPixmap.dispose();

        // Create foreground texture (green)
        Pixmap fgPixmap = new Pixmap(32, 4, Pixmap.Format.RGBA8888);
        fgPixmap.setColor(Color.GREEN);
        fgPixmap.fill();
        healthBarForeground = new Texture(fgPixmap);
        fgPixmap.dispose();

        healthBarTexturesInitialized = true;
    }

    private void takeDamage(int dmg) {
        health = Math.max(0, health - dmg);
        hitTimer = 0.6f;
        if (health == 0) {
            dead = true;
            if (body != null) { body.getWorld().destroyBody(body); body = null; }
        }
    }
}


