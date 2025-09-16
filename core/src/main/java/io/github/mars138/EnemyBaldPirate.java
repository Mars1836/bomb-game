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

		// Provide player position to FollowAI
		if (ai instanceof FollowAI) {
			((FollowAI) ai).setPlayerPosition(playerPos);
		}

		facingRight = ai.update(delta, tileMap, position, bounds, body, facingRight, speed);
		if (hitTimer > 0f) hitTimer -= delta;

		// Determine animation state
		EnemyAnimationManager.State anim;
		if (dead) {
			anim = EnemyAnimationManager.State.DEAD;
		} else if (hitTimer > 0f) {
			anim = EnemyAnimationManager.State.HIT;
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

	public boolean isAttacking() { return false; }

	public boolean canDamagePlayer(Vector2 playerPos, Rectangle playerBounds) { return false; }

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


