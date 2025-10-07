package io.github.mars138;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import java.util.EnumMap;
import java.util.Map;

public class EnemyAnimationManager implements Disposable {
	public enum State { IDLE, RUN, JUMP, FALL, HIT, DEAD, ATTACK, SWALLOW, BLOW }

	private final Map<State, Animation<TextureRegion>> animations = new EnumMap<>(State.class);
	private final Map<State, TextureRegion[]> framesByState = new EnumMap<>(State.class);
	private State currentState = State.IDLE;
	private float stateTime = 0f;

	private static final float FRAME_DURATION = 0.05f;
	private final String basePath;

	public EnemyAnimationManager(String basePath) {
		this.basePath = basePath.endsWith("/") ? basePath : basePath + "/";
		loadAnimations();
	}

	private void loadAnimations() {
		loadAnimationIfExists(State.IDLE, basePath + "1-Idle/");
		loadAnimationIfExists(State.RUN, basePath + "2-Run/");
		loadAnimationIfExists(State.JUMP, basePath + "4-Jump/");
		loadAnimationIfExists(State.FALL, basePath + "5-Fall/");
		// Load both attack and swallow (if folder exists)
		loadAnimationIfExists(State.ATTACK, basePath + "7-Attack/");
		loadAnimationIfExists(State.SWALLOW, basePath + "8-Swalow (Bomb)/");
		// Load blow animation for Cucumber (8-Blow the wick)
		loadAnimationIfExists(State.BLOW, basePath + "8-Blow the wick/");
		// Support both folder schemes across enemy sets
		loadFirstAvailable(State.HIT, new String[]{ "9-Hit/", "8-Hit/" });
		loadFirstAvailable(State.DEAD, new String[]{ "10-Dead Hit/", "9-Dead Hit/", "11-Dead Ground/" });

		for (State s : State.values()) {
			if (!animations.containsKey(s)) {
				copyFromStateOrFallback(s, State.IDLE);
			}
		}
	}

	private boolean loadAnimationIfExists(State state, String dirPath) {
		Array<TextureRegion> frames = new Array<>();
		for (int i = 1; i < 999; i++) {
			String framePath = dirPath + i + ".png";
			FileHandle fh = Gdx.files.internal(framePath);
			if (!fh.exists()) break;
			Texture t = new Texture(fh);
			t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
			frames.add(new TextureRegion(t));
		}
		if (frames.size > 0) {
			TextureRegion[] arr = frames.toArray(TextureRegion.class);
			framesByState.put(state, arr);
			animations.put(state, new Animation<>(FRAME_DURATION, arr));
			return true;
		}
		return false;
	}

	private void loadFirstAvailable(State state, String[] subDirs) {
		for (String sub : subDirs) {
			if (loadAnimationIfExists(state, basePath + sub)) return;
		}
	}

	private void copyFromStateOrFallback(State target, State source) {
		Animation<TextureRegion> srcAnim = animations.get(source);
		if (srcAnim != null) {
			animations.put(target, srcAnim);
			framesByState.put(target, framesByState.get(source));
			return;
		}
		Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
		pixmap.setColor(1, 1, 1, 1);
		pixmap.fill();
		Texture texture = new Texture(pixmap);
		texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
		pixmap.dispose();
		TextureRegion[] arr = new TextureRegion[]{ new TextureRegion(texture) };
		framesByState.put(target, arr);
		animations.put(target, new Animation<>(FRAME_DURATION, arr));
	}

	public void update(float delta, State newState) {
		if (newState != currentState) {
			currentState = newState;
			stateTime = 0f;
		}
		stateTime += delta;
	}

	public TextureRegion getCurrentFrame() {
		Animation<TextureRegion> anim = animations.get(currentState);
		return anim == null ? null : anim.getKeyFrame(stateTime, true);
	}

	public State getCurrentState() { return currentState; }

	@Override
	public void dispose() {
		for (TextureRegion[] frames : framesByState.values()) {
			if (frames == null) continue;
			for (TextureRegion tr : frames) {
				if (tr != null && tr.getTexture() != null) tr.getTexture().dispose();
			}
		}
		animations.clear();
		framesByState.clear();
	}
}


