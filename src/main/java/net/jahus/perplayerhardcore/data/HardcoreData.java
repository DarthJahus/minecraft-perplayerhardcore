package net.jahus.perplayerhardcore.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class HardcoreData {
    public enum Mode {
        WORLDSPAWN,
        SPECTATOR;

        public static Mode fromString(String s) {
            return switch (s.toLowerCase()) {
                case "spectator", "specta" -> SPECTATOR;
                default -> WORLDSPAWN;
            };
        }

        @Override
        public String toString() {
            return this == SPECTATOR ? "spectator" : "worldspawn";
        }
    }

    public static final Codec<HardcoreData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.fieldOf("mode").forGetter(d -> d.getMode().toString()),
            Codec.INT.fieldOf("initial_lives").forGetter(HardcoreData::getInitialLives),
            Codec.INT.fieldOf("bonus_lives").forGetter(HardcoreData::getBonusLives),
            Codec.INT.fieldOf("remaining_lives").forGetter(HardcoreData::getRemainingLives),
            Codec.BOOL.fieldOf("pending_end").forGetter(HardcoreData::isPendingEnd),
            BlockPos.CODEC.optionalFieldOf("hardcore_spawn").forGetter(d -> Optional.ofNullable(d.getHardcoreSpawn())),
            ResourceKey.codec(Registries.DIMENSION)
                .optionalFieldOf("hardcore_spawn_dimension", Level.OVERWORLD)
                .forGetter(HardcoreData::getHardcoreSpawnDimension)
        ).apply(instance, (modeStr, initial, bonus, remaining, pending, spawnOpt, dimension) -> {
            HardcoreData data = new HardcoreData(Mode.fromString(modeStr), initial);
            data.setRemainingLives(remaining);
            data.setBonusLives(bonus);
            data.setPendingEnd(pending);
            spawnOpt.ifPresent(pos -> data.setHardcoreSpawn(pos, dimension));
            return data;
        })
    );

    private Mode mode = Mode.WORLDSPAWN;
    private int initialLives = 1;
    private int bonusLives = 0;
    private int remainingLives = 1;
    @Nullable
    private BlockPos hardcoreSpawn = null;
    private ResourceKey<Level> hardcoreSpawnDimension = Level.OVERWORLD;
    private boolean pendingEnd = false;

    public HardcoreData() {}

    public HardcoreData(Mode mode, int lives) {
        this.mode = mode;
        this.initialLives = Math.max(1, lives);
        this.bonusLives = 0;
        this.remainingLives = this.initialLives;
        this.pendingEnd = false;
    }

    public Mode getMode() { return mode; }
    public int getInitialLives() { return initialLives; }
    public int getBonusLives() { return bonusLives; }
    public int getTotalGranted() { return initialLives + bonusLives; }
    public int getRemainingLives() { return remainingLives; }
    @Nullable
    public BlockPos getHardcoreSpawn() { return hardcoreSpawn; }
    public ResourceKey<Level> getHardcoreSpawnDimension() { return hardcoreSpawnDimension; }
    public boolean isPendingEnd() { return pendingEnd; }

    public void setMode(Mode mode) { this.mode = mode; }
    public void setPendingEnd(boolean pendingEnd) { this.pendingEnd = pendingEnd; }
    public void setRemainingLives(int remainingLives) { this.remainingLives = remainingLives; }
    public void setBonusLives(int bonusLives) { this.bonusLives = bonusLives; }

    public void setHardcoreSpawn(@Nullable BlockPos pos, ResourceKey<Level> dimension) {
        this.hardcoreSpawn = pos;
        this.hardcoreSpawnDimension = dimension != null ? dimension : Level.OVERWORLD;
    }

    public void addLives(int amount) {
        if (amount > 0) {
            this.bonusLives += amount;
            this.remainingLives += amount;
        }
    }

    public void removeLives(int amount) {
        if (amount > 0) {
            this.bonusLives = Math.max(0, this.bonusLives - amount);
            this.remainingLives = Math.max(0, this.remainingLives - amount);
        }
    }

    /** Called on death. Returns true if the player still has lives left. */
    public boolean onDeath() {
        if (remainingLives > 0) {
            remainingLives--;
        }
        if (remainingLives <= 0) {
            pendingEnd = true;
            return false;
        }
        return true;
    }
}
