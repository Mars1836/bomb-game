package io.github.mars138;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;

public class AttackAI implements BotAI {
	private static final float DETECTION_RANGE = 500f; // pixels - tăng để detect player từ xa hơn
	private static final float ATTACK_RANGE = 80f; // pixels
	private static final float ATTACK_COOLDOWN = 3.0f; // seconds - tăng lên 3s
	private static final float ATTACK_DURATION = 0.8f; // seconds
	private static final float ATTACK_DELAY = 1.0f; // seconds - delay trước khi tấn công

	private float attackTimer = 0f;
	private float attackCooldown = 0f;
	private float attackDelayTimer = 0f;
	private boolean isAttacking = false;
	private boolean isPreparingAttack = false;
	private Vector2 lastPlayerPos = new Vector2();
	private float debugTimer = 0f; // Timer for debug logs

	// Detection hysteresis: require 1s in range to acquire, 2s out of range to lose
	private boolean detected = false;
	private float detectAcquireTimer = 0f;
	private float detectLoseTimer = 0f;
	private static final float DETECT_ACQUIRE_TIME = 1.0f;
	private static final float DETECT_LOSE_TIME = 2.0f;

	@Override
	public boolean update(float delta, TileMap tileMap, Vector2 position, Rectangle bounds, Body body, boolean facingRight, float speed) {
		// Get player position from GameScreen (we'll need to pass this in)
		Vector2 playerPos = getPlayerPosition();
		if (playerPos == null) {
			// No player detected, stay idle
			// System.out.println("DEBUG: AttackAI - NO PLAYER POSITION!");
			if (body != null) {
				body.setLinearVelocity(0, body.getLinearVelocity().y);
			}
			return facingRight;
		}

		// Debug: Log player detection (commented out to reduce spam)
		// float debugDistance = position.dst(playerPos);
		// System.out.println("DEBUG: AttackAI - Bot at " + position.x + ", " + position.y + " | Player at " + playerPos.x + ", " + playerPos.y + " | Distance: " + debugDistance);

		// Precompute distance and same-level status for this frame
		float distance = position.dst(playerPos);
		float heightDifference = Math.abs(playerPos.y - position.y);
		boolean sameLevel = heightDifference <= Math.max(20f, bounds.height * 0.6f);

		// Update detection state with hysteresis (requires in-range AND same-level to acquire)
		boolean inDetectRange = distance <= DETECTION_RANGE;
		boolean canAcquire = inDetectRange && sameLevel;
		if (canAcquire) {
			// Reset lose timer; count up acquire time while eligible
			detectLoseTimer = 0f;
			if (!detected) {
				detectAcquireTimer += delta;
				if (detectAcquireTimer >= DETECT_ACQUIRE_TIME) {
					detected = true;
					detectAcquireTimer = 0f;
				}
			}
		} else {
			// Not eligible to acquire this frame
			detectAcquireTimer = 0f;
			if (detected) {
				// Count lose time when out of range or not same-level
				detectLoseTimer += delta;
				if (detectLoseTimer >= DETECT_LOSE_TIME) {
					detected = false;
					detectLoseTimer = 0f;
					// Stop any ongoing attack/prep when detection is lost
					isPreparingAttack = false;
					isAttacking = false;
					if (body != null) {
						body.setLinearVelocity(0, body.getLinearVelocity().y);
					}
				}
			}
		}

		// If not detected yet, ensure the bot does not drift/move
		if (!detected) {
			if (body != null) {
				body.setLinearVelocity(0, body.getLinearVelocity().y);
			}
		}

		// Update detection state with hysteresis (already computed below)

		// Face the player as early as possible so attack checks use latest orientation
		boolean shouldFaceRightEarly = playerPos.x > position.x;
		if (shouldFaceRightEarly != facingRight) {
			facingRight = shouldFaceRightEarly;
		}

		// Update timers
		if (attackCooldown > 0f) {
			attackCooldown -= delta;
		}
		debugTimer += delta;
		if (isPreparingAttack) {
			attackDelayTimer -= delta;
			if (attackDelayTimer <= 0f) {
				// Delay hết, bắt đầu đánh thực sự
				isPreparingAttack = false;
				isAttacking = true;
				attackTimer = ATTACK_DURATION;
			}
		}
		if (isAttacking) {
			attackTimer -= delta;
			// Abort attack early if player no longer valid target (behind/out of zone/not same level)
			boolean zoneWhileAttacking = isPlayerInAttackZone(playerPos, position, facingRight, bounds);
			float botCenterXWhile = position.x + bounds.width * 0.5f;
			boolean frontWhileAttacking = (facingRight && playerPos.x > botCenterXWhile) || (!facingRight && playerPos.x < botCenterXWhile);
			boolean closeEnoughWhileAttacking = position.dst(playerPos) <= ATTACK_RANGE;
			if (!sameLevel || !zoneWhileAttacking || !frontWhileAttacking || !closeEnoughWhileAttacking) {
				isAttacking = false;
				attackTimer = 0f;
				attackCooldown = Math.max(attackCooldown, 0.3f);
			}
			if (attackTimer <= 0f) {
				isAttacking = false;
				attackCooldown = ATTACK_COOLDOWN;
				// Attack finished
				// Bot có thể di chuyển bình thường ngay sau khi tung đòn xong
			}
		}

		// distance and sameLevel already computed above

		// facing already updated earlier above to avoid stale direction during attack checks


		// Nếu đang chuẩn bị tấn công, không thể hủy hoặc chuyển hướng
		if (isPreparingAttack) {
			// Cancel preparation if conditions are no longer valid
			boolean prepZone = isPlayerInAttackZone(playerPos, position, facingRight, bounds);
			float prepCenterX = position.x + bounds.width * 0.5f;
			boolean prepFront = (facingRight && playerPos.x > prepCenterX) || (!facingRight && playerPos.x < prepCenterX);
			boolean prepCloseEnough = position.dst(playerPos) <= ATTACK_RANGE;
			if (!detected || !sameLevel || !prepZone || !prepFront || !prepCloseEnough) {
				isPreparingAttack = false;
				attackDelayTimer = 0f;
				attackCooldown = Math.max(attackCooldown, 0.2f); // small cooldown to avoid spam
			} else {
				// Bot đứng yên trong lúc chuẩn bị
				if (body != null) {
					body.setLinearVelocity(0, body.getLinearVelocity().y);
				}
				return facingRight;
			}
		}

		// Attack logic - chỉ tấn công khi đã ở trong vùng attack zone VÀ đã quay mặt đúng hướng VÀ cùng độ cao
		boolean playerInAttackZone = isPlayerInAttackZone(playerPos, position, facingRight, bounds);
		// Use bot center for more reliable front/behind detection
		float botCenterX = position.x + bounds.width * 0.5f;
		boolean playerInFront = (facingRight && playerPos.x > botCenterX) || (!facingRight && playerPos.x < botCenterX);

			// Debug timer for potential future use
			if (debugTimer >= 1.0f) {
				debugTimer = 0f;
			}

		boolean closeEnoughToStart = distance <= ATTACK_RANGE;
		if (detected && playerInAttackZone && playerInFront && sameLevel && closeEnoughToStart && attackCooldown <= 0f && !isAttacking && !isPreparingAttack) {
			// Bot đã ở trong vùng attack zone và đã quay mặt đúng hướng, bắt đầu tấn công
			// Bot starting attack

			// Bot đứng yên 2s trước khi tung đòn
			isPreparingAttack = true;
			attackDelayTimer = ATTACK_DELAY; // Delay 2s trước khi tung đòn
			lastPlayerPos.set(playerPos);

			// Stop movement during preparation
			if (body != null) {
				body.setLinearVelocity(0, body.getLinearVelocity().y);
			}
			return facingRight;
		}

		// Movement logic (có thể di chuyển bình thường sau khi tung đòn xong)
		if (detected && !isAttacking && !isPreparingAttack) {
			// Bot sẽ di chuyển nếu player trong tầm detection VÀ cùng độ cao VÀ (chưa ở trong vùng attack zone HOẶC chưa quay mặt đúng hướng)
			if (distance <= DETECTION_RANGE && sameLevel && (!playerInAttackZone || !playerInFront)) {
				// Move towards player
				// Move in the direction of the player explicitly
				float desiredXVel = (playerPos.x > position.x ? speed : -speed);

				// Check for obstacles
				boolean movingRight = desiredXVel >= 0f;
				float probeX = position.x + (movingRight ? bounds.width + 2f : -2f);
				float feetY = position.y + 2f;
				boolean wallAhead = tileMap.isSolidAtPixel(probeX, feetY) || tileMap.isSolidAtPixel(probeX, feetY + bounds.height * 0.5f);

				// More lenient ground detection - check multiple points
				float groundProbeX = position.x + (movingRight ? bounds.width + 2f : -2f);
				float groundProbeY = position.y - 2f;
				boolean groundAhead = tileMap.isSolidAtPixel(groundProbeX, groundProbeY) ||
								  tileMap.isSolidAtPixel(groundProbeX + (movingRight ? 16f : -16f), groundProbeY) ||
								  tileMap.isSolidAtPixel(groundProbeX + (movingRight ? 32f : -32f), groundProbeY);

				// Debug: Log obstacle detection (commented out to reduce spam)
				// if (debugTimer >= 1.0f) {
				// 	System.out.println("DEBUG: Bot at " + position.x + ", " + position.y + " | WallAhead: " + wallAhead + " | GroundAhead: " + groundAhead + " | DesiredVel: " + desiredXVel);
				// 	debugTimer = 0f;
				// }

				// Only check for walls, not ground (temporary fix)
				if (wallAhead) {
					// Hit obstacle, stop
					desiredXVel = 0;
					// Debug: Log when blocked (commented out to reduce spam)
					// if (debugTimer >= 1.0f) {
					// 	System.out.println("DEBUG: Bot BLOCKED by wall - WallAhead: " + wallAhead);
					// 	debugTimer = 0f;
					// }
				}

				if (body != null) {
					body.setLinearVelocity(desiredXVel / 64f, body.getLinearVelocity().y);
					// Debug: Log movement (commented out to reduce spam)
					// if (debugTimer >= 1.0f) {
					// 	System.out.println("DEBUG: Bot at " + position.x + ", " + position.y + " | Distance: " + distance + " | Moving with velocity: " + (desiredXVel / 64f));
					// 	debugTimer = 0f;
					// }
				}
			} else {
				// Player too far, not same level, hoặc đã ở trong vùng attack zone, stay idle
				if (body != null) {
					body.setLinearVelocity(0, body.getLinearVelocity().y);
				}
					// Bot not moving - various reasons
			}
		}

		return facingRight;
	}

	// This will be set by the enemy when they have access to player position
	private Vector2 playerPosition = null;

	public void setPlayerPosition(Vector2 pos) {
		this.playerPosition = pos;
		// Debug: Log when player position is set (commented out to reduce spam)
		// if (pos != null) {
		// 	System.out.println("DEBUG: AttackAI setPlayerPosition called with " + pos.x + ", " + pos.y);
		// } else {
		// 	System.out.println("DEBUG: AttackAI setPlayerPosition called with NULL");
		// }
	}

	private Vector2 getPlayerPosition() {
		return playerPosition;
	}

	public boolean isAttacking() {
		return isAttacking;
	}

	public boolean isPreparingAttack() {
		return isPreparingAttack; // Đang trong giai đoạn chuẩn bị (0.5s đầu)
	}

	public boolean canDealDamage() {
		// Chỉ gây damage khi đang trong trạng thái tấn công thực sự VÀ player ở phía trước
		if (!isAttacking) return false;

		Vector2 playerPos = getPlayerPosition();
		if (playerPos == null) return false;

		// Cần position và facingRight từ enemy để check, nhưng chúng ta không có access ở đây
		// Sẽ được handle trong EnemyCucumber/EnemyBaldPirate
		return true;
	}

	// Method để check xem player có ở trong vùng attack phía trước bot không
	public boolean isPlayerInAttackZone(Vector2 playerPos, Vector2 botPos, boolean facingRight, Rectangle botBounds) {
		// Tính toán vùng attack phía trước bot - mở rộng hơn
		float attackZoneX, attackZoneY, attackZoneWidth, attackZoneHeight;

		if (facingRight) {
			// Bot nhìn phải - vùng attack ở bên phải
			attackZoneX = botPos.x + botBounds.width; // Bắt đầu từ cạnh phải của bot
			attackZoneY = botPos.y - 10f; // Mở rộng lên trên và dưới
			attackZoneWidth = 80f; // Tăng chiều rộng vùng attack
			attackZoneHeight = botBounds.height + 20f; // Tăng chiều cao
		} else {
			// Bot nhìn trái - vùng attack ở bên trái
			attackZoneX = botPos.x - 80f; // Tăng chiều rộng
			attackZoneY = botPos.y - 10f; // Mở rộng lên trên và dưới
			attackZoneWidth = 80f; // Chiều rộng vùng attack
			attackZoneHeight = botBounds.height + 20f; // Tăng chiều cao
		}

		// Check if player is in the attack zone
		boolean inZone = playerPos.x >= attackZoneX &&
			   playerPos.x <= attackZoneX + attackZoneWidth &&
			   playerPos.y >= attackZoneY &&
			   playerPos.y <= attackZoneY + attackZoneHeight;

		// Debug log để xem vùng attack (1 lần mỗi giây)
		// if (Math.abs(playerPos.x - botPos.x) < 100f) { // Chỉ log khi player gần bot
		// 	System.out.println("DEBUG: Attack zone check - Bot at " + botPos.x + ", " + botPos.y +
		// 					   " | Player at " + playerPos.x + ", " + playerPos.y +
		// 					   " | Facing: " + (facingRight ? "RIGHT" : "LEFT") +
		// 					   " | Attack zone: " + attackZoneX + ", " + attackZoneY +
		// 					   " size: " + attackZoneWidth + "x" + attackZoneHeight +
		// 					   " | InZone: " + inZone);
		// }

		return inZone;
	}

	public float getAttackProgress() {
		if (isAttacking) {
			return 1f - (attackTimer / ATTACK_DURATION);
		}
		return 0f;
	}
}
