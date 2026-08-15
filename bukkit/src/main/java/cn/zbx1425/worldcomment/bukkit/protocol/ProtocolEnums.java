package cn.zbx1425.worldcomment.bukkit.protocol;

/** Wire enums used by the client_config packet (ordinal order must match the mod). */
public final class ProtocolEnums {

    public enum MarkerUsage {
        OP, CREATIVE, ALL
    }

    public enum Visibility {
        NEVER, ALWAYS, PREFERENCE
    }
}
