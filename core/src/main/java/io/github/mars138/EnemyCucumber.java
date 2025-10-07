package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;

public class EnemyCucumber {
	private final TileMap tileMap;
	private final EnemyAnimationManager animationManager;
	private final Rectangle bounds;
	private final Vector2 position = new Vector2();
	private final Vector2 velocity = new Vector2();
	private Body body;

	private boolean facingRight = true;
	private float speed = 180f; // increased by 1.5x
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
	private float attackElapsed = 0f;
	private boolean dealtThisAttack = false;
	private static final float ATTACK_DURATION = 0.6f; // seconds
	private static final float ATTACK_COOLDOWN = 1.6f; // seconds (slightly increased)
	private static final float ATTACK_WINDUP = 0.5f; // delay before strike after contact
	private static final float ATTACK_RANGE_PX = 28f; // horizontal reach
	private static final int ATTACK_DAMAGE = 25; // damage dealt to player per hit
	// Blow bomb mechanism
	private static final float BOMB_DETECTION_RANGE = 200f; // range to detect stationary bombs (increased)
	private static final float BOMB_BLOW_RANGE = 48f; // range to blow bomb (increased)
	private static final float BOMB_BLOW_DURATION = 0.3f; // duration of blow animation (reduced for instant effect)
	private static final float BOMB_BLOW_COOLDOWN = 3.0f; // cooldown between blow attempts
	private float bombBlowTimer = 0f;
	private float bombBlowCooldown = 0f;
	private Bomb targetBomb = null;
	private BotAI ai = new FollowAI();

	public enum State { IDLE, RUN, JUMP, FALL, HIT, DEAD }
	private State state = State.IDLE;

	public EnemyCucumber(float x, float y, TileMap tileMap) {
		this.tileMap = tileMap;
		this.bounds = new Rectangle(x, y, 64, 64);
		this.animationManager = new EnemyAnimationManager("Pirate Bomb/Sprites/3-Enemy-Cucumber");
		// Reuse AnimationManager path conventions: ensure cucumber animations are loaded similarly if needed
		if (tileMap.getBox2DWorld() != null) {
			this.body = tileMap.getBox2DWorld().createDynamicBody(x, y, bounds.width, bounds.height);
		}
		this.position.set(x, y);
	}

	public void update(float delta, Vector2 playerPos, java.util.List<Bomb> bombs) {
		if (dead) return;

		// Count down knockback lock
		if (knockbackLockSeconds > 0f) knockbackLockSeconds = Math.max(0f, knockbackLockSeconds - delta);

		// Count down stun timer
		if (stunTimer > 0f) stunTimer = Math.max(0f, stunTimer - delta);

		// Count down bomb blow timer and cooldown
		if (bombBlowTimer > 0f) bombBlowTimer = Math.max(0f, bombBlowTimer - delta);
		if (bombBlowCooldown > 0f) bombBlowCooldown = Math.max(0f, bombBlowCooldown - delta);

		// Provide PLAYER CENTER (not bottom-left) to FollowAI
		if (ai instanceof FollowAI) {
			Vector2 playerCenter = new Vector2(playerPos.x + 32f, playerPos.y + 32f);
			((FollowAI) ai).setPlayerPosition(playerCenter);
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


		// Check for bomb blowing behavior (PRIORITY over attacking player) - but not when stunned
		if (stunTimer <= 0f) {
			checkBombBlowing(bombs);
		}

		// During knockback, stun, or bomb blowing, skip AI-driven movement
		if (knockbackLockSeconds <= 0f && stunTimer <= 0f && bombBlowTimer <= 0f) {
			// If we have a target bomb, move towards it instead of player
			if (targetBomb != null) {
				facingRight = moveTowardsBomb(delta, targetBomb);
			} else {
				facingRight = ai.update(delta, tileMap, position, bounds, body, facingRight, speed);
			}
		}

		// Only try to attack player if not blowing a bomb and not stunned
		if (bombBlowTimer <= 0f && stunTimer <= 0f) {
			Vector2 pc = new Vector2(playerPos.x + 32f, playerPos.y + 32f);
			tryStartAttack(pc);
		}
		// Hard-stop movement while in windup/attack, stun, or blowing bomb
		if (preparingAttack || attackTimer > 0f || stunTimer > 0f || bombBlowTimer > 0f) {
			if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
		}
		if (hitTimer > 0f) {
			hitTimer -= delta;
		} else {
			hitByExplosion = false; // Reset explosion hit flag when hit timer ends
		}

		// Determine animation state
		EnemyAnimationManager.State anim;
		if (dead) {
			anim = EnemyAnimationManager.State.DEAD;
		} else if (hitTimer > 0f || hitByExplosion) {
			anim = EnemyAnimationManager.State.HIT;
		} else if (bombBlowTimer > 0f) {
			anim = EnemyAnimationManager.State.BLOW; // Use BLOW animation for blowing
		} else if (attackTimer > 0f) {
			anim = EnemyAnimationManager.State.ATTACK;
		} else {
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
			// Cucumber base frames face left; invert flip so it faces movement direction
			batch.draw(frame, facingRight ? position.x + bounds.width : position.x, position.y, facingRight ? -bounds.width : bounds.width, bounds.height);
		}
	}

	public Rectangle getBounds() { return bounds; }
	public Vector2 getPosition() { return position; }

	public void syncFromPhysics() {
		if (body != null) {
			Vector2 worldPos = body.getPosition();
			position.set(worldPos.x * 64f - bounds.width / 2f, worldPos.y * 64f - bounds.height / 2f);
		}
	}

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

	private boolean tryStartAttack(Vector2 playerCenter) {
		if (attackCooldown > 0f || attackTimer > 0f) return false;
		float botCenterX = position.x + bounds.width * 0.5f;
		float dx = playerCenter.x - botCenterX;
		float dy = playerCenter.y - (position.y + bounds.height * 0.5f);
		boolean inHorizontal = Math.abs(dx) <= ATTACK_RANGE_PX;
		boolean inVertical = Math.abs(dy) <= (bounds.height * 0.6f);
		// Start windup on first contact only
		if (inHorizontal && inVertical && !preparingAttack && attackWindup <= 0f) {
			preparingAttack = true;
			attackWindup = ATTACK_WINDUP;
		}
		// While preparing/attacking, stop
		if (preparingAttack || attackTimer > 0f) {
			if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
		}
		// Commit the strike after windup completes, regardless of current range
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

	public String getDebugState() {
		return animationManager.getCurrentState().name();
	}

	public int getHealth() { return health; }

	public boolean isAttacking() { return attackTimer > 0f; }

	public int getAttackDamage() { return ATTACK_DAMAGE; }

	public boolean canDamagePlayer(Vector2 playerPos, Rectangle playerBounds) {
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

	public boolean isPreparingAttack() { return false; }

	private void takeDamage(int dmg) {
		health = Math.max(0, health - dmg);
		hitTimer = 0.6f; // show HIT briefly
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

	private void checkBombBlowing(java.util.List<Bomb> bombs) {
		// If already blowing a bomb or on cooldown, continue
		if (bombBlowTimer > 0f || bombBlowCooldown > 0f) return;

		// Always look for the nearest bomb (refresh target)
		Bomb nearestBomb = findNearestStationaryBomb(bombs);

		// If we found a bomb, make it our target
		if (nearestBomb != null) {
			targetBomb = nearestBomb;
		}

		// If we have a target bomb, check if we can blow it
		if (targetBomb != null) {
			Vector2 bombPos = targetBomb.getPosition();
			Vector2 myCenter = new Vector2(position.x + bounds.width / 2f, position.y + bounds.height / 2f);
			float distance = myCenter.dst(bombPos);

			// If bomb is in blow range, blow it INSTANTLY
			if (distance <= BOMB_BLOW_RANGE) {
				blowBomb(bombs);
			}
			// If bomb is too far or no longer stationary, clear target
			else if (distance > BOMB_DETECTION_RANGE || !targetBomb.isStationary()) {
				targetBomb = null;
			}
		}
	}

	private Bomb findNearestStationaryBomb(java.util.List<Bomb> bombs) {
		Bomb nearest = null;
		float nearestDistance = Float.MAX_VALUE;
		Vector2 myCenter = new Vector2(position.x + bounds.width / 2f, position.y + bounds.height / 2f);

		for (Bomb bomb : bombs) {
			// Only consider ON bombs that are stationary and not already blown
			if (bomb.getCurrentState() == Bomb.BombState.ON && bomb.isStationary() && !bomb.isBlown()) {
				Vector2 bombPos = bomb.getPosition();
				float distance = myCenter.dst(bombPos);
				if (distance <= BOMB_DETECTION_RANGE && distance < nearestDistance) {
					nearest = bomb;
					nearestDistance = distance;
				}
			}
		}
		return nearest;
	}

	private void blowBomb(java.util.List<Bomb> bombs) {
		if (targetBomb != null) {
			Vector2 myCenter = new Vector2(position.x + bounds.width / 2f, position.y + bounds.height / 2f);

			// Blow all bombs in range
			for (Bomb bomb : bombs) {
				if (bomb.getCurrentState() == Bomb.BombState.ON && !bomb.isBlown()) {
					Vector2 bombPos = bomb.getPosition();
					float bombCenterX = bombPos.x + 24f; // bomb center
					float bombCenterY = bombPos.y + 24f;
					float distance = myCenter.dst(new Vector2(bombCenterX, bombCenterY));

					// If bomb is in blow range, blow it
					if (distance <= BOMB_BLOW_RANGE) {
						bomb.setBlown(true);
					}
				}
			}

			// Set cooldown and animation timer
			bombBlowTimer = BOMB_BLOW_DURATION;
			bombBlowCooldown = BOMB_BLOW_COOLDOWN;

			// Trigger explosion effect at target bomb position
			if (tileMap != null && tileMap.getBox2DWorld() != null) {
				Vector2 bombPos = targetBomb.getPosition();
				float bombCenterX = bombPos.x + 24f; // bomb center
				float bombCenterY = bombPos.y + 24f;
				// Apply small explosion force for visual effect
				tileMap.getBox2DWorld().applyExplosionForce(bombCenterX, bombCenterY, 32f, 2.0f);
				// Play boom sound effect
				AudioManager.getInstance().playBoomSound();
			}

			targetBomb = null; // Clear target after blowing
		}
	}

	private boolean moveTowardsBomb(float delta, Bomb bomb) {
		if (bomb == null || body == null) return facingRight;

		Vector2 bombPos = bomb.getPosition();
		Vector2 myCenter = new Vector2(position.x + bounds.width / 2f, position.y + bounds.height / 2f);
		float dx = bombPos.x - myCenter.x;
		float distance = myCenter.dst(bombPos);

		// Face the bomb
		boolean newFacingRight = dx > 0f;

		// If we're close enough to blow, stop moving and let the blow happen
		if (distance <= BOMB_BLOW_RANGE) {
			body.setLinearVelocity(0f, body.getLinearVelocity().y);
			return newFacingRight;
		}

		// Move towards bomb
		float desiredVelPx = (Math.abs(dx) > 8f) ? (dx > 0f ? speed : -speed) : 0f;

		// Apply movement
		if (desiredVelPx != 0f) {
			float vxMps = desiredVelPx / 64f; // Convert to m/s
			body.setLinearVelocity(vxMps, body.getLinearVelocity().y);
		} else {
			body.setLinearVelocity(0f, body.getLinearVelocity().y);
		}

		return newFacingRight;
	}
}


