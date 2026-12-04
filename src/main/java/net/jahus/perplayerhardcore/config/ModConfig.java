package net.jahus.perplayerhardcore.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.jahus.perplayerhardcore.PerPlayerHardcore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("perplayerhardcore.json");

    // defaults (references for config migration)
    private static final String DEF_ALREADY_TRACKED_OLD =
        "Player is already in hardcore mode. Use /hardcore stop <player> first.";
    private static final String DEF_ALREADY_TRACKED =
        "Player is already in hardcore mode. Use %s first.";

    private static final String DEF_START_ADMIN_OLD = "Hardcore mode started for %s (%d %s. %s). Hardcore spawn is currently set to the world spawn. Use /hardcore setspawn to change it.";
    private static final String DEF_START_ADMIN = "Hardcore mode started for %s (%d %s. %s). Hardcore spawn is currently set to the world spawn.";
    private static final String DEF_START_ADMIN_HINT = " Use %s to change the hardcore spawn.";

    private static final String DEF_SETSPAWN_PLAYER_OLD = "Your hardcore spawn has been set to %s.";
    private static final String DEF_SETSPAWN_PLAYER = "Your hardcore spawn has been set to %s in %s.";
    private static final String DEF_SETSPAWN_ADMIN_OLD = "Hardcore spawn set for %s to %s.";
    private static final String DEF_SETSPAWN_ADMIN = "Hardcore spawn set for %s to %s in %s.";

    public static String prefix = "[HARDCORE] ";
    public static String alreadyTracked = DEF_ALREADY_TRACKED;
    public static String notTracked = "Player is not in hardcore mode.";
    public static String unknownPlayer = "Unknown player. The player must have joined this server at least once.";
    public static String livesRemoveNone = "No lives left to remove.";
    public static String startPlayer = "Hardcore mode started! %d %s. %s.";
    public static String startAdmin = DEF_START_ADMIN;
    public static String startAdminHint = DEF_START_ADMIN_HINT;
    public static String stopPlayer = "Hardcore mode has been stopped.";
    public static String stopAdmin = "Hardcore tracking stopped for %s.";
    public static String setspawnPlayer = DEF_SETSPAWN_PLAYER;
    public static String setspawnAdmin = DEF_SETSPAWN_ADMIN;
    public static String livesAddedPlayer = "You now have %d more %s (total granted: %d, remaining: %d).";
    public static String livesAddedAdmin = "%s now has %d more %s (total granted: %d, remaining: %d).";
    public static String livesRemovedPlayer = "You lost %d %s (total granted: %d, remaining: %d).";
    public static String livesRemovedAdmin = "%s lost %d %s (total granted: %d, remaining: %d).";
    public static String livesLeft = "You only have %d %s left.";
    public static String gameOver = "GAME OVER!";
    public static String spectator = "Your game mode has been changed to spectator mode.";
    public static String life = "life";
    public static String lives = "lives";
    public static String modeWorldspawn = "World spawn at game over";
    public static String modeSpectator = "Spectator at game over";
    public static String get = "Player: %s\nMode: %s\nInitial lives: %d\nBonus lives: %d\nTotal granted: %d\nRemaining: %d\nHardcore spawn: %s";
    public static String listHeader = "Tracked hardcore players:";
    public static String listNone = "None.";
    public static String listEntry = "%s (%s, lives: %d+%d, rem: %d)";

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                ConfigData data = GSON.fromJson(json, ConfigData.class);
                if (data != null) {
                    apply(data);
                    migrateFromV1(data);
                }
            } catch (Exception e) {
                PerPlayerHardcore.LOGGER.error("Failed to load config", e);
            }
        }
        save();
    }

    private static void apply(ConfigData data) {
        if (data.prefix != null) prefix = data.prefix;
        if (data.alreadyTracked != null) alreadyTracked = data.alreadyTracked;
        if (data.notTracked != null) notTracked = data.notTracked;
        if (data.unknownPlayer != null) unknownPlayer = data.unknownPlayer;
        if (data.livesRemoveNone != null) livesRemoveNone = data.livesRemoveNone;
        if (data.startPlayer != null) startPlayer = data.startPlayer;
        if (data.startAdmin != null) startAdmin = data.startAdmin;
        if (data.startAdminHint != null) startAdminHint = data.startAdminHint;
        if (data.stopPlayer != null) stopPlayer = data.stopPlayer;
        if (data.stopAdmin != null) stopAdmin = data.stopAdmin;
        if (data.setspawnPlayer != null) setspawnPlayer = data.setspawnPlayer;
        if (data.setspawnAdmin != null) setspawnAdmin = data.setspawnAdmin;
        if (data.livesAddedPlayer != null) livesAddedPlayer = data.livesAddedPlayer;
        if (data.livesAddedAdmin != null) livesAddedAdmin = data.livesAddedAdmin;
        if (data.livesRemovedPlayer != null) livesRemovedPlayer = data.livesRemovedPlayer;
        if (data.livesRemovedAdmin != null) livesRemovedAdmin = data.livesRemovedAdmin;
        if (data.livesLeft != null) livesLeft = data.livesLeft;
        if (data.gameOver != null) gameOver = data.gameOver;
        if (data.spectator != null) spectator = data.spectator;
        if (data.life != null) life = data.life;
        if (data.lives != null) lives = data.lives;
        if (data.modeWorldspawn != null) modeWorldspawn = data.modeWorldspawn;
        if (data.modeSpectator != null) modeSpectator = data.modeSpectator;
        if (data.get != null) get = data.get;
        if (data.listHeader != null) listHeader = data.listHeader;
        if (data.listNone != null) listNone = data.listNone;
        if (data.listEntry != null) listEntry = data.listEntry;
    }

    /**
     * Migration from config of 1.0.0:
     * - missing keys → defaults
     * - old defaults v1 → new texts
     * - alreadyTracked / startAdminHint without %s → overwrite
     * - other custom config → keep
     */
    private static void migrateFromV1(ConfigData data) {
        boolean changed = false;

        if (data.alreadyTracked == null
                || data.alreadyTracked.equals(DEF_ALREADY_TRACKED_OLD)
                || !data.alreadyTracked.contains("%s")) {
            if (!DEF_ALREADY_TRACKED.equals(alreadyTracked)) {
                alreadyTracked = DEF_ALREADY_TRACKED;
                changed = true;
            }
        }

        if (data.startAdmin != null && data.startAdmin.equals(DEF_START_ADMIN_OLD)) {
            startAdmin = DEF_START_ADMIN;
            changed = true;
        }

        if (data.startAdminHint == null || !data.startAdminHint.contains("%s")) {
            if (!DEF_START_ADMIN_HINT.equals(startAdminHint)) {
                startAdminHint = DEF_START_ADMIN_HINT;
                changed = true;
            }
        }

        if (data.setspawnPlayer != null && data.setspawnPlayer.equals(DEF_SETSPAWN_PLAYER_OLD)) {
            setspawnPlayer = DEF_SETSPAWN_PLAYER;
            changed = true;
        }
        if (data.setspawnAdmin != null && data.setspawnAdmin.equals(DEF_SETSPAWN_ADMIN_OLD)) {
            setspawnAdmin = DEF_SETSPAWN_ADMIN;
            changed = true;
        }

        if (changed) {
            PerPlayerHardcore.LOGGER.info(
                    "Migrated perplayerhardcore.json messages to new format (custom entries kept when possible)."
            );
        }
    }

    public static void save() {
        ConfigData data = new ConfigData();
        data.prefix = prefix;
        data.alreadyTracked = alreadyTracked;
        data.notTracked = notTracked;
        data.unknownPlayer = unknownPlayer;
        data.livesRemoveNone = livesRemoveNone;
        data.startPlayer = startPlayer;
        data.startAdmin = startAdmin;
        data.startAdminHint = startAdminHint;
        data.stopPlayer = stopPlayer;
        data.stopAdmin = stopAdmin;
        data.setspawnPlayer = setspawnPlayer;
        data.setspawnAdmin = setspawnAdmin;
        data.livesAddedPlayer = livesAddedPlayer;
        data.livesAddedAdmin = livesAddedAdmin;
        data.livesRemovedPlayer = livesRemovedPlayer;
        data.livesRemovedAdmin = livesRemovedAdmin;
        data.livesLeft = livesLeft;
        data.gameOver = gameOver;
        data.spectator = spectator;
        data.life = life;
        data.lives = lives;
        data.modeWorldspawn = modeWorldspawn;
        data.modeSpectator = modeSpectator;
        data.get = get;
        data.listHeader = listHeader;
        data.listNone = listNone;
        data.listEntry = listEntry;

        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(data));
        } catch (IOException e) {
            PerPlayerHardcore.LOGGER.error("Failed to save config", e);
        }
    }

    private static class ConfigData {
        String prefix, alreadyTracked, notTracked, unknownPlayer, livesRemoveNone;
        String startPlayer, startAdmin, startAdminHint, stopPlayer, stopAdmin;
        String setspawnPlayer, setspawnAdmin;
        String livesAddedPlayer, livesAddedAdmin, livesRemovedPlayer, livesRemovedAdmin, livesLeft;
        String gameOver, spectator, life, lives, modeWorldspawn, modeSpectator;
        String get, listHeader, listNone, listEntry;
    }
}
