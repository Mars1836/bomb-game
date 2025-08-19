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
	private final Map<EnemyCucumber.State, Animation<TextureRegion>> animations = new EnumMap<>(EnemyCucumber.State.class);
	private final Map<EnemyCucumber.State, TextureRegion[]> framesByState = new EnumMap<>(EnemyCucumber.State.class);
	private EnemyCucumber.State currentState = EnemyCucumber.State.IDLE;
	private float stateTime = 0f;

	private static final float FRAME_DURATION = 0.05f;
    private final String basePath;

	public EnemyAnimationManager(String basePath) {
		this.basePath = basePath.endsWith("/") ? basePath : basePath + "/";
		loadAnimations();
	}

	private void loadAnimations() {
		loadAnimationIfExists(EnemyCucumber.State.IDLE, basePath + "1-Idle/");
		loadAnimationIfExists(EnemyCucumber.State.RUN, basePath + "2-Run/");
		loadAnimationIfExists(EnemyCucumber.State.JUMP, basePath + "4-Jump/");
		loadAnimationIfExists(EnemyCucumber.State.FALL, basePath + "5-Fall/");
		loadAnimationIfExists(EnemyCucumber.State.HIT, basePath + "9-Hit/");
		loadAnimationIfExists(EnemyCucumber.State.DEAD, basePath + "10-Dead Hit/");

		// Fallback to IDLE if some states are missing
		for (EnemyCucumber.State s : EnemyCucumber.State.values()) {
			if (!animations.containsKey(s)) {
				copyFromStateOrFallback(s, EnemyCucumber.State.IDLE);
			}
		}
	}

	private void loadAnimationIfExists(EnemyCucumber.State state, String dirPath) {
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
		} else {
			// no files found -> no-op
		}
	}

	private void copyFromStateOrFallback(EnemyCucumber.State target, EnemyCucumber.State source) {
		Animation<TextureRegion> srcAnim = animations.get(source);
		if (srcAnim != null) {
			animations.put(target, srcAnim);
			framesByState.put(target, framesByState.get(source));
			return;
		}
		// final fallback: 1x1 white texture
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

	public void update(float delta, EnemyCucumber.State newState) {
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


