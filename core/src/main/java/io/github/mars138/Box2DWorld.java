package io.github.mars138;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.*;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.List;

public class Box2DWorld implements Disposable {
	private World world;
	private List<Body> tileBodies;
	private Body playerBody;
	private int groundContacts = 0;

	// Collision filtering categories
	private static final short CATEGORY_TILE = 0x0001;
	private static final short CATEGORY_PLAYER = 0x0002;
	private static final short CATEGORY_ENEMY = 0x0004;
	private static final short CATEGORY_FOOT = 0x0008;
	private static final short CATEGORY_BOMB = 0x0010;

	// Box2D uses meters, so we need to convert from pixels
	private static final float PIXELS_PER_METER = 64f; // 64 pixels = 1 meter

	public Box2DWorld() {
		world = new World(new Vector2(0, -9.8f), true);
		tileBodies = new ArrayList<>();
				world.setContactListener(new ContactListener() {
			@Override public void beginContact(Contact contact) { handleContactDelta(contact, +1); }
			@Override public void endContact(Contact contact) { handleContactDelta(contact, -1); }
			@Override public void preSolve(Contact contact, Manifold oldManifold) { }
			@Override public void postSolve(Contact contact, ContactImpulse impulse) { }
		});
	}

		public void createTileBodies(int[][] mapData, int tileSize) {
		for (Body body : tileBodies) {
			world.destroyBody(body);
		}
		tileBodies.clear();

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
		filterSet(fixtureDef.filter, CATEGORY_TILE, (short)(CATEGORY_PLAYER | CATEGORY_ENEMY | CATEGORY_FOOT | CATEGORY_BOMB));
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
		float halfWidth = (width * 0.45f) / PIXELS_PER_METER;   // slightly narrower to avoid snagging on edges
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
		float footHalfWidth = halfWidth * 0.9f;
		float footHalfHeight = (2f) / PIXELS_PER_METER; // 2px tall sensor
		footShape.setAsBox(footHalfWidth, footHalfHeight, new Vector2(0, -halfHeight), 0);
		FixtureDef footFixtureDef = new FixtureDef();
		footFixtureDef.shape = footShape;
		footFixtureDef.isSensor = true;
		filterSet(footFixtureDef.filter, CATEGORY_FOOT, CATEGORY_TILE);
		Fixture foot = playerBody.createFixture(footFixtureDef);
		foot.setUserData("FOOT");
		footShape.dispose();

		// Improve collision handling across tile seams
		playerBody.setBullet(true);

		playerBody.setLinearDamping(0f);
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
			groundContacts = Math.max(0, groundContacts + delta);
		}
	}

	public void setPlayerPosition(float pixelX, float pixelY) {
		if (playerBody != null) {
			playerBody.setTransform((pixelX + 32f) / PIXELS_PER_METER, (pixelY + 32f) / PIXELS_PER_METER, 0);
		}
	}

	@Override public void dispose() { if (world != null) world.dispose(); }

	// Getters
	public World getWorld() { return world; }
	public Body getPlayerBody() { return playerBody; }
	public List<Body> getTileBodies() { return tileBodies; }
}
