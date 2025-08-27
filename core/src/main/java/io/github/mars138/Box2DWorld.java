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
	private List<DynamicObject> dynamicObjects; // Decorative objects that can be blown away
	private Body playerBody;
	private int groundContacts = 0;

	// Collision filtering categories
	private static final short CATEGORY_TILE = 0x0001;
	private static final short CATEGORY_PLAYER = 0x0002;
	private static final short CATEGORY_ENEMY = 0x0004;
	private static final short CATEGORY_FOOT = 0x0008;
	private static final short CATEGORY_BOMB = 0x0010;
	private static final short CATEGORY_DYNAMIC = 0x0020;

	private static final boolean DEBUG_PHYSICS = true;

	// Box2D uses meters, so we need to convert from pixels
	private static final float PIXELS_PER_METER = 64f; // 64 pixels = 1 meter

	public Box2DWorld() {
		world = new World(new Vector2(0, -9.8f), true);
		tileBodies = new ArrayList<>();
		dynamicObjects = new ArrayList<>();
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
				// Nếu là tiếp xúc kiểu 'mặt đất' (normal hướng lên) nhưng KHÔNG phải FOOT => vô hiệu hóa để không leo bằng thân
				if (n.y > 0.6f) {
					if (DEBUG_PHYSICS) System.out.println("preSolve: disable non-FOOT upward contact (prevent torso climbing)");
					contact.setEnabled(false);
					return;
				}
				// Nếu va chạm gần ngang
				if (Math.abs(n.x) > 0.6f && Math.abs(n.y) < 0.8f) {
					Vector2 playerCenter = playerBody.getPosition();
					Vector2[] points = wm.getPoints();
					for (int i = 0; i < wm.getNumberOfContactPoints(); i++) {
						Vector2 p = points[i];
						if (DEBUG_PHYSICS) System.out.println("preSolve: side contact p=(" + p.x + "," + p.y + ") playerCenterY=" + playerCenter.y);
						if (p.y > playerCenter.y) {
							if (DEBUG_PHYSICS) System.out.println("preSolve: disable upper-body side contact");
							contact.setEnabled(false);
							return;
						}
					}
					if (DEBUG_PHYSICS) System.out.println("preSolve: setFriction(0) for lower side contact");
					contact.setFriction(0f);
					// Apply a tiny separating velocity away from the wall to prevent micro-oscillation
					try {
						Vector2 vcur = playerBody.getLinearVelocity();
						float push = (2.0f / PIXELS_PER_METER); // ~2 px/s
						// n.x > 0 means wall is on player's right, push left (negative x)
						float vx = vcur.x;
						if (n.x > 0 && vx > -push) vx = -push;
						if (n.x < 0 && vx < push) vx = push;
						playerBody.setLinearVelocity(vx, vcur.y);
						if (DEBUG_PHYSICS) System.out.println("preSolve: apply separation vx=" + vx + " n.x=" + n.x);
					} catch (Exception ignore) {}
				}
			}
			@Override public void postSolve(Contact contact, ContactImpulse impulse) { }
		});
	}

		public void createTileBodies(int[][] mapData, int tileSize) {
		System.out.println("=== createTileBodies called with mapData: " + mapData.length + "x" + mapData[0].length + " ===");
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
		System.out.println("Found " + solidCount + " solid tiles in mapData");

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

	public void createDecorativeObjects(TileMap tileMap) {
		clearDecorativeObjects();
		if (!tileMap.useTmxMap() || tileMap.getTiledMap() == null) return;

		TiledMapTileLayer layer = (TiledMapTileLayer) tileMap.getTiledMap().getLayers().get(0);
		if (layer == null) return;

		int mapWidth = tileMap.getMapWidth();
		int mapHeight = tileMap.getMapHeight();
		int tileSize = tileMap.getTileSize();

		System.out.println("=== Extracting decorative objects ===");
		System.out.println("Map: " + mapWidth + "x" + mapHeight + ", tileSize: " + tileSize);

		// Check if map has scale factor
		if (layer.getProperties() != null) {
			System.out.println("Layer properties: " + layer.getProperties());
		}
		float offsetX = layer.getOffsetX();
		float offsetY = layer.getOffsetY();
		System.out.println("Layer offset: (" + offsetX + ", " + offsetY + ")");

		for (int y = 0; y < mapHeight; y++) {
			for (int x = 0; x < mapWidth; x++) {
				TiledMapTileLayer.Cell cell = layer.getCell(x, y);
				if (cell != null && cell.getTile() != null) {
					int tileId = cell.getTile().getId();

					// Check if this is a decorative object (non-solid tiles)
					if (isDecorativeObject(tileId)) {
						System.out.println("Found decorative object at (" + x + "," + y + ") with tileId: " + tileId);

						// Get object size from tileset
						float[] size = getObjectSize(tileId);
						float objectWidth = size[0];
						float objectHeight = size[1];

						// Create dynamic body at correct position
						createDecorativeObjectBody(x, y, tileSize, mapHeight, tileId, objectWidth, objectHeight, offsetX, offsetY);

						// Remove the tile from the map so it doesn't render twice
						cell.setTile(null);
					}
				}
			}
		}

		System.out.println("Created " + dynamicObjects.size() + " decorative objects");
	}

	private boolean isDecorativeObject(int tileId) {
		// Decorative objects that should be affected by explosions
		// All tiles except: set tiles (10-42) and carpet tiles (43-46)
		return tileId > 0 && !(tileId >= 10 && tileId <= 46);
	}

	private float[] getObjectSize(int tileId) {
		// Return [width, height] based on TMX tileset definitions
		switch (tileId) {
			case 1: return new float[]{32f, 10f};  // tile-up
			case 2: return new float[]{42f, 44f};  // Barrel
			case 3: return new float[]{16f, 21f};  // Blue Bottle
			case 4: return new float[]{32f, 56f};  // Chair
			case 5: return new float[]{14f, 24f};  // Green Bottle
			case 6: return new float[]{16f, 31f};  // Red Bottle
			case 7: return new float[]{19f, 14f};  // Skull
			case 8: return new float[]{80f, 32f};  // Table
			case 9: return new float[]{58f, 61f};  // Windows
			default: return new float[]{16f, 16f}; // Default tile size
		}
	}

		private void createDecorativeObjectBody(int tileX, int tileY, int tileSize, int mapHeight, int tileId, float objectWidth, float objectHeight, float offsetX, float offsetY) {
		// UPDATED COORDINATE CALCULATION - NEW VERSION
		System.out.println("  *** NEW COORDINATE SYSTEM V2 ***");
		System.out.println("  Input: tileX=" + tileX + ", tileY=" + tileY + ", tileSize=" + tileSize + ", mapHeight=" + mapHeight);
		System.out.println("  Offset: (" + offsetX + ", " + offsetY + ")");

		// Step 1: Calculate pixel position in TMX coordinates (top-left origin)
		float tmxPixelX = tileX * tileSize + tileSize / 2f + offsetX;
		float tmxPixelY = tileY * tileSize + tileSize / 2f + offsetY; // TMX Y (from top)

		// Step 2: USE EXACT TILE POSITION - no coordinate conversion
		float libgdxPixelX = tileX * tileSize + offsetX;
		float libgdxPixelY = tileY * tileSize + offsetY;

		System.out.println("  TMX pixel: (" + tmxPixelX + ", " + tmxPixelY + ")");
		System.out.println("  NEW LibGDX pixel: (" + libgdxPixelX + ", " + libgdxPixelY + ")");
		System.out.println("  Map total height: " + (mapHeight * tileSize) + "px, Object at " + (mapHeight - 1 - tileY) + " tiles from bottom (was TMX row " + tileY + " from top)");

		// Step 3: Use direct pixel coordinates like player does
		float pixelX = libgdxPixelX;
		float pixelY = libgdxPixelY;
		float centerX = (pixelX + objectWidth / 2f) / PIXELS_PER_METER;
		float centerY = (pixelY + objectHeight / 2f) / PIXELS_PER_METER;

		System.out.println("  NEW Physics: (" + centerX + ", " + centerY + ")");

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.DynamicBody;
		bodyDef.position.set(centerX, centerY);
		bodyDef.gravityScale = 0f; // No gravity initially - objects stay in place
		bodyDef.bullet = true; // Enable continuous collision detection to prevent tunneling
		Body body = world.createBody(bodyDef);

		PolygonShape shape = new PolygonShape();
		// Use collision box similar to player
		float halfWidth = (objectWidth * 0.45f) / PIXELS_PER_METER;   // slightly narrower like player
		float halfHeight = (objectHeight * 0.9f) / PIXELS_PER_METER;  // full height like player
		shape.setAsBox(halfWidth, halfHeight);

		FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = shape;
		fixtureDef.friction = 0.5f;
		fixtureDef.restitution = 0.3f;
		fixtureDef.density = 1.0f;

		// Dynamic objects are transparent to actors and bombs, only collide with tiles and other dynamic objects
		filterSet(fixtureDef.filter, CATEGORY_DYNAMIC, (short)(CATEGORY_TILE | CATEGORY_DYNAMIC));
		// Dynamic object collision: categoryBits=32, maskBits=33 (TILE+DYNAMIC)

		body.createFixture(fixtureDef);
		body.setUserData("DYNAMIC_" + tileId);
		shape.dispose();

		// Set body to sleep initially with high damping to prevent excessive movement
		body.setLinearDamping(8.0f);  // Higher damping to slow down movement
		body.setAngularDamping(8.0f);
		body.setAwake(false);

		// Create DynamicObject wrapper with texture, actual size, and original pixel position
		DynamicObject dynamicObj = new DynamicObject(body, tileId, objectWidth, objectHeight, libgdxPixelX, libgdxPixelY);
		dynamicObjects.add(dynamicObj);
	}

	private void clearDecorativeObjects() {
		for (DynamicObject obj : dynamicObjects) {
			world.destroyBody(obj.getBody());
			obj.dispose();
		}
		dynamicObjects.clear();
	}

	private void createTileBody(int tileX, int tileY, int tileSize, int mapHeight) {
		float worldX = (tileX * tileSize + tileSize / 2f) / PIXELS_PER_METER;
		float worldY = ((mapHeight - 1 - tileY) * tileSize + tileSize / 2f) / PIXELS_PER_METER;

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.StaticBody;
		bodyDef.position.set(worldX, worldY);

		Body body = world.createBody(bodyDef);

		PolygonShape tileShape = new PolygonShape();
		float halfWidth = (tileSize / 2f) / PIXELS_PER_METER;
		float halfHeight = (tileSize / 2f) / PIXELS_PER_METER;
		tileShape.setAsBox(halfWidth, halfHeight);

		FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = tileShape;
		fixtureDef.friction = 0.0f;
		fixtureDef.restitution = 0.0f;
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
		shape.setAsBox((widthPixels / 2f) / PIXELS_PER_METER, (heightPixels / 2f) / PIXELS_PER_METER);

				FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = shape;
		fixtureDef.friction = 0.0f;
		fixtureDef.restitution = 0.0f;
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
		float halfWidth = (width * 0.38f) / PIXELS_PER_METER;   // narrower to avoid snagging on edges
		float halfHeight = (height * 0.48f) / PIXELS_PER_METER; // slightly shorter to reduce corner catching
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
		playerBody.setBullet(true);

		playerBody.setLinearDamping(0.15f);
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
		fixtureDef.restitution = 0.0f;
		fixtureDef.density = 1.0f;
		// Enemies collide with tiles only; overlap with player and other enemies
		filterSet(fixtureDef.filter, CATEGORY_ENEMY, CATEGORY_TILE);
		body.createFixture(fixtureDef);
		shape.dispose();

		body.setBullet(true);
		body.setLinearDamping(0f);
		return body;
	}

	public Body createBombBody(float pixelX, float pixelY, float sizePixels, float initialVelXPixelsPerSec, float initialVelYPixelsPerSec) {
		float worldX = (pixelX + sizePixels / 2f) / PIXELS_PER_METER;
		float worldY = (pixelY + sizePixels / 2f) / PIXELS_PER_METER;

		BodyDef bodyDef = new BodyDef();
		bodyDef.type = BodyDef.BodyType.DynamicBody;
		bodyDef.position.set(worldX, worldY);
		bodyDef.fixedRotation = true;
		Body body = world.createBody(bodyDef);

		PolygonShape shape = new PolygonShape();
		float halfWidth = (sizePixels / 2f) / PIXELS_PER_METER;
		float halfHeight = (sizePixels * 0.4f) / PIXELS_PER_METER; // Make collision box shorter
		// Offset the collision box down a bit to match visual
		Vector2 center = new Vector2(0, -halfHeight * 0.3f);
		shape.setAsBox(halfWidth, halfHeight, center, 0);

		FixtureDef fixtureDef = new FixtureDef();
		fixtureDef.shape = shape;
		fixtureDef.friction = 0.2f;
		fixtureDef.restitution = 0.0f;
		fixtureDef.density = 1.0f;
		// Bombs collide only with tiles; can overlap actors
		filterSet(fixtureDef.filter, CATEGORY_BOMB, CATEGORY_TILE);
		body.createFixture(fixtureDef);
		shape.dispose();

		body.setLinearDamping(0.05f);
		body.setLinearVelocity(initialVelXPixelsPerSec / PIXELS_PER_METER, initialVelYPixelsPerSec / PIXELS_PER_METER);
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
			System.out.println("update: v=(" + v.x + "," + v.y + ") ground=" + groundContacts);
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
		System.out.println("Applying explosion force at (" + explosionX + "," + explosionY + ") to " + dynamicObjects.size() + " objects");

		// Apply force to dynamic objects
		for (DynamicObject obj : dynamicObjects) {
			Body body = obj.getBody();
			Vector2 bodyPosition = body.getPosition();
			Vector2 direction = bodyPosition.cpy().sub(explosionCenter);
			float distance = direction.len();

			// Only affect objects within explosion radius
			if (distance <= explosionRadius / PIXELS_PER_METER && distance > 0.1f) {
				// Wake up the body and enable gravity
				body.setAwake(true);
				body.setGravityScale(1.0f);

				direction.nor(); // Normalize direction

				// Calculate force based on distance (closer = stronger force)
				float forceMagnitude = explosionForce * (1.0f - distance / (explosionRadius / PIXELS_PER_METER));
				Vector2 force = direction.scl(forceMagnitude);

				System.out.println("Applying force " + forceMagnitude + " to object at distance " + distance);

				// Apply impulse at center of mass
				body.applyLinearImpulse(force, bodyPosition, true);

				// Add some upward force for more dramatic effect
				body.applyLinearImpulse(new Vector2(0, forceMagnitude * 0.3f), bodyPosition, true);
			}
		}
	}

	@Override public void dispose() {
		clearDecorativeObjects();
		if (world != null) world.dispose();
	}

	// Getters
	public World getWorld() { return world; }
	public Body getPlayerBody() { return playerBody; }
	public List<Body> getTileBodies() { return tileBodies; }
	public List<DynamicObject> getDynamicObjects() { return dynamicObjects; }
}
