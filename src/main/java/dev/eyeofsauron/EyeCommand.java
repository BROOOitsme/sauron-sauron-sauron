package dev.eyeofsauron;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Collection;

/** {@code /eye give <targets> <color> [count]} - permission level 2. */
public final class EyeCommand {
    private static final DynamicCommandExceptionType UNKNOWN_COLOR =
            new DynamicCommandExceptionType(name -> Component.literal("Unknown eye colour: " + name));

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("eye")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("give")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("color", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(EyeColor.values()).map(EyeColor::getSerializedName), b))
                                        .executes(ctx -> give(ctx, 1))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                .executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, "count"))))))));
    }

    private static int give(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "color");
        EyeColor color = EyeColor.byName(name).orElseThrow(() -> UNKNOWN_COLOR.create(name));
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        for (ServerPlayer p : targets) {
            ItemStack stack = EyeItems.create(color, count);
            if (!p.getInventory().add(stack)) p.drop(stack, false);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Gave " + count + " " + color.prettyName() + " Eye of Sauron to " + targets.size() + " player(s)"), true);
        return targets.size();
    }

    private EyeCommand() {}
}
