package com.lyingice.ultraenchantment.command;

import com.lyingice.ultraenchantment.registry.UEPlayerData;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class UECommands {
    private UECommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(root("ultraenchantment"));
        event.getDispatcher().register(root("ue"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> root(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("guarantee")
                        .executes(UECommands::query)
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, 100000))
                                .executes(ctx -> set(ctx, IntegerArgumentType.getInteger(ctx, "count")))));
    }

    private static int query(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int left = UEPlayerData.guaranteedAscensions(player);
        ctx.getSource().sendSuccess(() -> Component.literal(
                left <= 0 ? "[UE] 当前没有待触发的「必进阶」"
                          : "[UE] 还剩 " + left + " 次「必进阶」"), false);
        return left;
    }

    private static int set(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        UEPlayerData.setGuaranteedAscensions(player, count);
        ctx.getSource().sendSuccess(() -> Component.literal(count <= 0
                ? "[UE] 已清除「必进阶」"
                : "[UE] 接下来 " + count + " 次进阶必定触发（只对附魔台生效；确实进阶才扣次数）"), true);
        return count;
    }
}
