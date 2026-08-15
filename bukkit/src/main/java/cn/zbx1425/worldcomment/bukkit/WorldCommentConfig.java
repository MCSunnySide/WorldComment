package cn.zbx1425.worldcomment.bukkit;

import cn.zbx1425.worldcomment.bukkit.protocol.ProtocolEnums.MarkerUsage;
import cn.zbx1425.worldcomment.bukkit.protocol.ProtocolEnums.Visibility;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Bukkit-config backed server settings (config.yml). Defaults mirror the mod's
 * ServerConfig defaults so mod clients behave as expected.
 */
public class WorldCommentConfig {

    private final FileConfiguration config;

    public WorldCommentConfig(FileConfiguration config) {
        this.config = config;
    }

    public MarkerUsage allowMarkerUsage() {
        return parseEnum(config.getString("allow-marker-usage", "CREATIVE"), MarkerUsage.class);
    }

    public Visibility commentVisibilityCriteria() {
        return parseEnum(config.getString("comment-visibility-criteria", "PREFERENCE"), Visibility.class);
    }

    public Visibility markerVisibilityCriteria() {
        return parseEnum(config.getString("marker-visibility-criteria", "ALWAYS"), Visibility.class);
    }

    public boolean imageGlobalKill() {
        return config.getBoolean("image-global-kill", false);
    }

    /** JPEG quality (1-100) for re-compressing uploaded images; 0 = keep original. */
    public int imageCompressionQuality() {
        return Math.max(0, Math.min(100, config.getInt("image-compression-quality", 90)));
    }

    public boolean screenshotKeyTriggersComment() {
        return config.getBoolean("screenshot-key-triggers-comment", true);
    }

    public boolean defaultCommentVisibilityPreference() {
        return config.getBoolean("default-comment-visibility-preference", false);
    }

    private static <T extends Enum<T>> T parseEnum(String name, Class<T> enumClass) {
        try {
            return Enum.valueOf(enumClass, name.toUpperCase());
        } catch (IllegalArgumentException e) {
            return enumClass.getEnumConstants()[0];
        }
    }
}
