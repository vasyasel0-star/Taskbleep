package dev.taskbleep.forge112;

import dev.taskbleep.core.AlertConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

public class TaskbleepCommand extends CommandBase {
    @Override
    public String getName() {
        return "taskbleep";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/taskbleep <test|toggle|config|whitelist>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        AlertHandler112 h = AlertHandler112.INSTANCE;
        if (args.length == 0 || "config".equalsIgnoreCase(args[0])) {
            h.requestOpenConfig();
            return;
        }
        String sub = args[0].toLowerCase();
        if ("test".equals(sub)) {
            h.scheduleTest(5000);
            h.chat(new TextComponentTranslation("msg.taskbleep.test_scheduled"));
        } else if ("toggle".equals(sub)) {
            boolean v = AlertConfig.toggleEnabled();
            h.chat(new TextComponentTranslation(v ? "msg.taskbleep.enabled" : "msg.taskbleep.disabled"));
        } else if ("whitelist".equals(sub) && args.length >= 2) {
            String act = args[1].toLowerCase();
            if ("add".equals(act) && args.length >= 3) {
                h.chat(new TextComponentTranslation(AlertConfig.whitelistAdd(args[2])
                        ? "msg.taskbleep.wl_added" : "msg.taskbleep.wl_exists", args[2]));
            } else if ("remove".equals(act) && args.length >= 3) {
                h.chat(new TextComponentTranslation(AlertConfig.whitelistRemove(args[2])
                        ? "msg.taskbleep.wl_removed" : "msg.taskbleep.wl_notfound", args[2]));
            } else if ("list".equals(act)) {
                List<String> names = AlertConfig.whitelistNames();
                h.chat(names.isEmpty()
                        ? new TextComponentTranslation("msg.taskbleep.wl_empty")
                        : new TextComponentTranslation("msg.taskbleep.wl_list", String.join(", ", names)));
            } else if ("nearby".equals(act)) {
                h.chat(new TextComponentTranslation("msg.taskbleep.wl_nearby", h.whitelistNearby()));
            } else if ("clear".equals(act)) {
                AlertConfig.whitelistClear();
                h.chat(new TextComponentTranslation("msg.taskbleep.wl_cleared"));
            }
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, Arrays.asList("test", "toggle", "config", "whitelist"));
        }
        if (args.length == 2 && "whitelist".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, Arrays.asList("add", "remove", "list", "nearby", "clear"));
        }
        if (args.length == 3 && "whitelist".equalsIgnoreCase(args[0])) {
            if ("add".equalsIgnoreCase(args[1])) {
                List<String> names = new ArrayList<String>();
                NetHandlerPlayClient conn = Minecraft.getMinecraft().getConnection();
                if (conn != null) {
                    for (NetworkPlayerInfo info : conn.getPlayerInfoMap()) {
                        names.add(info.getGameProfile().getName());
                    }
                }
                return getListOfStringsMatchingLastWord(args, names);
            }
            if ("remove".equalsIgnoreCase(args[1])) {
                return getListOfStringsMatchingLastWord(args, AlertConfig.whitelistNames());
            }
        }
        return Collections.emptyList();
    }
}
