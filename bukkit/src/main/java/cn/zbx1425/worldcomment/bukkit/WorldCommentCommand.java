package cn.zbx1425.worldcomment.bukkit;

import cn.zbx1425.worldcomment.bukkit.handler.MessageHandler;
import cn.zbx1425.worldcomment.bukkit.protocol.CommentEntry;
import cn.zbx1425.worldcomment.bukkit.protocol.Identifier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * /wcs server admin command.
 *   /wcs query <player|all> [t:1h] [r:50] [w:world]  — list matching comments
 *   /wcs rollback <player|all> [t:1h] [r:50] [w:world] — restore deleted comments
 *   /wcs redo <player|all> [t:1h] [r:50] [w:world]  — re-delete comments
 *   /wcs imageGlobalKill <true|false>
 *   /wcs reload
 *
 * Filters (CoreProtect-style):
 *   <player|all>  — restrict to one player's comments, or all players
 *   t:1h/30m/2d/1w — time window (e.g. comments from the last hour)
 *   r:50          — radius around the executing player's location
 *   w:world       — restrict to a specific world
 */
public class WorldCommentCommand implements CommandExecutor {

    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);

    private final WorldCommentPlugin plugin;
    private final CommentManager manager;

    public WorldCommentCommand(WorldCommentPlugin plugin, CommentManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("worldcomment.admin")) {
            sender.sendMessage("§cYou do not have permission to use this command.");
            return true;
        }
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "query" -> handleQuery(sender, args);
            case "rollback" -> handleRollback(sender, args);
            case "redo" -> handleRedo(sender, args);
            case "imageglobalkill" -> handleImageGlobalKill(sender, args);
            case "reload" -> handleReload(sender);
            default -> sendUsage(sender);
        }
        return true;
    }

    // ---- query ----

    private void handleQuery(CommandSender sender, String[] args) {
        Filter filter = parseFilter(sender, args);
        if (filter == null) return;
        List<CommentEntry> comments = manager.queryFiltered(
                filter.player, filter.startTime, filter.endTime, filter.level,
                filter.minX, filter.maxX, filter.minZ, filter.maxZ, null);
        if (comments.isEmpty()) {
            sender.sendMessage("§eNo comments matched the filters.");
            return;
        }
        sender.sendMessage("§aFound §e" + comments.size() + " §acomment(s):");
        for (CommentEntry c : comments) {
            sender.sendMessage(String.format("§7#%d %s §f%s §7@%s %s,%s %s%s",
                    c.id,
                    TS_FMT.format(Instant.ofEpochMilli(c.timestamp)),
                    c.initiatorName,
                    c.level,
                    c.location.getX(), c.location.getZ(),
                    c.deleted ? "§c[deleted] " : "",
                    c.message.length() > 60 ? c.message.substring(0, 60) + "…" : c.message));
        }
    }

    // ---- rollback (restore deleted) ----

    private void handleRollback(CommandSender sender, String[] args) {
        Filter filter = parseFilter(sender, args);
        if (filter == null) return;
        List<CommentEntry> comments = manager.queryFiltered(
                filter.player, filter.startTime, filter.endTime, filter.level,
                filter.minX, filter.maxX, filter.minZ, filter.maxZ, Boolean.TRUE);
        if (comments.isEmpty()) {
            sender.sendMessage("§eNo deleted comments matched the filters.");
            return;
        }
        int restored = manager.rollbackDeleted(comments);
        sender.sendMessage("§aRollback restored §e" + restored + " §adeleted comment(s).");
    }

    // ---- redo (re-delete) ----

    private void handleRedo(CommandSender sender, String[] args) {
        Filter filter = parseFilter(sender, args);
        if (filter == null) return;
        List<CommentEntry> comments = manager.queryFiltered(
                filter.player, filter.startTime, filter.endTime, filter.level,
                filter.minX, filter.maxX, filter.minZ, filter.maxZ, Boolean.FALSE);
        if (comments.isEmpty()) {
            sender.sendMessage("§eNo non-deleted comments matched the filters.");
            return;
        }
        int reDeleted = manager.redoDeleted(comments);
        sender.sendMessage("§aRedo re-deleted §e" + reDeleted + " §acomment(s).");
    }

    // ---- other existing commands ----

    private void handleImageGlobalKill(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendUsage(sender);
            return;
        }
        boolean kill = Boolean.parseBoolean(args[1]);
        plugin.getConfig().set("image-global-kill", kill);
        plugin.saveConfig();
        MessageHandler handler = plugin.getPluginMessageHandler();
        for (Player player : Bukkit.getOnlinePlayers()) {
            handler.sendClientConfig(player);
        }
        sender.sendMessage("§aWorldComment: imageGlobalKill set to " + kill);
    }

    private void handleReload(CommandSender sender) {
        plugin.reloadWorldCommentConfig();
        for (Player player : Bukkit.getOnlinePlayers()) {
            plugin.getPluginMessageHandler().sendClientConfig(player);
        }
        sender.sendMessage("§aWorldComment config reloaded.");
    }

    // ---- filter parsing ----

    private static class Filter {
        UUID player;
        Long startTime;
        Long endTime;
        Identifier level;
        Integer minX, maxX, minZ, maxZ;
    }

    /** Parse CoreProtect-style filters: <player|all> [t:..] [r:..] [w:..] */
    private Filter parseFilter(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /wcs " + args[0].toLowerCase() + " <player|all> [t:1h] [r:50] [w:world]");
            return null;
        }
        Filter f = new Filter();

        String target = args[1];
        if (target.equalsIgnoreCase("all") || target.equals("*")) {
            f.player = null;
        } else {
            Player online = Bukkit.getPlayerExact(target);
            if (online != null) {
                f.player = online.getUniqueId();
            } else {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(target);
                if (offline.hasPlayedBefore()) {
                    f.player = offline.getUniqueId();
                } else {
                    // try parsing as a UUID directly
                    try {
                        f.player = UUID.fromString(target);
                    } catch (IllegalArgumentException e) {
                        sender.sendMessage("§cUnknown player: " + target);
                        return null;
                    }
                }
            }
        }

        // Time window: default last 24h if any time filter given; none = all time
        for (int i = 2; i < args.length; i++) {
            String a = args[i];
            if (a.startsWith("t:") && a.length() > 2) {
                Long window = parseTimeWindow(a.substring(2));
                if (window == null) {
                    sender.sendMessage("§cInvalid time: " + a + " (use e.g. t:1h, t:30m, t:2d)");
                    return null;
                }
                f.startTime = System.currentTimeMillis() - window;
                f.endTime = System.currentTimeMillis();
            } else if (a.startsWith("r:") && a.length() > 2) {
                int radius;
                try {
                    radius = Integer.parseInt(a.substring(2));
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cInvalid radius: " + a);
                    return null;
                }
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("§cRadius filter requires an in-game player.");
                    return null;
                }
                Location loc = p.getLocation();
                f.minX = loc.getBlockX() - radius;
                f.maxX = loc.getBlockX() + radius;
                f.minZ = loc.getBlockZ() - radius;
                f.maxZ = loc.getBlockZ() + radius;
            } else if (a.startsWith("w:") && a.length() > 2) {
                String worldName = a.substring(2);
                org.bukkit.World world = Bukkit.getWorld(worldName);
                if (world == null) {
                    sender.sendMessage("§cUnknown world: " + worldName);
                    return null;
                }
                f.level = Identifier.of(world.getName().toLowerCase(), "overworld");
            }
        }
        return f;
    }

    /** Parse a time window like "1h", "30m", "2d", "1w" into milliseconds. */
    private static Long parseTimeWindow(String s) {
        if (s.isEmpty()) return null;
        char unit = s.charAt(s.length() - 1);
        long amount;
        try {
            amount = Long.parseLong(s.substring(0, s.length() - 1));
        } catch (NumberFormatException e) {
            return null;
        }
        if (amount <= 0) return null;
        long multiplier = switch (unit) {
            case 's' -> 1000L;
            case 'm' -> 60_000L;
            case 'h' -> 3_600_000L;
            case 'd' -> 86_400_000L;
            case 'w' -> 604_800_000L;
            default -> -1L;
        };
        return multiplier < 0 ? null : amount * multiplier;
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage("§eUsage:");
        sender.sendMessage("§e  /wcs query <player|all> [t:1h] [r:50] [w:world]  — list comments");
        sender.sendMessage("§e  /wcs rollback <player|all> [t:1h] [r:50] [w:world] — restore deleted comments");
        sender.sendMessage("§e  /wcs redo <player|all> [t:1h] [r:50] [w:world]  — re-delete comments");
        sender.sendMessage("§e  /wcs imageGlobalKill <true|false>");
        sender.sendMessage("§e  /wcs reload");
    }
}
