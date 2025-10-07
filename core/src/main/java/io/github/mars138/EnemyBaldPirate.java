package io.github.mars138;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;

public class EnemyBaldPirate {
	private final TileMap tileMap;
	private final EnemyAnimationManager animationManager;
	private final Rectangle bounds;
	private final Vector2 position = new Vector2();
	private Body body;
	private boolean facingRight = true;
	private float speed = 110f;
	private int health = 50;
	private int maxHealth = 50;
	private boolean dead = false;

	// Health bar rendering
	private static Texture healthBarBackground;
	private static Texture healthBarForeground;
	private static boolean healthBarTexturesInitialized = false;
	private java.util.Set<Bomb> damagedBy = new java.util.HashSet<>();
	private float hitTimer = 0f;
	// Prevent AI from overriding physics impulse during knockback
	private float knockbackLockSeconds = 0f;
	// Stun effect from player explosion skill
	private float stunTimer = 0f;
	private static final float STUN_DURATION = 1f; // 1 second stun
	private boolean hitByExplosion = false; // Track if hit by explosion skill
	// Simple attack state
	private float attackTimer = 0f;
	private float attackCooldown = 0f;
	private float attackWindup = 0f;
	private boolean preparingAttack = false;
	private float attackElapsed = 0f; // time since current attack started
	private boolean dealtThisAttack = false; // ensure only one hit per attack
	// Only the first bomb kick should have doubled cooldown
	private boolean bombKickCooldownBonusUsed = false;
	// Optional override: when set, AI chases this (bomb center) instead of player
	private Vector2 bombChaseTarget = null;
	private static final float ATTACK_DURATION = 0.6f; // seconds
	private static final float ATTACK_COOLDOWN = 1.6f; // seconds (slightly increased)
	private static final float ATTACK_WINDUP = 0.5f; // delay before strike after contact
	private static final float ATTACK_RANGE_PX = 28f; // horizontal reach
	private static final int ATTACK_DAMAGE = 25; // damage dealt to player per hit
	private BotAI ai = new FollowAI();

	public enum State { IDLE, RUN, JUMP, FALL, HIT, DEAD }
	private State state = State.IDLE;

	public EnemyBaldPirate(float x, float y, TileMap tileMap) {
		this.tileMap = tileMap;
		this.bounds = new Rectangle(x, y, 64, 64);
		this.animationManager = new EnemyAnimationManager("Pirate Bomb/Sprites/2-Enemy-Bald Pirate");
		if (tileMap.getBox2DWorld() != null) {
			this.body = tileMap.getBox2DWorld().createDynamicBody(x, y, bounds.width, bounds.height);
		}
		this.position.set(x, y);
	}

	public void update(float delta, Vector2 playerPos) {
		if (dead) return;

		// Count down knockback lock
		if (knockbackLockSeconds > 0f) knockbackLockSeconds = Math.max(0f, knockbackLockSeconds - delta);

		// Count down stun timer
		if (stunTimer > 0f) stunTimer = Math.max(0f, stunTimer - delta);

		// Provide chase target to FollowAI (bomb target if set, else player center)
		if (ai instanceof FollowAI) {
			Vector2 playerCenter = new Vector2(playerPos.x + 32f, playerPos.y + 32f);
			Vector2 target = (bombChaseTarget != null) ? bombChaseTarget : playerCenter;
			((FollowAI) ai).setPlayerPosition(target);
		}

		// Update attack timers
		if (attackCooldown > 0f) attackCooldown -= delta;
		if (attackTimer > 0f) {
			attackTimer -= delta;
			attackElapsed += delta;
		} else {
			attackElapsed = 0f;
			dealtThisAttack = false;
		}
		if (attackWindup > 0f) attackWindup -= delta;

		// During knockback or stun, skip AI-driven movement to preserve explosion impulse
		if (knockbackLockSeconds <= 0f && stunTimer <= 0f) {
			facingRight = ai.update(delta, tileMap, position, bounds, body, facingRight, speed);
		}
		if (hitTimer > 0f) {
			hitTimer -= delta;
		} else {
			hitByExplosion = false; // Reset explosion hit flag when hit timer ends
		}

		// Check attack trigger using player center - but not when stunned
		if (stunTimer <= 0f) {
			Vector2 playerCenter = new Vector2(playerPos.x + 32f, playerPos.y + 32f);
			float botCenterX = position.x + bounds.width * 0.5f;
			float dx = playerCenter.x - botCenterX;
			float dy = playerCenter.y - (position.y + bounds.height * 0.5f);
			boolean inHorizontal = Math.abs(dx) <= ATTACK_RANGE_PX;
			boolean inVertical = Math.abs(dy) <= (bounds.height * 0.6f);

			// Start windup on first contact; don't cancel if target moves away
			if (attackCooldown <= 0f && attackTimer <= 0f && inHorizontal && inVertical && !preparingAttack && attackWindup <= 0f) {
				preparingAttack = true;
				attackWindup = ATTACK_WINDUP;
			}
		}
		// While preparing/attacking or stunned, stop moving
		if (preparingAttack || attackTimer > 0f || stunTimer > 0f) {
			if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
		}
		// Commit the strike when windup completes (even if player moved)
		if (preparingAttack && attackWindup <= 0f && attackTimer <= 0f && attackCooldown <= 0f) {
			attackTimer = ATTACK_DURATION;
			attackCooldown = ATTACK_COOLDOWN;
			attackElapsed = 0f;
			dealtThisAttack = false;
			preparingAttack = false;
		}

		// Determine animation state
		EnemyAnimationManager.State anim;
		if (dead) {
			anim = EnemyAnimationManager.State.DEAD;
		} else if (hitTimer > 0f || hitByExplosion) {
			anim = EnemyAnimationManager.State.HIT;
		} else if (attackTimer > 0f) {
			anim = EnemyAnimationManager.State.ATTACK;
		} else {
			float vx = (body != null) ? Math.abs(body.getLinearVelocity().x) : 0f;
			anim = (vx > 0.05f ? EnemyAnimationManager.State.RUN : EnemyAnimationManager.State.IDLE);
		}

		animationManager.update(delta, anim);
	}

	public void syncFromPhysics() {
		if (body != null) {
			Vector2 worldPos = body.getPosition();
			position.set(worldPos.x * 64f - bounds.width / 2f, worldPos.y * 64f - bounds.height / 2f);
		}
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
			batch.draw(frame, facingRight ? position.x : position.x + bounds.width, position.y, facingRight ? bounds.width : -bounds.width, bounds.height);
		}
	}

	public Rectangle getBounds() { return bounds; }
	public Vector2 getPosition() { return position; }

	public String getDebugState() {
		return animationManager.getCurrentState().name();
	}

	public int getHealth() { return health; }

	public boolean isAttacking() { return attackTimer > 0f; }

	public int getAttackDamage() { return ATTACK_DAMAGE; }

	public boolean canDamagePlayer(Vector2 playerPos, Rectangle playerBounds) {
		// Deal damage exactly once per attack, right when the strike begins
		if (attackTimer <= 0f || dealtThisAttack) return false;
		Vector2 playerCenter = new Vector2(playerPos.x + playerBounds.width / 2f, playerPos.y + playerBounds.height / 2f);
		float botCenterX = position.x + bounds.width * 0.5f;
		float botCenterY = position.y + bounds.height * 0.5f;
		float dx = Math.abs(playerCenter.x - botCenterX);
		float dy = Math.abs(playerCenter.y - botCenterY);
		boolean inHorizontal = dx <= ATTACK_RANGE_PX;
		boolean inVertical = dy <= (bounds.height * 0.6f);
		if (inHorizontal && inVertical) {
			dealtThisAttack = true;
			return true;
		}
		return false;
	}

	// New: hit nearby bombs while attacking to knock them away
	public void tryHitNearbyBombs(java.util.List<Bomb> bombs) {
		if (attackTimer <= 0f) return;
		float botCenterX = position.x + bounds.width * 0.5f;
		float botCenterY = position.y + bounds.height * 0.5f;
		for (Bomb b : bombs) {
			Vector2 bp = b.getPosition();
			float bx = bp.x + 24f; // bomb center (48x48)
			float by = bp.y + 24f;
			float dx = bx - botCenterX;
			float dy = by - botCenterY;
			float dist = (float)Math.sqrt(dx*dx + dy*dy);
			if (dist <= 60f) {
				b.knockAway(botCenterX, botCenterY, 900f);
			}
		}
	}

	// New: prioritize bombs over chasing player; will start windup if a bomb is nearby
	public void prioritizeBombs(java.util.List<Bomb> bombs) {
		if (bombs == null || bombs.isEmpty() || stunTimer > 0f) return;
		float botCenterX = position.x + bounds.width * 0.5f;
		float botCenterY = position.y + bounds.height * 0.5f;
		Bomb nearest = null;
		float bestDist = Float.MAX_VALUE;
		for (Bomb b : bombs) {
			Vector2 p = b.getPosition();
			float bx = p.x + 24f;
			float by = p.y + 24f;
			float dx = bx - botCenterX;
			float dy = by - botCenterY;
			float dist = (float)Math.sqrt(dx*dx + dy*dy);
			if (dist < bestDist) { bestDist = dist; nearest = b; }
		}
		// Only chase if bomb is stationary, not blown, and close-ish; keep radius modest to feel like melee
		if (nearest != null && nearest.isStationary() && !nearest.isBlown() && bestDist <= 200f) {
			// Face the bomb
			float bx = nearest.getPosition().x + 24f;
			facingRight = bx >= botCenterX;
			// If we are very close to the bomb, perform an immediate kick (no windup) and set a doubled cooldown
			if (bestDist <= 60f && attackCooldown <= 0f && attackTimer <= 0f) {
				attackTimer = ATTACK_DURATION; // start attack instantly (no windup for bomb)
				// Double cooldown only for the first bomb kick, then revert to normal on later kicks
				if (!bombKickCooldownBonusUsed) {
					attackCooldown = ATTACK_COOLDOWN * 2f;
					bombKickCooldownBonusUsed = true;
				} else {
					attackCooldown = ATTACK_COOLDOWN;
				}
				attackElapsed = 0f;
				dealtThisAttack = false;
				// Stop movement during the kick
				if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
				// Try to knock the bomb right away during the attack window
				tryHitNearbyBombs(bombs);
				bombChaseTarget = null; // reached and kicked; clear override
			} else if (preparingAttack || attackTimer > 0f) {
				// While preparing/attacking (player-targeted), stop movement
				if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
				bombChaseTarget = null; // don't chase while in attack vs player
			} else {
				// Not close enough: actively chase the bomb center so AI runs to it
				bombChaseTarget = new Vector2(nearest.getPosition().x + 24f, nearest.getPosition().y + 24f);
			}
		} else {
			// No valid bomb to chase
			bombChaseTarget = null;
		}
	}

	public boolean isPreparingAttack() { return false; }

	public void applyBombs(java.util.List<Bomb> bombs) {
		if (dead) return;
    boolean tookExplosionDamageThisFrame = false;
    for (Bomb b : bombs) {
			if (b.getCurrentState() == Bomb.BombState.EXPLODING) {
            if (!damagedBy.contains(b) && b.canDamage(this) && b.isInExplosionRange(position, bounds.width, bounds.height)) {
                if (!tookExplosionDamageThisFrame) { takeDamage(20); tookExplosionDamageThisFrame = true; }
                // Lock AI briefly so impulse from explosion is visible
                knockbackLockSeconds = 0.4f;
                damagedBy.add(b);
            }
			}
			if (b.isExploded()) {
				damagedBy.remove(b);
			}
		}
	}

	private void takeDamage(int dmg) {
		health = Math.max(0, health - dmg);
		hitTimer = 0.6f;
		if (health == 0) {
			dead = true;
			if (body != null) {
				body.getWorld().destroyBody(body);
				body = null;
			}
		}
	}

	public Body getBody() {
		return body;
	}

	public boolean isDead() {
		return dead;
	}

	public int getMaxHealth() {
		return maxHealth;
	}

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
}


