package io.github.mars138;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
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
	private int health = 100;
	private boolean dead = false;
	private java.util.Set<Bomb> damagedBy = new java.util.HashSet<>();
	private float hitTimer = 0f;
	// Simple attack state
	private float attackTimer = 0f;
	private float attackCooldown = 0f;
	private float attackWindup = 0f;
	private boolean preparingAttack = false;
	private float attackElapsed = 0f; // time since current attack started
	private boolean dealtThisAttack = false; // ensure only one hit per attack
	private static final float ATTACK_DURATION = 0.6f; // seconds
	private static final float ATTACK_COOLDOWN = 1.6f; // seconds (slightly increased)
	private static final float ATTACK_WINDUP = 0.5f; // delay before strike after contact
	private static final float ATTACK_RANGE_PX = 28f; // horizontal reach
	private BotAI ai = new FollowAI();

	public enum State { IDLE, RUN, JUMP, FALL, HIT, DEAD }
	private State state = State.IDLE;

	public EnemyBaldPirate(float x, float y, TileMap tileMap) {
		this.tileMap = tileMap;
		this.bounds = new Rectangle(x, y, 64, 64);
		this.animationManager = new EnemyAnimationManager("Pirate Bomb/Sprites/2-Enemy-Bald Pirate");
		if (tileMap.getBox2DWorld() != null) {
			this.body = tileMap.getBox2DWorld().createDynamicBody(x, y, bounds.width, bounds.height);
			System.out.println("DEBUG: Pirate created at " + x + ", " + y + " with body: " + (body != null ? "YES" : "NO"));
		} else {
			System.out.println("DEBUG: Pirate created at " + x + ", " + y + " but NO Box2D world!");
		}
		this.position.set(x, y);
	}

	public void update(float delta, Vector2 playerPos) {
		if (dead) return;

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

		facingRight = ai.update(delta, tileMap, position, bounds, body, facingRight, speed);
		if (hitTimer > 0f) hitTimer -= delta;

		// Check attack trigger using player center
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
		// While preparing/attacking, stop moving
		if (preparingAttack || attackTimer > 0f) {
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
		} else if (hitTimer > 0f) {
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

	public boolean isPreparingAttack() { return false; }

	public void applyBombs(java.util.List<Bomb> bombs) {
		if (dead) return;
		for (Bomb b : bombs) {
			if (b.getCurrentState() == Bomb.BombState.EXPLODING) {
				if (!damagedBy.contains(b) && b.canDamage(this) && b.isInExplosionRange(position, bounds.width, bounds.height)) {
					takeDamage(20);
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
}


