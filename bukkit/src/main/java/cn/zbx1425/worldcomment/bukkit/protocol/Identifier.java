package cn.zbx1425.worldcomment.bukkit.protocol;

import java.util.Objects;

/**
 * Wire-format Identifier ("namespace:path"). On MC 1.21.11+ this is serialized
 * as a SINGLE length-prefixed UTF-8 string on the wire.
 */
public final class Identifier implements Comparable<Identifier> {

    public static final String DEFAULT_NAMESPACE = "minecraft";

    private final String namespace;
    private final String path;

    private Identifier(String namespace, String path) {
        this.namespace = namespace;
        this.path = path;
    }

    public static Identifier of(String namespace, String path) {
        return new Identifier(namespace, path);
    }

    public static Identifier withDefaultNamespace(String path) {
        return new Identifier(DEFAULT_NAMESPACE, path);
    }

    public static Identifier parse(String str) {
        int sep = str.indexOf(':');
        if (sep < 0) {
            return withDefaultNamespace(str);
        }
        return new Identifier(str.substring(0, sep), str.substring(sep + 1));
    }

    public String getNamespace() {
        return namespace;
    }

    public String getPath() {
        return path;
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Identifier that)) return false;
        return namespace.equals(that.namespace) && path.equals(that.path);
    }

    @Override
    public int hashCode() {
        return Objects.hash(namespace, path);
    }

    @Override
    public int compareTo(Identifier that) {
        int ns = this.namespace.compareTo(that.namespace);
        return ns != 0 ? ns : this.path.compareTo(that.path);
    }
}
