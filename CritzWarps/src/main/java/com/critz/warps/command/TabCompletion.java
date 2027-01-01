package com.critz.warps.command;

import com.critz.warps.warp.Warp;
import com.critz.warps.warp.WarpManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class TabCompletion implements TabCompleter {
    private final WarpManager warps;
    private final Supplier<List<String>> materials;

    public TabCompletion(WarpManager warps, Supplier<List<String>> materials) {
        this.warps = warps;
        this.materials = materials;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        boolean admin = sender.hasPermission(CommandHandler.ADMIN);
        List<String> options = new ArrayList<>();
        if (args.length == 1 && name.equals("warp")) {
            if (admin || sender.hasPermission("critzwarps.warp")) {
                options.addAll(accessible(sender));
            }
            if (admin || sender.hasPermission("critzwarps.warps")) {
                options.add("list");
            }
        } else if (admin && args.length == 1 && (name.equals("delwarp") || name.equals("setwarp"))) {
            options.addAll(accessible(sender));
        } else if (admin && name.equals("critzwarps")) {
            if (args.length == 1) {
                options.addAll(List.of("reload", "info", "list", "seticon", "setdisplayname",
                        "setdescription", "setpermission"));
            } else if (args.length == 2 && args[0].toLowerCase(Locale.ROOT).startsWith("set")) {
                options.addAll(accessible(sender));
            } else if (args.length == 3 && args[0].equalsIgnoreCase("seticon")) {
                options.addAll(materials.get());
            } else if (args.length == 3 && args[0].equalsIgnoreCase("setpermission")) {
                options.addAll(List.of("true", "false"));
            }
        }
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).limit(100).toList();
    }

    private List<String> accessible(CommandSender sender) {
        return warps.all().stream().filter(w -> WarpManager.canAccess(sender, w)).map(Warp::name).toList();
    }
}
