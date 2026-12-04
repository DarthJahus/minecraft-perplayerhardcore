package net.jahus.perplayerhardcore.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.jahus.perplayerhardcore.PerPlayerHardcore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Resolves a player name without calling Mojang.
 * Order: online players, then the local usercache.json written by the server.
 * {@code UserNameToIdResolver#get(String)} is intentionally not used: a cache miss hits the profile repository.
 */
public final class PlayerLookup {
    public record Ref(UUID id, String name, @Nullable ServerPlayer online) {}

    private PlayerLookup() {}

    public static Optional<Ref> resolve(MinecraftServer server, String name) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String onlineName = player.getPlainTextName();
            if (onlineName.equalsIgnoreCase(name)) {
                return Optional.of(new Ref(player.getUUID(), onlineName, player));
            }
        }
        return readUserCache(server, name).map(found -> new Ref(found.id(), found.name(), null));
    }

    public static List<String> suggest(MinecraftServer server) {
        List<String> names = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            names.add(player.getPlainTextName());
        }
        Path file = server.getServerDirectory().resolve("usercache.json");
        if (!Files.isRegularFile(file)) {
            return names;
        }
        try {
            JsonElement root = JsonParser.parseString(Files.readString(file));
            if (root.isJsonArray()) {
                for (JsonElement element : root.getAsJsonArray()) {
                    if (!element.isJsonObject()) continue;
                    String n = element.getAsJsonObject().get("name").getAsString();
                    boolean exists = false;
                    for (String already : names) {
                        if (already.equalsIgnoreCase(n)) {
                            exists = true;
                            break;
                        }
                    }
                    if (!exists) names.add(n);
                }
            }
        } catch (Exception e) {
            PerPlayerHardcore.LOGGER.warn("Could not read usercache.json for suggestions", e);
        }
        return names;
    }

    private static Optional<NameAndId> readUserCache(MinecraftServer server, String name) {
        Path file = server.getServerDirectory().resolve("usercache.json");
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            JsonElement root = JsonParser.parseString(Files.readString(file));
            if (!root.isJsonArray()) {
                return Optional.empty();
            }
            String wanted = name.toLowerCase(Locale.ROOT);
            for (JsonElement element : root.getAsJsonArray()) {
                if (!element.isJsonObject()) continue;
                JsonObject object = element.getAsJsonObject();
                if (!object.has("name")) continue;
                String cachedName = object.get("name").getAsString();
                if (!cachedName.toLowerCase(Locale.ROOT).equals(wanted)) continue;
                String id = object.has("uuid") ? object.get("uuid").getAsString()
                        : object.has("id") ? object.get("id").getAsString() : null;
                if (id == null) continue;
                return Optional.of(new NameAndId(UUID.fromString(id), cachedName));
            }
        } catch (Exception e) {
            PerPlayerHardcore.LOGGER.warn("Could not read usercache.json", e);
        }
        return Optional.empty();
    }
}
