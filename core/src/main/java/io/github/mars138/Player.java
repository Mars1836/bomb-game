package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import java.util.*;

public class Player {
	private Vector2 position;
	private Vector2 velocity;
	private float speed = 300f;
	private float jumpForce = 220f;
	private boolean isOnGround = false;

	private Rectangle bounds;
	private TileMap tileMap;
	private Body playerBody;

	private AnimationManager animationManager;
	private PlayerState currentState = PlayerState.IDLE;
	private float stateTime = 0f;
	private float deadTimer = 0f;

	private int health = 100;
	private int maxHealth = 100;
	private boolean facingRight = true;

	private int bombCount = 999;
	private int maxBombCount = 999;
	private float bombCooldown = 0f;
	private static final float BOMB_COOLDOWN_TIME = 0.7f; // shorter cooldown
	private ArrayList<Bomb> bombs;
	private Set<Bomb> damagedBombs;
	private boolean placeBombPressed = false;

	private boolean moveLeft = false;
	private boolean moveRight = false;
	private boolean jumpPressed = false;
	private boolean canJump = true;

	// Brief window to avoid input overriding physics knockback
	private float knockbackLockSeconds = 0f;

	private boolean touchJumpPressed = false;
	private boolean touchBombPressed = false;

	// Simple joystick input (digital only)
	private boolean joystickMoveLeft = false;
	private boolean joystickMoveRight = false;
	// Track UI bomb hold transitions to throw only on release
	private boolean uiBombWasCharging = false;

	// Bomb charging system
	private boolean isChargingBomb = false;
	private float bombCharge01 = 0f; // 0..1 progress
	private static final float BOMB_CHARGE_TIME = 0.8f; // seconds to full charge
	private static final float BOMB_MIN_SPEED = 100f;  // px/s - lực ném nhẹ khi bấm 1 nhịp
	private static final float BOMB_MAX_SPEED = 900f;  // px/s
	private static final float BOMB_THROW_ANGLE_DEG = 35f; // upward throw angle
	private static TextureRegion[] chargeBarFrames; // 11 frames (1..11)
	private static boolean chargeBarLoaded = false;
	private static final float CHARGE_BAR_WIDTH = 96f;
	private static final float CHARGE_BAR_HEIGHT = 22f;
	private static final float CHARGE_BAR_OFFSET_Y = 72f;

	// Explosion skill system (Q key)
	private float explosionCooldown = 0f;
	private static final float EXPLOSION_COOLDOWN_TIME = 3f; // 3 second cooldown
	private boolean isExploding = false;
	private float explosionTimer = 0f;
	private static final float EXPLOSION_DURATION = 0.3f; // explosion effect duration (faster)
	private static final float EXPLOSION_RADIUS = 250f; // radius of explosion effect (increased)
	private Vector2 explosionCenter = new Vector2(); // Fixed explosion center position

	// Health bar rendering
	private static Texture healthBarBackground;
	private static Texture healthBarForeground;
	private static boolean healthBarTexturesInitialized = false;

	public Player(float x, float y, TileMap tileMap) {
		position = new Vector2(x, y);
		velocity = new Vector2(0, 0);
		bounds = new Rectangle(x, y, 64, 64);
		bombs = new ArrayList<>();
		damagedBombs = new HashSet<>();
		this.tileMap = tileMap;
		if (tileMap != null && tileMap.getBox2DWorld() != null) {
			playerBody = tileMap.getBox2DWorld().createPlayerBody(x, y, bounds.width, bounds.height);
		}
		animationManager = new AnimationManager();
		ensureChargeBarFramesLoaded();
	}

	public void update(float deltaTime) {
		handleInput();
		updateMovement(deltaTime);
		updateAnimation(deltaTime);
		updateBounds();
		updateBombs(deltaTime);
	}

	private void handleInput() {
		if (currentState == PlayerState.DEAD) return;
		// Use joystick input if available, otherwise fall back to keyboard
		moveLeft = Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT) || joystickMoveLeft;
		moveRight = Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT) || joystickMoveRight;
		// Bomb charge (keyboard SPACE hold)
		boolean spaceHeld = Gdx.input.isKeyPressed(Input.Keys.SPACE);
		if (spaceHeld && !isChargingBomb && bombCooldown <= 0f) {
			isChargingBomb = true;
			bombCharge01 = 0f;
		}
		// Only let keyboard release throw if charge wasn't initiated/held by UI
		if (!spaceHeld && isChargingBomb && !touchBombPressed && !uiBombWasCharging) {
			// release to throw
			throwChargedBomb();
			isChargingBomb = false;
		}
		// Mobile: hold UI bomb button to charge like SPACE, throw on release
		if (touchBombPressed) {
			if (!isChargingBomb && bombCooldown <= 0f) {
				isChargingBomb = true;
				uiBombWasCharging = true;
				bombCharge01 = 0f;
			}
		} else if (!touchBombPressed && uiBombWasCharging && isChargingBomb) {
			// Release UI button after a charge -> throw once
			throwChargedBomb();
			isChargingBomb = false;
			uiBombWasCharging = false;
		}
		if (Gdx.input.isKeyJustPressed(Input.Keys.W) || Gdx.input.isKeyJustPressed(Input.Keys.UP) || touchJumpPressed) jumpPressed = true;

		// Explosion skill (Q key)
		if (Gdx.input.isKeyJustPressed(Input.Keys.Q) && explosionCooldown <= 0f) {
			triggerExplosionSkill();
		}

		// Reset one-shot touch presses
		touchJumpPressed = false;
	}

	private void updateMovement(float deltaTime) {
		if (currentState == PlayerState.DEAD) return;
		// countdown knockback lock
		if (knockbackLockSeconds > 0f) {
			knockbackLockSeconds = Math.max(0f, knockbackLockSeconds - deltaTime);
		}
		float xVel = moveLeft ? -speed : moveRight ? speed : 0f;
		if (xVel < 0) facingRight = false; else if (xVel > 0) facingRight = true;
		if (tileMap != null && tileMap.getBox2DWorld() != null) {
			if (jumpPressed && isOnGround && canJump) {
				// Reset vertical velocity before jump to prevent stacking higher jumps
				Vector2 currVelReset = tileMap.getBox2DWorld().getPlayerVelocity();
				tileMap.getBox2DWorld().setPlayerVelocity(currVelReset.x, 0f);
				tileMap.getBox2DWorld().applyPlayerImpulse(0, jumpForce);
				isOnGround = false;
				jumpPressed = false;
				canJump = false;
			}
			Vector2 currVel = tileMap.getBox2DWorld().getPlayerVelocity();
			// During knockback lock, don't override X velocity from physics impulse
			if (knockbackLockSeconds <= 0f) {
				tileMap.getBox2DWorld().setPlayerVelocity(xVel, currVel.y);
			}
			Vector2 boxPos = tileMap.getBox2DWorld().getPlayerPosition();
			Vector2 boxVel = tileMap.getBox2DWorld().getPlayerVelocity();
			position.set(boxPos.x - bounds.width / 2f, boxPos.y - bounds.height / 2f);
			velocity.set(boxVel);
			bounds.x = position.x;
			bounds.y = position.y;
			boolean wasGround = isOnGround;
			isOnGround = tileMap.getBox2DWorld().isPlayerOnGround();
			if (isOnGround && !wasGround) {
				canJump = true;
			}

			// Kill zone: if player falls below the map, trigger death -> disappeared
			float killY = -tileMap.getTileSize() * 2f;
			if (position.y < killY && currentState != PlayerState.DEAD && currentState != PlayerState.DISAPPEARED) {
				health = 0;
				currentState = PlayerState.DEAD;
				stateTime = 0f;
			}
		} else {
			position.x += xVel * deltaTime;
		}
		if (position.x < 0) position.x = 0;
		if (position.x > Gdx.graphics.getWidth() - bounds.width) position.x = Gdx.graphics.getWidth() - bounds.width;
	}

	public void syncFromPhysics() {
		if (tileMap == null || tileMap.getBox2DWorld() == null) return;
		Vector2 boxPos = tileMap.getBox2DWorld().getPlayerPosition();
		Vector2 boxVel = tileMap.getBox2DWorld().getPlayerVelocity();
		position.set(boxPos.x - bounds.width / 2f, boxPos.y - bounds.height / 2f);
		velocity.set(boxVel);
		bounds.x = position.x;
		bounds.y = position.y;
		boolean wasGround = isOnGround;
		isOnGround = tileMap.getBox2DWorld().isPlayerOnGround();
		if (isOnGround && !wasGround) { canJump = true; }
	}

	private void updateAnimation(float deltaTime) {
		stateTime += deltaTime;
		if (currentState == PlayerState.DEAD) {
			deadTimer += deltaTime;
			if (deadTimer >= 1.0f) { currentState = PlayerState.DISAPPEARED; deadTimer = 0f; }
		} else if (currentState == PlayerState.DISAPPEARED) {
			// stay disappeared
		} else if (currentState == PlayerState.HIT) {
			if (stateTime >= 0.9f) {
				if (!isOnGround) currentState = velocity.y > 0 ? PlayerState.JUMP : PlayerState.FALL;
				else currentState = Math.abs(velocity.x) > 0.1f ? PlayerState.RUN : PlayerState.IDLE;
				stateTime = 0f;
			}
		} else {
			if (!isOnGround) currentState = velocity.y > 0 ? PlayerState.JUMP : PlayerState.FALL;
			else currentState = Math.abs(velocity.x) > 0.1f ? PlayerState.RUN : PlayerState.IDLE;
		}
		animationManager.update(deltaTime, currentState);
	}

	private void updateBombs(float deltaTime) {
		if (bombCooldown > 0) bombCooldown -= deltaTime;

		// Update explosion skill cooldown
		if (explosionCooldown > 0) explosionCooldown -= deltaTime;

		// Update explosion effect
		if (isExploding) {
			explosionTimer += deltaTime;
			if (explosionTimer >= EXPLOSION_DURATION) {
				isExploding = false;
				explosionTimer = 0f;
			}
		}

		// Update charging progress
		if (isChargingBomb) {
			bombCharge01 += deltaTime / BOMB_CHARGE_TIME;
			if (bombCharge01 > 1f) bombCharge01 = 1f;
		}
		// Quick tap (mobile) minimal throw if not charging
		if (placeBombPressed && bombCooldown <= 0 && !isChargingBomb) {
			bombCharge01 = 0.05f; // Giảm charge để lực ném nhẹ hơn
			throwChargedBomb();
			placeBombPressed = false;
		}
		Iterator<Bomb> iterator = bombs.iterator();
		boolean tookExplosionDamageThisFrame = false;
		while (iterator.hasNext()) {
			Bomb bomb = iterator.next();
			bomb.update(deltaTime);
			// Chain reaction: if a bomb is exploding, trigger nearby ON bombs immediately
			if (bomb.getCurrentState() == Bomb.BombState.EXPLODING) {
				float bx = bomb.getPosition().x + 24f;
				float by = bomb.getPosition().y + 24f;
				float chainRadius = bomb.getExplosionRadius();
				for (Bomb other : bombs) {
					if (other == bomb) continue;
					if (other.getCurrentState() == Bomb.BombState.ON) {
						float ox = other.getPosition().x + 24f;
						float oy = other.getPosition().y + 24f;
						float dx = ox - bx;
						float dy = oy - by;
						float dist2 = dx*dx + dy*dy;
						float r = chainRadius;
						if (dist2 <= r * r) {
							other.triggerImmediateExplosion();
						}
					}
				}
			}
			if (bomb.getCurrentState() == Bomb.BombState.EXPLODING && bomb.canDamage(this) && bomb.isInExplosionRange(position, bounds.width, bounds.height)) {
				if (!damagedBombs.contains(bomb)) {
					// Only apply once per frame even if multiple bombs are in range
					if (!tookExplosionDamageThisFrame) { takeDamage(20); tookExplosionDamageThisFrame = true; }
					damagedBombs.add(bomb);
				}
			}
			if (bomb.isExploded()) { damagedBombs.remove(bomb); iterator.remove(); }
		}
	}

	private void placeBomb() {
		float centerX;
		float centerY;
		float velX = 0f, velY = 0f;
		if (tileMap != null && tileMap.getBox2DWorld() != null) {
			Vector2 cen = tileMap.getBox2DWorld().getPlayerPosition(); // Box2D center (pixels)
			Vector2 v = tileMap.getBox2DWorld().getPlayerVelocity();
			centerX = cen.x; centerY = cen.y; velX = v.x; velY = v.y;
		} else {
			centerX = position.x + bounds.width / 2f;
			centerY = position.y + bounds.height / 2f;
		}
		float bombX = centerX - 24f; // Bomb is 48x48 so offset by half
		float bombY = centerY - bounds.height / 2f - 20f; // slightly lower than feet level
		Bomb bomb = new Bomb(bombX, bombY, this, tileMap != null ? tileMap.getBox2DWorld() : null, velX, velY);
		// Explosion timer scales with charge: 3s (no charge) -> 1s (full charge)
		float explosionSeconds = 3.0f - 2.0f * Math.max(0f, Math.min(1f, bombCharge01));
		bomb.setExplosionTimer(explosionSeconds);
		bombs.add(bomb);
	}

	private void updateBounds() { bounds.x = position.x; bounds.y = position.y; }

	public void render(SpriteBatch batch) {
		if (currentState == PlayerState.DISAPPEARED) { for (Bomb bomb : bombs) bomb.render(batch); return; }

		// Initialize health bar textures if needed
		initializeHealthBarTextures();

		// Render health bar above player (always visible)
		float healthBarWidth = 48f;
		float healthBarHeight = 6f;
		float healthBarX = position.x + (bounds.width - healthBarWidth) / 2f;
		float healthBarY = position.y + bounds.height + 2f; // 2 pixels above player

		// Draw background (red)
		batch.draw(healthBarBackground, healthBarX, healthBarY, healthBarWidth, healthBarHeight);

		// Draw foreground (green) based on health percentage
		float healthPercentage = (float) health / maxHealth;
		float currentWidth = healthBarWidth * healthPercentage;
		batch.draw(healthBarForeground, healthBarX, healthBarY, currentWidth, healthBarHeight);

		// Render player sprite
		TextureRegion frame = animationManager.getCurrentFrame();
		if (frame != null) {
			batch.draw(frame, facingRight ? position.x : position.x + bounds.width, position.y, facingRight ? bounds.width : -bounds.width, bounds.height);
		}

		// Draw charging bar above the health bar
		if (isChargingBomb && chargeBarFrames != null) {
			int level = Math.max(1, Math.min(11, (int)Math.ceil(bombCharge01 * 10f) + 1)); // 1..11
			TextureRegion bar = chargeBarFrames[level - 1];
			float barX = position.x + (bounds.width - CHARGE_BAR_WIDTH) / 2f;
			float barY = position.y + CHARGE_BAR_OFFSET_Y;
			batch.draw(bar, barX, barY, CHARGE_BAR_WIDTH, CHARGE_BAR_HEIGHT);
		}

		// Draw explosion effect
		if (isExploding) {
			drawExplosionEffect(batch);
		}

		for (Bomb bomb : bombs) bomb.render(batch);
	}

	private void throwChargedBomb() {
		float power = Math.max(0f, Math.min(1f, bombCharge01));
		float speed = BOMB_MIN_SPEED + (BOMB_MAX_SPEED - BOMB_MIN_SPEED) * power;
		float angleRad = (float)Math.toRadians(BOMB_THROW_ANGLE_DEG);
		float dir = facingRight ? 1f : -1f;
		float velX = (float)(Math.cos(angleRad) * speed) * dir;
		float velY = (float)(Math.sin(angleRad) * speed);

		float centerX;
		float centerY;
		if (tileMap != null && tileMap.getBox2DWorld() != null) {
			Vector2 cen = tileMap.getBox2DWorld().getPlayerPosition(); // pixel center
			centerX = cen.x; centerY = cen.y;
		} else {
			centerX = position.x + bounds.width / 2f;
			centerY = position.y + bounds.height / 2f;
		}
		float handOffsetX = (bounds.width * 0.35f) * dir;
		float handOffsetY = bounds.height * 0.10f;
		float bombX = centerX - 24f + handOffsetX; // bomb is 48x48
		float bombY = centerY - 24f + handOffsetY;

		Bomb bomb = new Bomb(bombX, bombY, this, tileMap != null ? tileMap.getBox2DWorld() : null, velX, velY);
		bombs.add(bomb);
		bombCooldown = BOMB_COOLDOWN_TIME;
		bombCharge01 = 0f;
	}

	public void triggerExplosionSkill() {
		if (explosionCooldown > 0f) return;

		isExploding = true;
		explosionTimer = 0f;
		explosionCooldown = EXPLOSION_COOLDOWN_TIME;

		// Play stun sound effect
		AudioManager audioManager = AudioManager.getInstance();
		if (audioManager != null) {
			audioManager.playStunSound();
		}

		// Save fixed explosion center position (doesn't move with player)
		// Use physics body position if available, otherwise use player position
		if (tileMap != null && tileMap.getBox2DWorld() != null) {
			Vector2 physicsPos = tileMap.getBox2DWorld().getPlayerPosition();
			explosionCenter.set(physicsPos.x, physicsPos.y);
		} else {
			float playerCenterX = position.x + bounds.width / 2f;
			float playerCenterY = position.y + bounds.height / 2f;
			explosionCenter.set(playerCenterX, playerCenterY);
		}

		// Debug: Print explosion triggered
		com.badlogic.gdx.Gdx.app.log("ExplosionSkill", "Player position: " + position.x + ", " + position.y);
		com.badlogic.gdx.Gdx.app.log("ExplosionSkill", "Explosion triggered at: " + explosionCenter.x + ", " + explosionCenter.y);

		// Apply stun effect to nearby enemies (this will be handled by GameScreen)
		// We'll add a method to get explosion data for GameScreen to use
	}

	private void ensureChargeBarFramesLoaded() {
		if (chargeBarLoaded) return;
		try {
			chargeBarFrames = new TextureRegion[11];
			for (int i = 0; i < 11; i++) {
				String path = "Pirate Bomb/Sprites/7-Objects/3-Bomb Bar/1-Charging Bar/" + (i + 1) + ".png";
				Texture tex = new Texture(Gdx.files.internal(path));
				chargeBarFrames[i] = new TextureRegion(tex);
			}
			chargeBarLoaded = true;
		} catch (Exception e) {
			chargeBarFrames = null;
			chargeBarLoaded = true;
		}
	}

	public void takeDamage(int damage) {
		int old = health; health = Math.max(0, health - damage);
		if (health <= 0) { currentState = PlayerState.DEAD; stateTime = 0f; }
		else if (old > health) {
			currentState = PlayerState.HIT; stateTime = 0f;
			// Short lock so explosion impulse is visible
			knockbackLockSeconds = 0.35f;
		}
	}

	// Apply a directional knockback impulse away from a given world-space point (pixels)
	public void knockbackFrom(float fromX, float fromY, float impulsePixels) {
		if (tileMap == null || tileMap.getBox2DWorld() == null) return;
		// Player center
		float pcx = position.x + bounds.width * 0.5f;
		float pcy = position.y + bounds.height * 0.5f;
		float dx = pcx - fromX;
		float dy = pcy - fromY;
		// Fixed 45-degree knockback (light): choose horizontal sign from attacker->player
		int sx = (dx >= 0f) ? 1 : -1;
		float angle = (float)Math.toRadians(45.0);
		float cos = (float)Math.cos(angle);
		float sin = (float)Math.sin(angle);
		float ix = sx * cos * impulsePixels;
		float iy = sin * impulsePixels;
		tileMap.getBox2DWorld().applyPlayerImpulse(ix, iy);
		// Lock inputs briefly to showcase knockback
		knockbackLockSeconds = Math.max(knockbackLockSeconds, 0.2f);
	}

	public void heal(int amount) { health = Math.min(maxHealth, health + amount); }
	public void addBomb() { bombCount = Math.min(maxBombCount, bombCount + 1); }
	public void refillBombs() { bombCount = maxBombCount; }
	public void resetPlayer() { health = maxHealth; currentState = PlayerState.IDLE; stateTime = 0f; deadTimer = 0f; bombs.clear(); damagedBombs.clear(); setPosition(400, 100); }

	public Vector2 getPosition() { return position; }
	public Vector2 getVelocity() { return velocity; }
	public Rectangle getBounds() { return bounds; }
	public int getHealth() { return health; }
	public int getMaxHealth() { return maxHealth; }

	private static void initializeHealthBarTextures() {
		if (healthBarTexturesInitialized) return;

		// Create background texture (red)
		Pixmap bgPixmap = new Pixmap(48, 6, Pixmap.Format.RGBA8888);
		bgPixmap.setColor(Color.RED);
		bgPixmap.fill();
		healthBarBackground = new Texture(bgPixmap);
		bgPixmap.dispose();

		// Create foreground texture (green)
		Pixmap fgPixmap = new Pixmap(48, 6, Pixmap.Format.RGBA8888);
		fgPixmap.setColor(Color.GREEN);
		fgPixmap.fill();
		healthBarForeground = new Texture(fgPixmap);
		fgPixmap.dispose();

		healthBarTexturesInitialized = true;
	}
	public PlayerState getCurrentState() { return currentState; }
	public boolean isFacingRight() { return facingRight; }
	public int getBombCount() { return bombCount; }
	public int getMaxBombCount() { return maxBombCount; }
	public float getBombCooldown() { return bombCooldown; }
	public ArrayList<Bomb> getBombs() { return bombs; }
	public void setPosition(float x, float y) { position.set(x, y); updateBounds(); }
	public void setSpeed(float speed) { this.speed = speed; }
	public void setJumpForce(float jumpForce) { this.jumpForce = jumpForce; }

	public void pressTouchJump() { this.touchJumpPressed = true; }
	public void pressTouchBomb() { this.touchBombPressed = true; }
	public void releaseTouchBomb() { this.touchBombPressed = false; }

	// Getter for bomb cooldown status
	public boolean isBombReady() { return bombCooldown <= 0f; }

	// Simple joystick input methods
	public void setJoystickInput(boolean left, boolean right) {
		this.joystickMoveLeft = left;
		this.joystickMoveRight = right;
	}

	// Explosion skill getters
	public boolean isExploding() { return isExploding; }
	public float getExplosionCooldown() { return explosionCooldown; }
	public float getExplosionRadius() { return EXPLOSION_RADIUS; }
	public Vector2 getExplosionCenter() {
		return new Vector2(explosionCenter);
	}

    private void drawExplosionEffect(SpriteBatch batch) {
        float progress = explosionTimer / EXPLOSION_DURATION; // 0..1
        float alpha = 1f - progress;
        float radius = Math.max(8f, EXPLOSION_RADIUS * progress);

        // Lazy-load explosion sprite (skill2.png)
        if (explosionSprite == null) {
            try {
                explosionSprite = new Texture(Gdx.files.internal("add/skill2.png"));
            } catch (Exception e) {
                // Fallback: draw nothing if missing
                return;
            }
        }

        // Compute draw rect centered at explosionCenter
        float drawSize = radius * 2f;
        float drawX = explosionCenter.x - radius;
        float drawY = explosionCenter.y - radius;

        // Apply alpha tint (white)
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(explosionSprite, drawX, drawY, drawSize, drawSize);
        batch.setColor(1f, 1f, 1f, 1f);
    }

    // Cached explosion texture
    private static Texture explosionSprite = null;

	public enum PlayerState { IDLE, RUN, JUMP, FALL, HIT, DEAD, DISAPPEARED, DOOR_IN, DOOR_OUT }
}
