package dev.taskbleep.mc;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.taskbleep.core.AlertConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.SharedSuggestionProvider;

/** Loader-agnostic Brigadier client command registration (1.18.2 .. 26.3). */
public final class AlertCommands {
    private AlertCommands() {}

    public static <S> void register(
            CommandDispatcher<S> d,
            Function<String, LiteralArgumentBuilder<S>> literal,
            BiFunction<String, ArgumentType<String>, RequiredArgumentBuilder<S, String>> arg) {
        final AlertHandler h = AlertHandler.INSTANCE;
        final McBridge b = AlertHandler.bridge();

        final SuggestionProvider<S> online = (ctx, builder) -> {
            List<String> names = new ArrayList<String>();
            ClientPacketListener conn = Minecraft.getInstance().getConnection();
            if (conn != null) {
                for (PlayerInfo info : conn.getOnlinePlayers()) {
                    names.add(b.profileName(info));
                }
            }
            return SharedSuggestionProvider.suggest(names, builder);
        };

        final SuggestionProvider<S> listed =
                (ctx, builder) -> SharedSuggestionProvider.suggest(AlertConfig.whitelistNames(), builder);

        d.register(literal.apply("taskbleep")
                .then(literal.apply("test").executes(c -> {
                    h.scheduleTest(5000);
                    h.chat(b.translatable("msg.taskbleep.test_scheduled"));
                    return 1;
                }))
                .then(literal.apply("toggle").executes(c -> {
                    boolean v = AlertConfig.toggleEnabled();
                    h.chat(b.translatable(v ? "msg.taskbleep.enabled" : "msg.taskbleep.disabled"));
                    return 1;
                }))
                .then(literal.apply("config").executes(c -> {
                    h.requestOpenConfig();
                    return 1;
                }))
                .then(literal.apply("whitelist")
                        .then(literal.apply("add")
                                .then(arg.apply("name", StringArgumentType.word())
                                        .suggests(online)
                                        .executes(c -> {
                                            String n = StringArgumentType.getString(c, "name");
                                            h.chat(b.translatable(AlertConfig.whitelistAdd(n)
                                                    ? "msg.taskbleep.wl_added" : "msg.taskbleep.wl_exists", n));
                                            return 1;
                                        })))
                        .then(literal.apply("remove")
                                .then(arg.apply("name", StringArgumentType.word())
                                        .suggests(listed)
                                        .executes(c -> {
                                            String n = StringArgumentType.getString(c, "name");
                                            h.chat(b.translatable(AlertConfig.whitelistRemove(n)
                                                    ? "msg.taskbleep.wl_removed" : "msg.taskbleep.wl_notfound", n));
                                            return 1;
                                        })))
                        .then(literal.apply("list").executes(c -> {
                            List<String> names = AlertConfig.whitelistNames();
                            if (names.isEmpty()) {
                                h.chat(b.translatable("msg.taskbleep.wl_empty"));
                            } else {
                                h.chat(b.translatable("msg.taskbleep.wl_list", String.join(", ", names)));
                            }
                            return 1;
                        }))
                        .then(literal.apply("nearby").executes(c -> {
                            int n = h.whitelistNearby();
                            h.chat(b.translatable("msg.taskbleep.wl_nearby", n));
                            return 1;
                        }))
                        .then(literal.apply("clear").executes(c -> {
                            AlertConfig.whitelistClear();
                            h.chat(b.translatable("msg.taskbleep.wl_cleared"));
                            return 1;
                        }))));
    }
}
