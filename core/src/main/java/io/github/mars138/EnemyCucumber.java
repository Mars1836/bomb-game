package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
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
	private float speed = 120f;
	private int health = 100;
	private boolean dead = false;
	private java.util.Set<Bomb> damagedBy = new java.util.HashSet<>();
	private float hitTimer = 0f;
	private BotAI ai = new AttackAI();

	public enum State { IDLE, RUN, JUMP, FALL, HIT, DEAD }
	private State state = State.IDLE;

	public EnemyCucumber(float x, float y, TileMap tileMap) {
		this.tileMap = tileMap;
		this.bounds = new Rectangle(x, y, 64, 64);
		this.animationManager = new EnemyAnimationManager("Pirate Bomb/Sprites/3-Enemy-Cucumber");
		// Reuse AnimationManager path conventions: ensure cucumber animations are loaded similarly if needed
		if (tileMap.getBox2DWorld() != null) {
			this.body = tileMap.getBox2DWorld().createDynamicBody(x, y, bounds.width, bounds.height);
			System.out.println("DEBUG: Cucumber created at " + x + ", " + y + " with body: " + (body != null ? "YES" : "NO"));
		} else {
			System.out.println("DEBUG: Cucumber created at " + x + ", " + y + " but NO Box2D world!");
		}
		this.position.set(x, y);
	}

	public void update(float delta, Vector2 playerPos) {
		if (dead) return;

		// Set player position for attack AI
		if (ai instanceof AttackAI) {
			((AttackAI) ai).setPlayerPosition(playerPos);
		}

		// Debug: Log position and body status (only for first few frames)
		// if (body != null) {
		// 	Vector2 bodyPos = body.getPosition();
		// 	System.out.println("DEBUG: Cucumber at " + position.x + ", " + position.y + " | Body at " + bodyPos.x + ", " + bodyPos.y + " | Velocity: " + body.getLinearVelocity().x + ", " + body.getLinearVelocity().y);
		// } else {
		// 	System.out.println("DEBUG: Cucumber at " + position.x + ", " + position.y + " | NO BODY!");
		// }

		facingRight = ai.update(delta, tileMap, position, bounds, body, facingRight, speed);
		if (hitTimer > 0f) hitTimer -= delta;

		// Determine animation state
		EnemyAnimationManager.State anim;
		if (dead) {
			anim = EnemyAnimationManager.State.DEAD;
		} else if (hitTimer > 0f) {
			anim = EnemyAnimationManager.State.HIT;
		} else if (ai instanceof AttackAI && ((AttackAI) ai).isAttacking()) {
			anim = EnemyAnimationManager.State.ATTACK;
		} else if (ai instanceof AttackAI && ((AttackAI) ai).isPreparingAttack()) {
			// Hiển thị IDLE khi chuẩn bị tấn công (có thể thay bằng animation khác)
			anim = EnemyAnimationManager.State.IDLE;
		} else {
			float vx = (body != null) ? Math.abs(body.getLinearVelocity().x) : 0f;
			anim = (vx > 0.05f ? EnemyAnimationManager.State.RUN : EnemyAnimationManager.State.IDLE);
		}

		animationManager.update(delta, anim);
	}

	public void render(SpriteBatch batch) {
		if (dead) return;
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

	public String getDebugState() {
		return animationManager.getCurrentState().name();
	}

	public int getHealth() { return health; }

	public boolean isAttacking() {
		return ai instanceof AttackAI && ((AttackAI) ai).isAttacking();
	}

	public boolean canDamagePlayer(Vector2 playerPos, Rectangle playerBounds) {
		// Chỉ gây damage khi đang tấn công thực sự (không phải khi chuẩn bị)
		if (!isAttacking() || (ai instanceof AttackAI && !((AttackAI) ai).canDealDamage())) {
			return false;
		}

		// Check if player is in attack range
		float distance = position.dst(playerPos);
		if (distance > 80f) { // Same as ATTACK_RANGE in AttackAI
			return false;
		}

		// Check if player is in attack zone phía trước bot (chỉ gây damage khi player ở trong vùng attack)
		if (ai instanceof AttackAI) {
			boolean playerInAttackZone = ((AttackAI) ai).isPlayerInAttackZone(playerPos, position, facingRight, bounds);
			return playerInAttackZone;
		}

		return true; // Fallback for other AI types
	}

	public boolean isPreparingAttack() {
		return ai instanceof AttackAI && ((AttackAI) ai).isPreparingAttack();
	}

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
}


