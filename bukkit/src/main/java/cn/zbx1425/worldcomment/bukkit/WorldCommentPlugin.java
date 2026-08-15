package cn.zbx1425.worldcomment.bukkit;

import cn.zbx1425.worldcomment.bukkit.handler.MessageHandler;
import cn.zbx1425.worldcomment.bukkit.storage.CommentStore;
import cn.zbx1425.worldcomment.bukkit.storage.SqliteCommentStore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;

/**
 * WorldComment Bukkit adapter.
 *
 * Lets unmodified WorldComment mod clients post and view location-bound
 * comments and screenshots on a Paper/Spigot server. Comments are stored in
 * SQLite under the plugin data folder; the wire protocol matches the mod
 * exactly, so no client-side changes are needed.
 */
public class WorldCommentPlugin extends JavaPlugin implements Listener {

    private static final Logger LOGGER = LoggerFactory.getLogger("Subnoteica");

    private static final List<String> CHANNELS = List.of(
            MessageHandler.CH_CLIENT_CONFIG,
            MessageHandler.CH_REQUEST_REGION,
            MessageHandler.CH_REGION_DATA,
            MessageHandler.CH_COLLECTION_REQUEST,
            MessageHandler.CH_COLLECTION_DATA,
            MessageHandler.CH_ENTRY_CREATE,
            MessageHandler.CH_ENTRY_ACTION,
            MessageHandler.CH_ENTRY_UPDATE,
            MessageHandler.CH_IMAGE_UPLOAD,
            MessageHandler.CH_IMAGE_DOWNLOAD,
            MessageHandler.CH_PRESIGN_REQUEST,
            MessageHandler.CH_PRESIGN_RESPONSE
    );

    private WorldCommentConfig config;
    private CommentManager manager;
    private CommentStore store;
    private MessageHandler handler;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.config = new WorldCommentConfig(getConfig());
        try {
            this.store = new SqliteCommentStore(getDataFolder().toPath().resolve("world-comment.db"));
        } catch (SQLException e) {
            LOGGER.error("Failed to open SQLite database", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.manager = new CommentManager(this, store);
        this.handler = new MessageHandler(this, manager);

        for (String channel : CHANNELS) {
            getServer().getMessenger().registerIncomingPluginChannel(this, channel, handler);
            getServer().getMessenger().registerOutgoingPluginChannel(this, channel);
        }
        getServer().getPluginManager().registerEvents(this, this);

        if (getCommand("wcs") != null) {
            getCommand("wcs").setExecutor(new WorldCommentCommand(this, manager));
        }

        LOGGER.info("WorldComment adapter enabled. Data: " + getDataFolder().toPath().resolve("world-comment.db"));
        LOGGER.info("Registered channels: {}", String.join(", ", CHANNELS));
    }

    @Override
    public void onDisable() {
        if (store != null) {
            store.close();
            store = null;
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // On 1.20.2+ the player's connection is still settling when
        // PlayerJoinEvent fires; a plugin message sent immediately may be
        // dropped. Defer by one tick so the mod client reliably receives its
        // client_config on join.
        getServer().getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline()) return;
            handler.sendClientConfig(player);
        }, 1L);
    }

    public CommentManager getManager() {
        return manager;
    }

    public WorldCommentConfig getWorldCommentConfig() {
        return config;
    }

    public MessageHandler getPluginMessageHandler() {
        return handler;
    }

    /**
     * Reload config.yml and rebuild the config wrapper so live settings
     * (e.g. image-compression-quality) take effect without a restart.
     */
    public void reloadWorldCommentConfig() {
        reloadConfig();
        this.config = new WorldCommentConfig(getConfig());
    }
}
