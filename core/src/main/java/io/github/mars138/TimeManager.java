package io.github.mars138;

/**
 * Manages game timing and level completion times
 */
public class TimeManager {
    private float levelStartTime;
    private float levelEndTime;
    private float currentTime;
    private boolean isRunning;
    private String currentMapFile;

    public TimeManager() {
        reset();
    }

    public void startLevel(String mapFile) {
        this.currentMapFile = mapFile;
        this.levelStartTime = System.currentTimeMillis();
        this.isRunning = true;
        this.currentTime = 0f;
    }

    public void stopLevel() {
        if (isRunning) {
            this.levelEndTime = System.currentTimeMillis();
            this.isRunning = false;
        }
    }

    public void update(float deltaTime) {
        if (isRunning) {
            this.currentTime += deltaTime;
            // Debug: Print time every 5 seconds
            if ((int)currentTime % 5 == 0 && (int)(currentTime - deltaTime) % 5 != 0) {
                System.out.println("Time update: " + currentTime + " seconds");
            }
        }
    }

    public float getCurrentTime() {
        return currentTime;
    }

    public float getLevelTime() {
        // Always use currentTime which is accumulated in seconds
        return currentTime;
    }

    public String getFormattedTime() {
        float time = getCurrentTime();
        int minutes = (int) (time / 60);
        int seconds = (int) (time % 60);
        int milliseconds = (int) ((time % 1) * 100);
        return String.format("%02d:%02d.%02d", minutes, seconds, milliseconds);
    }

    public String getFormattedLevelTime() {
        float time = getLevelTime();
        int minutes = (int) (time / 60);
        int seconds = (int) (time % 60);
        int milliseconds = (int) ((time % 1) * 100);
        return String.format("%02d:%02d.%02d", minutes, seconds, milliseconds);
    }

    public void reset() {
        this.levelStartTime = 0;
        this.levelEndTime = 0;
        this.currentTime = 0f;
        this.isRunning = false;
        this.currentMapFile = "";
    }

    public boolean isRunning() {
        return isRunning;
    }

    public String getCurrentMapFile() {
        return currentMapFile;
    }
}
