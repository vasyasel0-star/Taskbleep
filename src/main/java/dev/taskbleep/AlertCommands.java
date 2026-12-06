package dev.taskbleep;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Client-side commands: /taskbleep ... (never sent to the server). */
public final class AlertCommands {
    private AlertCommands() {}

    private static final SuggestionProvider<CommandSourceStack> ONLINE = (ctx, builder) -> {
        List<String> names = new ArrayList<>();
        ClientPacketListener conn = Minecraft.getInstance().getConnection();
        if (conn != null) {
            for (PlayerInfo info : conn.getOnlinePlayers()) {
                names.add(info.getProfile().getName());
            }
        }
        return SharedSuggestionProvider.suggest(names, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> LISTED =
            (ctx, builder) -> SharedSuggestionProvider.suggest(AlertConfig.whitelistNames(), builder);

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        AlertHandler h = AlertHandler.INSTANCE;

        d.register(Commands.literal("taskbleep")
                .then(Commands.literal("test").executes(c -> {
                    h.scheduleTest(5000);
                    h.chat(Component.translatable("msg.taskbleep.test_scheduled"));
                    return 1;
                }))
                .then(Commands.literal("toggle").executes(c -> {
                    boolean v = AlertConfig.toggleEnabled();
                    h.chat(Component.translatable(v ? "msg.taskbleep.enabled" : "msg.taskbleep.disabled"));
                    return 1;
                }))
                .then(Commands.literal("config").executes(c -> {
                    h.requestOpenConfig();
                    return 1;
                }))
                .then(Commands.literal("whitelist")
                        .then(Commands.literal("add")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(ONLINE)
                                        .executes(c -> {
                                            String n = StringArgumentType.getString(c, "name");
                                            h.chat(Component.translatable(AlertConfig.whitelistAdd(n)
                                                    ? "msg.taskbleep.wl_added" : "msg.taskbleep.wl_exists", n));
                                            return 1;
                                        })))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(LISTED)
                                        .executes(c -> {
                                            String n = StringArgumentType.getString(c, "name");
                                            h.chat(Component.translatable(AlertConfig.whitelistRemove(n)
                                                    ? "msg.taskbleep.wl_removed" : "msg.taskbleep.wl_notfound", n));
                                            return 1;
                                        })))
                        .then(Commands.literal("list").executes(c -> {
                            List<String> names = AlertConfig.whitelistNames();
                            if (names.isEmpty()) {
                                h.chat(Component.translatable("msg.taskbleep.wl_empty"));
                            } else {
                                h.chat(Component.translatable("msg.taskbleep.wl_list", String.join(", ", names)));
                            }
                            return 1;
                        }))
                        .then(Commands.literal("nearby").executes(c -> {
                            int n = h.whitelistNearby();
                            h.chat(Component.translatable("msg.taskbleep.wl_nearby", n));
                            return 1;
                        }))
                        .then(Commands.literal("clear").executes(c -> {
                            AlertConfig.whitelistClear();
                            h.chat(Component.translatable("msg.taskbleep.wl_cleared"));
                            return 1;
                        }))));
    }
}
