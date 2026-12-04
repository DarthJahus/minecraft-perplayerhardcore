package net.jahus.perplayerhardcore.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.jahus.perplayerhardcore.config.ModConfig;
import net.jahus.perplayerhardcore.data.HardcoreData;
import net.jahus.perplayerhardcore.data.HardcoreStore;
import net.jahus.perplayerhardcore.data.PlayerLookup;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class HardcoreCommand {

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

    private static String modeDescription(HardcoreData.Mode mode) {
        return mode == HardcoreData.Mode.SPECTATOR ? ModConfig.modeSpectator : ModConfig.modeWorldspawn;
    }

    private static void notifyPlayer(PlayerLookup.Ref ref, MutableComponent message) {
        if (ref.online() != null) {
            ref.online().sendSystemMessage(prefix().append(message));
        }
    }

    private static void notifyAdmin(CommandSourceStack source, MutableComponent message) {
        source.sendSuccess(() -> prefix().append(message), true);
    }

    private static Optional<PlayerLookup.Ref> requirePlayer(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "player");
        Optional<PlayerLookup.Ref> ref = PlayerLookup.resolve(ctx.getSource().getServer(), name);
        if (ref.isEmpty()) {
            ctx.getSource().sendFailure(prefix().append(
                Component.literal(ModConfig.unknownPlayer).withStyle(ChatFormatting.RED)
            ));
        }
        return ref;
    }

    /** All known players, from the cache (for /hardcore start). */
    private static CompletableFuture<Suggestions> suggestAllPlayers(
        CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder
    ) {
        MinecraftServer server = ctx.getSource().getServer();
        return SharedSuggestionProvider.suggest(PlayerLookup.suggest(server), builder);
    }

    /** Players who are tracked by the mod. */
    private static CompletableFuture<Suggestions> suggestTrackedPlayers(
        CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder
    ) {
        HardcoreStore store = HardcoreStore.get(ctx.getSource().getServer());
        return SharedSuggestionProvider.suggest(
            store.players().values().stream()
                .map(HardcoreStore.Tracked::name)
                .collect(Collectors.toList()),
            builder
        );
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> playerArgAll() {
        return Commands.argument("player", StringArgumentType.word())
            .suggests(HardcoreCommand::suggestAllPlayers);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> playerArgTracked() {
        return Commands.argument("player", StringArgumentType.word())
            .suggests(HardcoreCommand::suggestTrackedPlayers);
    }

    public static void register(
        CommandDispatcher<CommandSourceStack> dispatcher,
        CommandBuildContext registryAccess,
        Commands.CommandSelection environment
    ) {
        dispatcher.register(
            Commands.literal("hardcore")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("start")
                .then(playerArgAll()
                    .then(Commands.argument("mode", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                            new String[]{"worldspawn", "spectator"}, builder))
                        .executes(ctx -> start(ctx, 1))
                        .then(Commands.argument("lives", IntegerArgumentType.integer(1))
                            .executes(ctx -> start(ctx, IntegerArgumentType.getInteger(ctx, "lives")))
                        )
                    )
                )
            )
            .then(Commands.literal("stop").then(playerArgTracked().executes(HardcoreCommand::stop)))
            .then(Commands.literal("setspawn")
                .then(playerArgTracked()
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(HardcoreCommand::setSpawn)
                    )
            )
            )
            .then(Commands.literal("lives")
                .then(Commands.literal("add")
                    .then(playerArgTracked()
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                            .executes(ctx -> livesAdd(ctx, IntegerArgumentType.getInteger(ctx, "amount")))
                        )
                    )
                )
                .then(Commands.literal("remove")
                    .then(playerArgTracked()
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                            .executes(ctx -> livesRemove(ctx, IntegerArgumentType.getInteger(ctx, "amount")))
                        )
                    )
                )
            )
            .then(Commands.literal("get").then(playerArgTracked().executes(HardcoreCommand::get)))
            .then(Commands.literal("list").executes(HardcoreCommand::list))
        );
    }

    public static MutableComponent suggestedCommand(String label, String commandToType, ChatFormatting color) {
        return Component.literal(label).withStyle(style -> style
            .withColor(color)
            .withUnderlined(true)
            .withClickEvent(new ClickEvent.SuggestCommand(commandToType))
            .withHoverEvent(new HoverEvent.ShowText(
                Component.literal("Click to type:\n")
                    .append(Component.literal(commandToType).withStyle(color))
            ))
        );
    }

    private static MutableComponent withSuggest(String template, ChatFormatting templateColor, String label, String command, ChatFormatting commandColor) {
        int i = template.indexOf("%s");
        MutableComponent out = Component.empty();
        if (i < 0) {
            return out.append(Component.literal(template));
        }
        out.append(Component.literal(template.substring(0, i)).withStyle(templateColor));
        out.append(suggestedCommand(label, command, commandColor));
        out.append(Component.literal(template.substring(i + 2)).withStyle(templateColor));
        return out;
    }

    private static int start(CommandContext<CommandSourceStack> ctx, int lives) {
        Optional<PlayerLookup.Ref> maybe = requirePlayer(ctx);
        if (maybe.isEmpty()) return 0;
        PlayerLookup.Ref ref = maybe.get();
        MinecraftServer server = ctx.getSource().getServer();
        HardcoreStore store = HardcoreStore.get(server);

        if (store.isTracked(ref.id())) {
            ctx.getSource().sendFailure(
                prefix().append(withSuggest(
                    ModConfig.alreadyTracked,
                    ChatFormatting.RED,
                    "/hardcore stop",
                    "/hardcore stop " + ref.name(),
                    ChatFormatting.GOLD
                ))
            );
            return 0;
        }

        String modeStr = StringArgumentType.getString(ctx, "mode");
        HardcoreData.Mode mode = HardcoreData.Mode.fromString(modeStr);
        HardcoreData data = new HardcoreData(mode, lives);
        store.put(ref.id(), ref.name(), data);

        String word = livesWord(lives);
        String modeDesc = modeDescription(mode);
        notifyPlayer(ref, Component.literal(String.format(ModConfig.startPlayer, lives, word, modeDesc)).withStyle(colorForLives(lives)));
        notifyAdmin(ctx.getSource(),
            Component.literal(String.format(ModConfig.startAdmin, ref.name(), lives, word, modeDesc))
                .withStyle(ChatFormatting.GREEN)
                .append(withSuggest(
                    ModConfig.startAdminHint,
                    ChatFormatting.GREEN,
                    "/hardcore setspawn",
                    "/hardcore setspawn " + ref.name() + " ",
                    ChatFormatting.GOLD
                ))
        );
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> ctx) {
        Optional<PlayerLookup.Ref> maybe = requirePlayer(ctx);
        if (maybe.isEmpty()) return 0;
        PlayerLookup.Ref ref = maybe.get();
        HardcoreStore store = HardcoreStore.get(ctx.getSource().getServer());
        if (!store.isTracked(ref.id())) {
            ctx.getSource().sendFailure(prefix().append(
                    Component.literal(ModConfig.notTracked).withStyle(ChatFormatting.RED)
            ));
            return 0;
        }
        store.remove(ref.id());
        notifyPlayer(ref, Component.literal(ModConfig.stopPlayer).withStyle(ChatFormatting.GREEN));
        notifyAdmin(ctx.getSource(), Component.literal(
                String.format(ModConfig.stopAdmin, ref.name())
        ).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int setSpawn(CommandContext<CommandSourceStack> ctx) {
        Optional<PlayerLookup.Ref> maybe = requirePlayer(ctx);
        if (maybe.isEmpty()) return 0;
        PlayerLookup.Ref ref = maybe.get();
        HardcoreStore store = HardcoreStore.get(ctx.getSource().getServer());
        HardcoreData data = store.getData(ref.id());
        if (data == null) {
            ctx.getSource().sendFailure(prefix().append(
                    Component.literal(ModConfig.notTracked).withStyle(ChatFormatting.RED)
            ));
            return 0;
        }

        BlockPos pos = BlockPosArgument.getBlockPos(ctx, "pos");
        ResourceKey<Level> dimension = Level.OVERWORLD;
        ServerPlayer executor = ctx.getSource().getPlayer();
        if (executor != null) {
            dimension = executor.level().dimension();
        }

        data.setHardcoreSpawn(pos, dimension);
        store.put(ref.id(), ref.name(), data);

        String posStr = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        notifyPlayer(ref, Component.literal(String.format(ModConfig.setspawnPlayer, posStr, dimension.identifier().toShortString())).withStyle(ChatFormatting.GREEN));
        notifyAdmin(ctx.getSource(), Component.literal(String.format(ModConfig.setspawnAdmin, ref.name(), posStr, dimension.identifier().toShortString())).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int livesAdd(CommandContext<CommandSourceStack> ctx, int amount) {
        Optional<PlayerLookup.Ref> maybe = requirePlayer(ctx);
        if (maybe.isEmpty()) return 0;
        PlayerLookup.Ref ref = maybe.get();
        HardcoreStore store = HardcoreStore.get(ctx.getSource().getServer());
        HardcoreData data = store.getData(ref.id());
        if (data == null) {
            ctx.getSource().sendFailure(prefix().append(
                Component.literal(ModConfig.notTracked).withStyle(ChatFormatting.RED)
            ));
            return 0;
        }

        data.addLives(amount);
        store.put(ref.id(), ref.name(), data);
        int rem = data.getRemainingLives();
        int total = data.getTotalGranted();
        String word = livesWord(amount);
        notifyPlayer(ref, Component.literal(String.format(ModConfig.livesAddedPlayer, amount, word, total, rem)).withStyle(colorForLives(rem)));
        notifyAdmin(ctx.getSource(), Component.literal(String.format(ModConfig.livesAddedAdmin, ref.name(), amount, word, total, rem)).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int livesRemove(CommandContext<CommandSourceStack> ctx, int amount) {
        Optional<PlayerLookup.Ref> maybe = requirePlayer(ctx);
        if (maybe.isEmpty()) return 0;
        PlayerLookup.Ref ref = maybe.get();
        HardcoreStore store = HardcoreStore.get(ctx.getSource().getServer());
        HardcoreData data = store.getData(ref.id());
        if (data == null) {
            ctx.getSource().sendFailure(prefix().append(Component.literal(ModConfig.notTracked).withStyle(ChatFormatting.RED)));
            return 0;
        }
        if (data.getRemainingLives() <= 0) {
            ctx.getSource().sendFailure(prefix().append(Component.literal(ModConfig.livesRemoveNone).withStyle(ChatFormatting.RED)));
            return 0;
        }
        data.removeLives(amount);
        store.put(ref.id(), ref.name(), data);
        int rem = data.getRemainingLives();
        int total = data.getTotalGranted();
        String word = livesWord(amount);
        notifyPlayer(ref, Component.literal(String.format(ModConfig.livesRemovedPlayer, amount, word, total, rem)).withStyle(colorForLives(rem)));
        notifyAdmin(ctx.getSource(), Component.literal(String.format(ModConfig.livesRemovedAdmin, ref.name(), amount, word, total, rem)).withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    private static int get(CommandContext<CommandSourceStack> ctx) {
        Optional<PlayerLookup.Ref> maybe = requirePlayer(ctx);
        if (maybe.isEmpty()) return 0;
        PlayerLookup.Ref ref = maybe.get();
        HardcoreData data = HardcoreStore.get(ctx.getSource().getServer()).getData(ref.id());
        if (data == null) {
            ctx.getSource().sendFailure(prefix().append(Component.literal(ModConfig.notTracked).withStyle(ChatFormatting.RED)));
            return 0;
        }
        String spawnStr = data.getHardcoreSpawn() != null
            ? data.getHardcoreSpawn().getX() + " " + data.getHardcoreSpawn().getY() + " " + data.getHardcoreSpawn().getZ()
            + " in " + data.getHardcoreSpawnDimension().identifier().toShortString()
            : "world spawn (not set)";
        String where = ref.online() != null ? "online" : "offline";
        String msg = String.format(ModConfig.get,
            ref.name() + " (" + where + ")",
            data.getMode().toString(),
            data.getInitialLives(),
            data.getBonusLives(),
            data.getTotalGranted(),
            data.getRemainingLives(),
            spawnStr);

        ctx.getSource().sendSuccess(() -> prefix().append(Component.literal(msg).withStyle(ChatFormatting.AQUA)), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        HardcoreStore store = HardcoreStore.get(ctx.getSource().getServer());
        StringBuilder sb = new StringBuilder(ModConfig.listHeader).append("\n");
        int count = 0;
        for (HardcoreStore.Tracked tracked : store.players().values()) {
            count++;
            HardcoreData data = tracked.data();
            sb.append(String.format(ModConfig.listEntry,
                tracked.name(),
                data.getMode().toString(),
                data.getInitialLives(),
                data.getBonusLives(),
                data.getRemainingLives())).append("\n");
        }
        if (count == 0) {
            sb.append(ModConfig.listNone);
        }

        ctx.getSource().sendSuccess(() -> prefix().append(Component.literal(sb.toString().trim()).withStyle(ChatFormatting.AQUA)), false);
        return count;
    }
}
