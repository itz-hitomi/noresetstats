package com.speedrunstats;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.function.Predicate;

/**
 * Adds the local debug command to the client command tree purely for chat tab completion.
 * Actual handling happens before the message is sent to the server.
 */
public final class LocalCommands {
    private LocalCommands() {
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void register(CommandDispatcher<?> dispatcher) {
        if (dispatcher == null || dispatcher.getRoot().getChild("nrstest") != null) {
            return;
        }
        LiteralArgumentBuilder root = LiteralArgumentBuilder.literal("nrstest");
        root.requires(new Predicate() {
            @Override
            public boolean test(Object source) {
                ClientConfig config = SpeedrunStatsClient.getConfig();
                return config != null && config.debugMode;
            }
        });
        root.then(LiteralArgumentBuilder.literal("pb"));
        root.then(LiteralArgumentBuilder.literal("avg").then(
                RequiredArgumentBuilder.argument("minutes", StringArgumentType.word())
                        .suggests((context, suggestions) -> {
                            suggestions.suggest("15");
                            suggestions.suggest("20");
                            suggestions.suggest("30");
                            suggestions.suggest("45");
                            suggestions.suggest("60");
                            return suggestions.buildFuture();
                        })));
        ((CommandDispatcher) dispatcher).register(root);
    }
}
