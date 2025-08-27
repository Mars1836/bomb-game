package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import java.util.*;

public class Player {
	private Vector2 position;
	private Vector2 velocity;
	private float speed = 300f;
	private float jumpForce = 300f;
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
	private static final float BOMB_COOLDOWN_TIME = 2.0f;
	private ArrayList<Bomb> bombs;
	private Set<Bomb> damagedBombs;
	private boolean placeBombPressed = false;

	private boolean moveLeft = false;
	private boolean moveRight = false;
	private boolean jumpPressed = false;
	private boolean canJump = true;

	private boolean touchMoveLeft = false;
	private boolean touchMoveRight = false;
	private boolean touchJumpPressed = false;
	private boolean touchBombPressed = false;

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
		moveLeft = Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT) || touchMoveLeft;
		moveRight = Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT) || touchMoveRight;
		if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE) || touchBombPressed) placeBombPressed = true;
		if (Gdx.input.isKeyJustPressed(Input.Keys.W) || Gdx.input.isKeyJustPressed(Input.Keys.UP) || touchJumpPressed) jumpPressed = true;
		// Reset one-shot touch presses
		touchJumpPressed = false;
		touchBombPressed = false;
	}

	private void updateMovement(float deltaTime) {
		if (currentState == PlayerState.DEAD) return;
		float xVel = moveLeft ? -speed : moveRight ? speed : 0f;
		if (xVel < 0) facingRight = false; else if (xVel > 0) facingRight = true;
		if (tileMap != null && tileMap.getBox2DWorld() != null) {
			if (jumpPressed && isOnGround && canJump) {
				tileMap.getBox2DWorld().applyPlayerImpulse(0, jumpForce);
				isOnGround = false;
				jumpPressed = false;
				canJump = false;
			}
			Vector2 currVel = tileMap.getBox2DWorld().getPlayerVelocity();
			tileMap.getBox2DWorld().setPlayerVelocity(xVel, currVel.y);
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
		if (placeBombPressed && bombCooldown <= 0) { placeBomb(); bombCooldown = BOMB_COOLDOWN_TIME; placeBombPressed = false; }
		Iterator<Bomb> iterator = bombs.iterator();
		while (iterator.hasNext()) {
			Bomb bomb = iterator.next();
			bomb.update(deltaTime);
			if (bomb.getCurrentState() == Bomb.BombState.EXPLODING && bomb.canDamage(this) && bomb.isInExplosionRange(position, bounds.width, bounds.height)) {
				if (!damagedBombs.contains(bomb)) { takeDamage(20); damagedBombs.add(bomb); }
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
		bombs.add(bomb);
	}

	private void updateBounds() { bounds.x = position.x; bounds.y = position.y; }

	public void render(SpriteBatch batch) {
		if (currentState == PlayerState.DISAPPEARED) { for (Bomb bomb : bombs) bomb.render(batch); return; }
		TextureRegion frame = animationManager.getCurrentFrame();
		if (frame != null) {
			batch.draw(frame, facingRight ? position.x : position.x + bounds.width, position.y, facingRight ? bounds.width : -bounds.width, bounds.height);
		}
		for (Bomb bomb : bombs) bomb.render(batch);
	}

	public void takeDamage(int damage) {
		int old = health; health = Math.max(0, health - damage);
		if (health <= 0) { currentState = PlayerState.DEAD; stateTime = 0f; }
		else if (old > health) { currentState = PlayerState.HIT; stateTime = 0f; }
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
	public PlayerState getCurrentState() { return currentState; }
	public boolean isFacingRight() { return facingRight; }
	public int getBombCount() { return bombCount; }
	public int getMaxBombCount() { return maxBombCount; }
	public float getBombCooldown() { return bombCooldown; }
	public ArrayList<Bomb> getBombs() { return bombs; }
	public void setPosition(float x, float y) { position.set(x, y); updateBounds(); }
	public void setSpeed(float speed) { this.speed = speed; }
	public void setJumpForce(float jumpForce) { this.jumpForce = jumpForce; }

	public void setTouchMoveLeft(boolean down) { this.touchMoveLeft = down; }
	public void setTouchMoveRight(boolean down) { this.touchMoveRight = down; }
	public void pressTouchJump() { this.touchJumpPressed = true; }
	public void pressTouchBomb() { this.touchBombPressed = true; }

	public enum PlayerState { IDLE, RUN, JUMP, FALL, HIT, DEAD, DISAPPEARED, DOOR_IN, DOOR_OUT }
}
