package io.github.mars138;

import java.util.*;
import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/**
 * Manages leaderboard data for fastest times on each level
 */
public class LeaderboardManager {
    private static final String LEADERBOARD_FILE = "leaderboard.dat";
    private static final int MAX_ENTRIES = 5;

    private Map<String, List<LeaderboardEntry>> leaderboards;

    public LeaderboardManager() {
        leaderboards = new HashMap<>();
        loadLeaderboard();
    }

    public void addTime(String mapFile, float timeInSeconds) {
        System.out.println("Adding time to leaderboard: " + timeInSeconds + " seconds for map: " + mapFile);

        String mapName = getMapName(mapFile);
        List<LeaderboardEntry> entries = leaderboards.getOrDefault(mapName, new ArrayList<>());

        LeaderboardEntry newEntry = new LeaderboardEntry(timeInSeconds, LocalDate.now());
        entries.add(newEntry);

        // Sort by time (fastest first)
        entries.sort((a, b) -> Float.compare(a.getTime(), b.getTime()));

        // Keep only top 5
        if (entries.size() > MAX_ENTRIES) {
            entries = entries.subList(0, MAX_ENTRIES);
        }

        leaderboards.put(mapName, entries);

        System.out.println("Updated leaderboard for " + mapName + " with " + entries.size() + " entries");
        saveLeaderboard();
    }

    public List<LeaderboardEntry> getLeaderboard(String mapFile) {
        String mapName = getMapName(mapFile);
        return leaderboards.getOrDefault(mapName, new ArrayList<>());
    }

    public boolean isNewRecord(String mapFile, float timeInSeconds) {
        List<LeaderboardEntry> entries = getLeaderboard(mapFile);
        if (entries.isEmpty()) {
            return true;
        }

        // Check if time is better than worst time in top 5
        LeaderboardEntry worstEntry = entries.get(entries.size() - 1);
        return timeInSeconds < worstEntry.getTime();
    }

    public int getRank(String mapFile, float timeInSeconds) {
        List<LeaderboardEntry> entries = getLeaderboard(mapFile);
        int rank = 1;

        for (LeaderboardEntry entry : entries) {
            if (timeInSeconds > entry.getTime()) {
                rank++;
            } else {
                break;
            }
        }

        return rank;
    }

    private String getMapName(String mapFile) {
        if (mapFile.contains("map_big_1")) return "Level 1";
        if (mapFile.contains("map_big_2")) return "Level 2";
        if (mapFile.contains("map_big_3")) return "Level 3";
        return mapFile;
    }

    private void saveLeaderboard() {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ObjectOutputStream oos = new ObjectOutputStream(baos);
            oos.writeObject(leaderboards);
            oos.close();
            byte[] data = baos.toByteArray();

            // Try external storage first (persistent across app uninstalls)
            FileHandle file = Gdx.files.external(LEADERBOARD_FILE);
            try {
                file.writeBytes(data, false);
                System.out.println("Leaderboard saved successfully to external storage: " + file.path());
                return;
            } catch (Exception e) {
                System.out.println("External storage failed, trying local storage: " + e.getMessage());
            }

            // Fallback to local storage (app-specific directory)
            file = Gdx.files.local(LEADERBOARD_FILE);
            file.writeBytes(data, false);
            System.out.println("Leaderboard saved successfully to local storage: " + file.path());

        } catch (IOException e) {
            System.err.println("Failed to save leaderboard: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void loadLeaderboard() {
        try {
            // Try external storage first, then local storage
            FileHandle file = Gdx.files.external(LEADERBOARD_FILE);
            if (!file.exists()) {
                file = Gdx.files.local(LEADERBOARD_FILE);
            }

            if (file.exists()) {
                byte[] data = file.readBytes();
                ByteArrayInputStream bais = new ByteArrayInputStream(data);
                ObjectInputStream ois = new ObjectInputStream(bais);
                leaderboards = (Map<String, List<LeaderboardEntry>>) ois.readObject();
                ois.close();
                System.out.println("Leaderboard loaded successfully from: " + file.path());
            } else {
                System.out.println("No existing leaderboard file found, starting fresh");
                leaderboards = new HashMap<>();
            }
        } catch (IOException | ClassNotFoundException e) {
            // File doesn't exist or corrupted, start with empty leaderboard
            System.err.println("Failed to load leaderboard: " + e.getMessage());
            e.printStackTrace();
            leaderboards = new HashMap<>();
        }
    }

    public static class LeaderboardEntry implements Serializable {
        private float time;
        private LocalDate date;

        public LeaderboardEntry(float time, LocalDate date) {
            this.time = time;
            this.date = date;
        }

        public float getTime() {
            return time;
        }

        public LocalDate getDate() {
            return date;
        }

        public String getFormattedTime() {
            int minutes = (int) (time / 60);
            int seconds = (int) (time % 60);
            int milliseconds = (int) ((time % 1) * 100);
            return String.format("%02d:%02d.%02d", minutes, seconds, milliseconds);
        }

        public String getFormattedDate() {
            return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        }
    }

    // Debug method to check if leaderboard file exists and is readable
    public boolean isLeaderboardFileAccessible() {
        try {
            FileHandle externalFile = Gdx.files.external(LEADERBOARD_FILE);
            FileHandle localFile = Gdx.files.local(LEADERBOARD_FILE);

            System.out.println("External storage accessible: " + externalFile.exists());
            System.out.println("Local storage accessible: " + localFile.exists());
            System.out.println("External storage path: " + externalFile.path());
            System.out.println("Local storage path: " + localFile.path());

            return externalFile.exists() || localFile.exists();
        } catch (Exception e) {
            System.err.println("Error checking leaderboard file accessibility: " + e.getMessage());
            return false;
        }
    }

    // Debug method to get current leaderboard status
    public void printLeaderboardStatus() {
        System.out.println("=== LEADERBOARD STATUS ===");
        System.out.println("Total maps in leaderboard: " + leaderboards.size());
        for (Map.Entry<String, List<LeaderboardEntry>> entry : leaderboards.entrySet()) {
            System.out.println("Map: " + entry.getKey() + " - Entries: " + entry.getValue().size());
            for (int i = 0; i < entry.getValue().size(); i++) {
                LeaderboardEntry leaderboardEntry = entry.getValue().get(i);
                System.out.println("  " + (i+1) + ". " + leaderboardEntry.getFormattedTime() + " (" + leaderboardEntry.getFormattedDate() + ")");
            }
        }
        System.out.println("==========================");
    }
}
