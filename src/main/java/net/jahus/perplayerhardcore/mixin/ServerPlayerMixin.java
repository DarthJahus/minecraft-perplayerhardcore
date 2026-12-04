package net.jahus.perplayerhardcore.mixin;

import net.jahus.perplayerhardcore.config.ModConfig;
import net.jahus.perplayerhardcore.data.HardcoreData;
import net.jahus.perplayerhardcore.data.HardcoreStore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;
import java.util.UUID;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    private static MutableComponent prefix() {
        return Component.literal(ModConfig.prefix).withStyle(ChatFormatting.RED);
    }

    private static ChatFormatting colorForLives(int remaining) {
        if (remaining <= 1) return ChatFormatting.RED;
        if (remaining == 2) return ChatFormatting.GOLD;
        return ChatFormatting.GREEN;
    }

    private static String livesWord(int n) {
        return n == 1 ? ModConfig.life : ModConfig.lives;
    }

    @Unique
    private static boolean isSafeSpawn(ServerLevel level, BlockPos pos) {
        var feet = level.getBlockState(pos);
        var head = level.getBlockState(pos.above());
        return feet.getBlock().isPossibleToRespawnInThis(feet)
            && head.getBlock().isPossibleToRespawnInThis(head);
    }

    /**
     * If vanilla has no valid bed/anchor,
     * redirect to hardcore spawn point
     * as long as the player has remaining lives.
     */
    @Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("RETURN"), cancellable = true)
    private void onFindRespawn(
        boolean consumeSpawnBlock,
        TeleportTransition.PostTeleportTransition postTeleportTransition,
        CallbackInfoReturnable<TeleportTransition> cir
    ) {
        TeleportTransition original = cir.getReturnValue();
        if (original == null) return;

        ServerPlayer player = (ServerPlayer) (Object) this;
        ServerPlayer.RespawnConfig config = player.getRespawnConfig();

        // Has valid respawn point: vanilla will manage (send to spawn point)
        if (config != null && !original.missingRespawnBlock()) {
            return;
        }

        // No valid spawn point
        // +
        // not managed by the mod
        // or pending end of hardcore
        // or no more lives
        // = Vanilla will manage
        HardcoreStore store = HardcoreStore.get(player.level().getServer());
        HardcoreData data = store.getData(player.getUUID());
        if (data == null) return;
        if (data.isPendingEnd()) return;
        if (data.getRemainingLives() <= 0) return;

        BlockPos hcSpawn = data.getHardcoreSpawn();

        // No valid respawn point
        // + No hardcore spawn set
        // = Vanilla will manage (send to world spawn)
        if (hcSpawn == null) return;

        // No valid spawn point
        // But hardcore spawn is set
        ServerLevel hcLevel = player.level().getServer().getLevel(data.getHardcoreSpawnDimension());
        if (hcLevel == null) {
            hcLevel = player.level().getServer().overworld();
        }

        // if hardcore spawn is not safe
        hcLevel.getChunk(hcSpawn);
        if (!isSafeSpawn(hcLevel, hcSpawn)) return;

        // if hardcore spawn is safe
        // then send to HC spawn point
        cir.setReturnValue(new TeleportTransition(
            hcLevel,
            new Vec3(hcSpawn.getX() + 0.5, hcSpawn.getY(), hcSpawn.getZ() + 0.5),
            Vec3.ZERO,
            player.getYRot(),
            player.getXRot(),
            false,
            false,
            Set.of(),
            postTeleportTransition
        ));
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void onDeath(DamageSource damageSource, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        HardcoreStore store = HardcoreStore.get(player.level().getServer());
        UUID id = player.getUUID();
        HardcoreData data = store.getData(id);
        if (data == null) return;

        boolean stillAlive = data.onDeath();
        store.put(id, player.getPlainTextName(), data);

        if (stillAlive) {
            int rem = data.getRemainingLives();
            player.sendSystemMessage(prefix().append(
                    Component.literal(String.format(ModConfig.livesLeft, rem, livesWord(rem)))
                            .withStyle(colorForLives(rem))
            ));
        } else {
            player.sendSystemMessage(prefix().append(
                    Component.literal(ModConfig.gameOver).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
            ));
            if (data.getMode() == HardcoreData.Mode.WORLDSPAWN) {
                player.setRespawnPosition(null, false);
            }
        }
    }

    @Inject(method = "restoreFrom", at = @At("RETURN"))
    private void afterRespawn(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        HardcoreStore store = HardcoreStore.get(player.level().getServer());
        UUID id = player.getUUID();
        HardcoreData data = store.getData(id);
        if (data == null || !data.isPendingEnd()) return;

        HardcoreData.Mode mode = data.getMode();
        store.remove(id);

        if (mode == HardcoreData.Mode.SPECTATOR) {
            player.setGameMode(GameType.SPECTATOR);
            player.sendSystemMessage(prefix().append(Component.literal(ModConfig.spectator).withStyle(ChatFormatting.RED)));
        }
    }
}
