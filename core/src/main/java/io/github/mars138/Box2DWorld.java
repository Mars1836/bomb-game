package io.github.mars138;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import java.util.ArrayList;
import java.util.List;

public class Box2DWorld implements Disposable {
	private World world;
	private List<Body> tileBodies;
	private List<Body> dynamicBodies; // Track all dynamic bodies for explosion effects
	private Body playerBody;
	private int groundContacts = 0;

	// Collision filtering categories
	private static final short CATEGORY_TILE = 0x0001;
	private static final short CATEGORY_PLAYER = 0x0002;
	private static final short CATEGORY_ENEMY = 0x0004;
	private static final short CATEGORY_FOOT = 0x0008;
	private static final short CATEGORY_BOMB = 0x0010;
	private static final short CATEGORY_DYNAMIC = 0x0020;

	private static final boolean DEBUG_PHYSICS = false;

	// Box2D uses meters, so we need to convert from pixels
	private static final float PIXELS_PER_METER = 64f; // 64 pixels = 1 meter

	public Box2DWorld() {
		world = new World(new Vector2(0, -9.8f), true);
		tileBodies = new ArrayList<>();
		dynamicBodies = new ArrayList<>();
				world.setContactListener(new ContactListener() {
			@Override public void beginContact(Contact contact) { handleContactDelta(contact, +1); }
			@Override public void endContact(Contact contact) { handleContactDelta(contact, -1); }
			@Override public void preSolve(Contact contact, Manifold oldManifold) {
				if (DEBUG_PHYSICS) {
					try {
						WorldManifold wmDBG = contact.getWorldManifold();
						Vector2 nDBG = wmDBG.getNormal();
						int pts = wmDBG.getNumberOfContactPoints();
						System.out.println("preSolve: normal=(" + nDBG.x + "," + nDBG.y + ") points=" + pts);
					} catch (Exception ignore) {}
				}
				Fixture a = contact.getFixtureA();
				Fixture b = contact.getFixtureB();
				if (a == null || b == null) return;
				// Bỏ qua nếu liên quan đến FOOT: để handleContactDelta quản lý chạm đất
				if ("FOOT".equals(a.getUserData()) || "FOOT".equals(b.getUserData())) return;
				if (playerBody == null) return;
				Body bodyA = a.getBody();
				Body bodyB = b.getBody();
				boolean involvesPlayer = (bodyA == playerBody) || (bodyB == playerBody);
				if (!involvesPlayer) return;
				Body other = (bodyA == playerBody) ? bodyB : bodyA;
				if (other.getType() != BodyDef.BodyType.StaticBody) return;
				WorldManifold wm = contact.getWorldManifold();
				Vector2 n = wm.getNormal();
				// Hướng pháp tuyến vào phía player
				if (bodyB == playerBody) n.scl(-1f);
				// Để Box2D tự xử lý tất cả va chạm - không can thiệp
			}
			@Override public void postSolve(Contact contact, ContactImpulse impulse) { }
		});
	}

		public void createTileBodies(int[][] mapData, int tileSize) {
		// createTileBodies called
		for (Body body : tileBodies) {
			world.destroyBody(body);
		}
		tileBodies.clear();

		// Count solid tiles for debugging
		int solidCount = 0;
		for (int y = 0; y < mapData.length; y++) {
			for (int x = 0; x < mapData[y].length; x++) {
				if (mapData[y][x] == 1) solidCount++;
			}
		}
		// solid tiles count

		// Merge contiguous solid tiles horizontally per row to avoid internal seams
		for (int y = 0; y < mapData.length; y++) {
			int x = 0;
			while (x < mapData[y].length) {
				if (mapData[y][x] == 1) {
					int startX = x;
					while (x < mapData[y].length && mapData[y][x] == 1) {
						x++;
					}
					int endXExclusive = x; // first non-solid index
					createTileRunBody(startX, endXExclusive, y, tileSize, mapData.length);
				} else {
					x++;
				}
			}
		}
	}

	public void createDecorativeObjects(TileMap tileMap) { /* removed: keep TMX render only */ }

	private void createTileBody(int tileX, int tileY, int tileSize, int mapHeight) {
		float worldX = (tileX * tileSize + tileSize / 2f) / PIXELS_PER_METER;
		float worldY = ((mapHeight - 1 - tileY) * tileSize + tileSize / 2f) / PIXELS_PER_METER;

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.StaticBody;
		bodyDef.position.set(worldX, worldY);

		Body body = world.createBody(bodyDef);

		PolygonShape tileShape = new PolygonShape();
		float halfWidth = (tileSize / 2f - 1f) / PIXELS_PER_METER; // Giảm 1px để tránh va chạm sát
		float halfHeight = (tileSize / 2f - 1f) / PIXELS_PER_METER; // Giảm 1px để tránh va chạm sát
		tileShape.setAsBox(halfWidth, halfHeight);

		FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = tileShape;
		fixtureDef.friction = 5.0f; // extremely high ground friction so objects grip and stop sliding
		fixtureDef.restitution = 0.0f; // No bounce for ground tiles to avoid jump stacking
		filterSet(fixtureDef.filter, CATEGORY_TILE, (short)(CATEGORY_PLAYER | CATEGORY_ENEMY | CATEGORY_FOOT | CATEGORY_BOMB | CATEGORY_DYNAMIC));
		// Tile collision: categoryBits=1, maskBits=63 (ALL categories)
		body.createFixture(fixtureDef);
		tileShape.dispose();
		tileBodies.add(body);
	}

		private void createTileRunBody(int startTileX, int endTileXExclusive, int tileY, int tileSize, int mapHeight) {
		int tilesWide = endTileXExclusive - startTileX;
		float widthPixels = tilesWide * tileSize;
		float heightPixels = tileSize;

		float centerX = (startTileX * tileSize + widthPixels / 2f) / PIXELS_PER_METER;
		float centerY = ((mapHeight - 1 - tileY) * tileSize + heightPixels / 2f) / PIXELS_PER_METER;

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.StaticBody;
		bodyDef.position.set(centerX, centerY);
		Body body = world.createBody(bodyDef);

		PolygonShape shape = new PolygonShape();
		shape.setAsBox((widthPixels / 2f - 1f) / PIXELS_PER_METER, (heightPixels / 2f - 1f) / PIXELS_PER_METER);

				FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = shape;
		fixtureDef.friction = 5.0f; // extremely high ground friction
		fixtureDef.restitution = 0.0f; // No bounce for ground tiles to avoid jump stacking
		filterSet(fixtureDef.filter, CATEGORY_TILE, (short)(CATEGORY_PLAYER | CATEGORY_ENEMY | CATEGORY_FOOT | CATEGORY_BOMB));

		body.createFixture(fixtureDef);
		shape.dispose();
		tileBodies.add(body);
	}

	public Body createPlayerBody(float pixelX, float pixelY, float width, float height) {
		float worldX = (pixelX + width / 2f) / PIXELS_PER_METER;
		float worldY = (pixelY + height / 2f) / PIXELS_PER_METER;

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.DynamicBody;
		bodyDef.position.set(worldX, worldY);
		bodyDef.fixedRotation = true;
		bodyDef.allowSleep = false;
		playerBody = world.createBody(bodyDef);

		PolygonShape playerShape = new PolygonShape();
		float halfWidth = (width * 0.35f) / PIXELS_PER_METER;   // Thu nhỏ hơn để tránh va chạm
		float halfHeight = (height * 0.45f) / PIXELS_PER_METER; // Thu nhỏ hơn để tránh va chạm
		playerShape.setAsBox(halfWidth, halfHeight);

		FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = playerShape;
		fixtureDef.friction = 0.0f;
		fixtureDef.restitution = 0.0f;
		fixtureDef.density = 1.0f;
		// Player collides with tiles only; overlaps with enemies/other players
		filterSet(fixtureDef.filter, CATEGORY_PLAYER, CATEGORY_TILE);
		playerBody.createFixture(fixtureDef);
		playerShape.dispose();

		// Foot sensor for reliable ground detection
		PolygonShape footShape = new PolygonShape();
		float footHalfWidth = halfWidth * 0.8f; // wider to catch ground near walls
		float footHalfHeight = (3f) / PIXELS_PER_METER; // 3px tall sensor
		// Lower the foot sensor by ~1.5px to ensure it catches ground near edges
		footShape.setAsBox(footHalfWidth, footHalfHeight, new Vector2(0, -halfHeight - (1.5f / PIXELS_PER_METER)), 0);
		FixtureDef footFixtureDef = new FixtureDef();
		footFixtureDef.shape = footShape;
		footFixtureDef.isSensor = true;
		filterSet(footFixtureDef.filter, CATEGORY_FOOT, CATEGORY_TILE);
		Fixture foot = playerBody.createFixture(footFixtureDef);
		foot.setUserData("FOOT");
		footShape.dispose();

		// Improve collision handling across tile seams
		playerBody.setBullet(false); // Tắt bullet mode để tránh giật

		playerBody.setLinearDamping(0.05f); // Giảm damping

		// Add to dynamic bodies list for explosion effects
		dynamicBodies.add(playerBody);

		return playerBody;
	}

	public Body createDynamicBody(float pixelX, float pixelY, float width, float height) {
		float worldX = (pixelX + width / 2f) / PIXELS_PER_METER;
		float worldY = (pixelY + height / 2f) / PIXELS_PER_METER;

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.DynamicBody;
		bodyDef.position.set(worldX, worldY);
		bodyDef.fixedRotation = true;
		bodyDef.allowSleep = false;
		Body body = world.createBody(bodyDef);

		PolygonShape shape = new PolygonShape();
		float halfWidth = (width * 0.45f) / PIXELS_PER_METER;
		float halfHeight = (height * 0.48f) / PIXELS_PER_METER;
		shape.setAsBox(halfWidth, halfHeight);

		FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = shape;
		fixtureDef.friction = 0.0f;
		fixtureDef.restitution = 0.2f; // allow a bit of bounce for enemies
		fixtureDef.density = 1.0f;
		// Enemies collide with tiles only; overlap with player and other enemies
		filterSet(fixtureDef.filter, CATEGORY_ENEMY, CATEGORY_TILE);
		body.createFixture(fixtureDef);
		shape.dispose();

		body.setBullet(true);
		body.setLinearDamping(0f);

		// Add to dynamic bodies list for explosion effects
		dynamicBodies.add(body);

		return body;
	}

	public Body createBombBody(float pixelX, float pixelY, float sizePixels, float initialVelXPixelsPerSec, float initialVelYPixelsPerSec) {
		float worldX = (pixelX + sizePixels / 2f) / PIXELS_PER_METER;
		float worldY = (pixelY + sizePixels / 2f) / PIXELS_PER_METER;

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.DynamicBody;
		bodyDef.position.set(worldX, worldY);
		bodyDef.fixedRotation = false; // allow rotation to roll and bounce naturally
		Body body = world.createBody(bodyDef);

		// Use a circular shape for better bouncing behavior
		com.badlogic.gdx.physics.box2d.CircleShape shape = new com.badlogic.gdx.physics.box2d.CircleShape();
		shape.setRadius((sizePixels * 0.45f) / PIXELS_PER_METER);

		FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = shape;
		fixtureDef.friction = 100.0f; // Ma sát cực cao để bomb dừng lại nhanh
		fixtureDef.restitution = 0.4f; // Độ nảy vừa phải để nảy mượt
		fixtureDef.density = 1.5f; // Khối lượng vừa phải
		// Bombs collide only with tiles; can overlap actors
		filterSet(fixtureDef.filter, CATEGORY_BOMB, CATEGORY_TILE);
		body.createFixture(fixtureDef);
		shape.dispose();

		body.setLinearDamping(0.1f);   // Damping thấp để bomb nảy tự nhiên
		body.setAngularDamping(0.2f);   // Damping xoay thấp
		body.setBullet(true); // prevent tunneling on fast throws
		body.setLinearVelocity(initialVelXPixelsPerSec / PIXELS_PER_METER, initialVelYPixelsPerSec / PIXELS_PER_METER);

		// Add to dynamic bodies list for explosion effects
		dynamicBodies.add(body);

		return body;
	}

	private void filterSet(Filter filter, short categoryBits, short maskBits) {
		filter.categoryBits = categoryBits;
		filter.maskBits = maskBits;
	}

	public void update(float deltaTime) {
		world.step(deltaTime, 6, 2);
		if (DEBUG_PHYSICS && playerBody != null) {
			Vector2 v = playerBody.getLinearVelocity();
			// update debug
		}
	}

	public Vector2 getPlayerPosition() {
		if (playerBody != null) {
			Vector2 p = playerBody.getPosition();
			return new Vector2(p.x * PIXELS_PER_METER, p.y * PIXELS_PER_METER);
		}
		return new Vector2(0, 0);
	}

	public Vector2 getPlayerVelocity() {
		if (playerBody != null) {
			Vector2 v = playerBody.getLinearVelocity();
			return new Vector2(v.x * PIXELS_PER_METER, v.y * PIXELS_PER_METER);
		}
		return new Vector2(0, 0);
	}

	public boolean isPlayerOnGround() {
		return groundContacts > 0;
	}

	public void applyPlayerForce(float forceX, float forceY) {
		if (playerBody != null) {
			Vector2 force = new Vector2(forceX / PIXELS_PER_METER, forceY / PIXELS_PER_METER);
			playerBody.applyForce(force, playerBody.getWorldCenter(), true);
		}
	}

	public void setPlayerVelocity(float velocityX, float velocityY) {
		if (playerBody != null) {
			playerBody.setLinearVelocity(velocityX / PIXELS_PER_METER, velocityY / PIXELS_PER_METER);
			playerBody.setAwake(true);
		}
	}

	public void applyPlayerImpulse(float impulseX, float impulseY) {
		if (playerBody != null) {
			Vector2 impulse = new Vector2(impulseX / PIXELS_PER_METER, impulseY / PIXELS_PER_METER);
			playerBody.applyLinearImpulse(impulse, playerBody.getWorldCenter(), true);
		}
	}




	private void handleContactDelta(Contact contact, int delta) {
		Fixture a = contact.getFixtureA();
		Fixture b = contact.getFixtureB();
		if (a == null || b == null) return;
		boolean footInvolved = ("FOOT".equals(a.getUserData())) || ("FOOT".equals(b.getUserData()));
		if (!footInvolved) return;
		Fixture other = ("FOOT".equals(a.getUserData())) ? b : a;
		Body otherBody = other.getBody();
		if (otherBody != null && otherBody.getType() == BodyDef.BodyType.StaticBody) {
			WorldManifold wm = contact.getWorldManifold();
			Vector2 n = wm.getNormal();
			if (DEBUG_PHYSICS) System.out.println("FOOT contact delta=" + delta + " normal=(" + n.x + "," + n.y + ") before=" + groundContacts);
			groundContacts = Math.max(0, groundContacts + delta);
			if (DEBUG_PHYSICS) System.out.println("FOOT groundContacts now=" + groundContacts);
		}
	}

	public void setPlayerPosition(float pixelX, float pixelY) {
		if (playerBody != null) {
			playerBody.setTransform((pixelX + 32f) / PIXELS_PER_METER, (pixelY + 32f) / PIXELS_PER_METER, 0);
		}
	}

	public void applyExplosionForce(float explosionX, float explosionY, float explosionRadius, float explosionForce) {
		Vector2 explosionCenter = new Vector2(explosionX / PIXELS_PER_METER, explosionY / PIXELS_PER_METER);
		float explosionRadiusMeters = explosionRadius / PIXELS_PER_METER;
		System.out.println("Applying explosion force at (" + explosionX + "," + explosionY + ") radius=" + explosionRadius);

		// Apply force to all dynamic bodies in our tracked list
		for (Body body : dynamicBodies) {
			if (body.getType() == BodyDef.BodyType.DynamicBody) {
				Vector2 bodyPos = body.getPosition();
				Vector2 direction = new Vector2(bodyPos).sub(explosionCenter);
				float distance = direction.len();

				// Only apply force if within explosion radius
				if (distance > 0 && distance <= explosionRadiusMeters) {
					// Normalize direction and apply inverse square law for realistic explosion
					direction.nor();
					float forceMultiplier = 1f - (distance / explosionRadiusMeters); // Linear falloff
					forceMultiplier = forceMultiplier * forceMultiplier; // Square falloff for more realistic effect
					// Treat explosionForce as impulse in meter-units (N*s)
					Vector2 force = new Vector2(direction).scl(explosionForce * forceMultiplier);
					body.applyLinearImpulse(force, body.getWorldCenter(), true);

					// Add some upward force for more dramatic effect
					Vector2 upwardForce = new Vector2(0, explosionForce * forceMultiplier * 0.3f);
					body.applyLinearImpulse(upwardForce, body.getWorldCenter(), true);

					// Wake up the body if it was sleeping
					body.setAwake(true);

					System.out.println("Applied explosion force " + forceMultiplier + " to body at distance " + distance);
				}
			}
		}
	}

	public void removeDynamicBody(Body body) {
		dynamicBodies.remove(body);
	}

	@Override public void dispose() {
		if (world != null) world.dispose();
	}

	// Getters
	public World getWorld() { return world; }
	public Body getPlayerBody() { return playerBody; }
	public List<Body> getTileBodies() { return tileBodies; }
}
