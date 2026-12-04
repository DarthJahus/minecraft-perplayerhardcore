package net.jahus.perplayerhardcore.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Overworld saved-data, keyed by player UUID.
 * Works for offline players: nothing is stored on the entity itself.
 */
public class HardcoreStore extends SavedData {
    public record Tracked(String name, HardcoreData data) {
        public static final Codec<Tracked> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Tracked::name),
                HardcoreData.CODEC.fieldOf("data").forGetter(Tracked::data)
        ).apply(i, Tracked::new));
    }

    public static final Codec<HardcoreStore> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Tracked.CODEC)
            .xmap(HardcoreStore::new, HardcoreStore::players);

    public static final SavedDataType<HardcoreStore> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("perplayerhardcore", "players"),
            HardcoreStore::new,
            CODEC,
            DataFixTypes.LEVEL
    );

    private final Map<UUID, Tracked> players;

    public HardcoreStore() {
        this(new HashMap<>());
    }

    public HardcoreStore(Map<UUID, Tracked> players) {
        this.players = new HashMap<>(players);
    }

    public Map<UUID, Tracked> players() {
        return players;
    }

    public static HardcoreStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    @Nullable
    public HardcoreData getData(UUID id) {
        Tracked tracked = players.get(id);
        return tracked == null ? null : tracked.data();
    }

    public boolean isTracked(UUID id) {
        return players.containsKey(id);
    }

    public void put(UUID id, String name, HardcoreData data) {
        players.put(id, new Tracked(name, data));
        setDirty();
    }

    public void remove(UUID id) {
        if (players.remove(id) != null) {
            setDirty();
        }
    }

    public Optional<Tracked> byName(String name) {
        for (Tracked tracked : players.values()) {
            if (tracked.name().equalsIgnoreCase(name)) {
                return Optional.of(tracked);
            }
        }
        return Optional.empty();
    }
}
