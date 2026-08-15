package cn.zbx1425.worldcomment.bukkit.handler;

import cn.zbx1425.worldcomment.bukkit.CommentManager;
import cn.zbx1425.worldcomment.bukkit.WorldCommentConfig;
import cn.zbx1425.worldcomment.bukkit.WorldCommentPlugin;
import cn.zbx1425.worldcomment.bukkit.protocol.CommentEntry;
import cn.zbx1425.worldcomment.bukkit.protocol.FriendlyByteBuf;
import cn.zbx1425.worldcomment.bukkit.protocol.Identifier;
import cn.zbx1425.worldcomment.bukkit.protocol.ProtocolEnums.MarkerUsage;
import cn.zbx1425.worldcomment.bukkit.protocol.ProtocolEnums.Visibility;
import cn.zbx1425.worldcomment.bukkit.util.ImageConvert;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Handles all C2S plugin-message channels from WorldComment mod clients and
 * sends the corresponding S2C replies. Byte layout is identical to the mod's
 * packet classes.
 */
public class MessageHandler implements PluginMessageListener {

    private static final Logger LOGGER = LoggerFactory.getLogger("Subnoteica");

    // Channel names
    public static final String CH_CLIENT_CONFIG = "worldcomment:client_config";
    public static final String CH_REQUEST_REGION = "worldcomment:request_region";
    public static final String CH_REGION_DATA = "worldcomment:region_data";
    public static final String CH_COLLECTION_REQUEST = "worldcomment:collection_request";
    public static final String CH_COLLECTION_DATA = "worldcomment:collection_data";
    public static final String CH_ENTRY_CREATE = "worldcomment:entry_create";
    public static final String CH_ENTRY_ACTION = "worldcomment:entry_action";
    public static final String CH_ENTRY_UPDATE = "worldcomment:entry_update";
    public static final String CH_IMAGE_UPLOAD = "worldcomment:image_upload";
    public static final String CH_IMAGE_DOWNLOAD = "worldcomment:image_download";
    public static final String CH_PRESIGN_REQUEST = "worldcomment:presign_request";
    public static final String CH_PRESIGN_RESPONSE = "worldcomment:presign_response";

    public static final int ACTION_DELETE = -1;
    public static final int ACTION_LIKE = 1;

    // Image upload limits (match the mod)
    public static final int IMAGE_MAX_SIZE = 10 * 1024 * 1024;
    public static final int IMAGE_CHUNK_SIZE = 28 * 1024;
    public static final String IMAGE_URL_PREFIX = "file://worldcomment/";
    public static final int IMAGE_MAX_WIDTH = 1920;
    public static final int THUMBNAIL_MAX_WIDTH = 256;

    private static final DateTimeFormatter FILE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final WorldCommentPlugin plugin;
    private final CommentManager manager;
    private final Path imageDir;

    // Chunked image upload reassembly: jobId -> collector
    private final Map<Long, ChunkCollector> uploadCollectors = new HashMap<>();

    public MessageHandler(WorldCommentPlugin plugin, CommentManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        this.imageDir = plugin.getDataFolder().toPath().resolve("images");
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        // Diagnostic: shows whether (and on which channel) a mod client is
        // actually talking to us. High-frequency channels (region polling,
        // image chunk transfer) stay at debug level; the rest are logged at
        // info.
        boolean highFrequency = channel.equals(CH_REQUEST_REGION)
                || channel.equals(CH_IMAGE_UPLOAD)
                || channel.equals(CH_IMAGE_DOWNLOAD);
        if (highFrequency) {
            LOGGER.debug("Packet from {} on {}", player.getName(), channel);
        } else {
            LOGGER.info("Packet from {} on {}", player.getName(), channel);
        }
        try {
            switch (channel) {
                case CH_REQUEST_REGION -> handleRegionRequest(player, message);
                case CH_COLLECTION_REQUEST -> handleCollectionRequest(player, message);
                case CH_ENTRY_CREATE -> handleEntryCreate(player, message);
                case CH_ENTRY_ACTION -> handleEntryAction(player, message);
                case CH_IMAGE_UPLOAD -> handleImageUpload(player, message);
                case CH_IMAGE_DOWNLOAD -> handleImageDownload(player, message);
                case CH_PRESIGN_REQUEST -> handlePreSignRequest(player);
                default -> { /* unknown channel */ }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to handle packet from {} on channel {}", player.getName(), channel, e);
        }
    }

    // ---- client_config (S2C, sent on join) ----

    public void sendClientConfig(Player target) {
        WorldCommentConfig config = plugin.getWorldCommentConfig();
        send(target, CH_CLIENT_CONFIG, buf -> {
            buf.writeUUID(manager.getWorldId());
            // uploader list: single local-storage uploader (same JSON the mod expects)
            buf.writeInt(1);
            buf.writeUtf("{\"service\":\"local\",\"uploaderId\":\"" + UUID.randomUUID() + "\"}");
            buf.writeEnum(config.allowMarkerUsage());
            buf.writeEnum(config.commentVisibilityCriteria());
            buf.writeEnum(config.markerVisibilityCriteria());
            buf.writeBoolean(config.imageGlobalKill());
            buf.writeBoolean(config.screenshotKeyTriggersComment());
            buf.writeBoolean(config.defaultCommentVisibilityPreference());
        });
    }

    // ---- request_region (C2S) -> region_data (S2C) ----

    private void handleRegionRequest(Player initiator, byte[] message) {
        if (!hasPerm(initiator, "worldcomment.view")) return;
        FriendlyByteBuf buf = wrap(message);
        Identifier level = buf.readIdentifier();
        int size = buf.readInt();
        Map<cn.zbx1425.worldcomment.bukkit.protocol.ChunkPos, List<CommentEntry>> results = new HashMap<>();
        for (int i = 0; i < size; i++) {
            cn.zbx1425.worldcomment.bukkit.protocol.ChunkPos request = buf.readChunkPos();
            results.put(request, manager.queryRegion(level, request));
        }
        send(initiator, CH_REGION_DATA, out -> {
            out.writeIdentifier(level);
            out.writeInt(results.size());
            for (Map.Entry<cn.zbx1425.worldcomment.bukkit.protocol.ChunkPos, List<CommentEntry>> entry : results.entrySet()) {
                out.writeChunkPos(entry.getKey());
                out.writeInt(entry.getValue().size());
                for (CommentEntry comment : entry.getValue()) {
                    comment.writePacket(out);
                }
            }
        });
    }

    // ---- collection_request (C2S) -> collection_data (S2C) ----

    private void handleCollectionRequest(Player initiator, byte[] message) {
        if (!hasPerm(initiator, "worldcomment.view")) return;
        FriendlyByteBuf buf = wrap(message);
        int requestType = buf.readInt();
        long nonce = buf.readLong();
        switch (requestType) {
            case 1 -> {
                UUID playerId = buf.readUUID();
                sendCollectionData(initiator, nonce, manager.queryPlayer(playerId));
            }
            case 2 -> {
                int offset = buf.readInt();
                int limit = buf.readInt();
                if (isAdmin(initiator) || limit <= 40) {
                    sendCollectionData(initiator, nonce, manager.queryLatest(offset, limit));
                } else {
                    sendCollectionData(initiator, nonce, List.of());
                }
            }
        }
    }

    private void sendCollectionData(Player target, long nonce, List<CommentEntry> data) {
        send(target, CH_COLLECTION_DATA, out -> {
            out.writeLong(nonce);
            out.writeInt(data.size());
            for (CommentEntry comment : data) {
                out.writeIdentifier(comment.level);
                comment.writePacket(out);
            }
        });
    }

    // ---- entry_create (C2S) -> insert + broadcast entry_update (S2C) ----

    private void handleEntryCreate(Player initiator, byte[] message) {
        if (!hasPerm(initiator, "worldcomment.comment.create")) return;
        FriendlyByteBuf buf = wrap(message);
        Identifier level = buf.readIdentifier();
        CommentEntry comment = CommentEntry.readPacket(level, buf);
        if (!comment.initiator.equals(initiator.getUniqueId())) {
            return; // spoofed owner
        }
        if (comment.message.length() > CommentEntry.MESSAGE_MAX_LENGTH) {
            return;
        }
        if (comment.message.startsWith("$SNCMD:") && !isAdmin(initiator)) {
            initiator.sendMessage("§cWorldComment: 服务器命令需要管理员权限");
            return; // server commands require admin
        }
        // If the comment carries an image but the player lacks image.upload
        // permission, drop the image and still create the text comment.
        if (!comment.imageUrl.isEmpty() && !hasPerm(initiator, "worldcomment.image.upload")) {
            initiator.sendMessage("§eWorldComment: 你没有上传图片的权限，已以纯文本形式发布评论");
            comment.imageUrl = "";
            comment.imageThumbUrl = "";
        }
        manager.insert(comment);
    }

    // ---- entry_action (C2S) -> update + broadcast entry_update (S2C) ----

    private void handleEntryAction(Player initiator, byte[] message) {
        FriendlyByteBuf buf = wrap(message);
        Identifier level = buf.readIdentifier();
        CommentEntry comment = CommentEntry.readPacket(level, buf);
        boolean isOwner = comment.initiator.equals(initiator.getUniqueId());
        if (comment.deleted) {
            // Delete action: owner needs comment.delete, others need delete.any
            if (!isOwner && !hasPerm(initiator, "worldcomment.comment.delete.any")) return;
            if (isOwner && !hasPerm(initiator, "worldcomment.comment.delete")) return;
        } else {
            // Like action
            if (!hasPerm(initiator, "worldcomment.comment.like")) return;
        }
        if (!isAdmin(initiator) && !isOwner) {
            initiator.sendMessage("§cWorldComment: 你只能操作自己的评论");
            return; // only the owner or an admin may like/delete
        }
        manager.update(comment);
    }

    // ---- image_upload (C2S): chunked reassembly -> save + reply (S2C) ----

    private void handleImageUpload(Player initiator, byte[] message) {
        // Parse jobId first so we can send a failure reply that makes the
        // client fall back to uploading without an image.
        FriendlyByteBuf buf = wrap(message);
        long jobId = buf.readLong();

        if (!hasPerm(initiator, "worldcomment.image.upload")) {
            sendImageUploadFailure(initiator, jobId, "你没有上传图片的权限，评论将以纯文本发送");
            return;
        }
        if (plugin.getWorldCommentConfig().imageGlobalKill()) {
            sendImageUploadFailure(initiator, jobId, "服务器已禁用图片上传，评论将以纯文本发送");
            return;
        }
        int totalSize = buf.readInt();
        if (totalSize > IMAGE_MAX_SIZE) {
            return;
        }
        long timestamp = buf.readLong();
        int chunkIndex = buf.readInt();
        int totalChunks = buf.readInt();
        int chunkSize = buf.readInt();
        byte[] chunkData = buf.readBytes(chunkSize);

        ChunkCollector collector;
        synchronized (uploadCollectors) {
            collector = uploadCollectors.computeIfAbsent(jobId,
                    k -> new ChunkCollector(totalSize, totalChunks));
        }
        int offset = chunkIndex * IMAGE_CHUNK_SIZE;
        if (collector.addChunk(chunkIndex, chunkData, offset)) {
            synchronized (uploadCollectors) {
                uploadCollectors.remove(jobId);
            }
            try {
                byte[] completeImageData = collector.getCompleteData();
                String baseFileName = Instant.ofEpochMilli(timestamp)
                        .atOffset(ZoneOffset.UTC).format(FILE_DATE_FORMAT)
                        + "-" + String.format("%016x", jobId) + "-" + initiator.getName();

                // Re-compress to the configured JPEG quality before storing
                // (default q90). Falls back to the original bytes if the image
                // cannot be decoded.
                int quality = plugin.getWorldCommentConfig().imageCompressionQuality();
                byte[] storedImageData = completeImageData;
                if (quality > 0) {
                    try {
                        byte[] compressed = ImageConvert.toJpegQuality(completeImageData, quality);
                        storedImageData = compressed;
                    } catch (IOException ex) {
                        LOGGER.warn("Image compression failed ({}B), storing original", completeImageData.length, ex);
                    }
                }

                Files.createDirectories(imageDir);
                String fullFileName = baseFileName + ".jpg";
                Files.write(imageDir.resolve(fullFileName), storedImageData);

                byte[] thumbData = ImageConvert.toJpegScaled(storedImageData, THUMBNAIL_MAX_WIDTH);
                String thumbFileName = baseFileName + ".thumb.jpg";
                Files.write(imageDir.resolve(thumbFileName), thumbData);

                send(initiator, CH_IMAGE_UPLOAD, out -> {
                    out.writeLong(jobId);
                    out.writeBoolean(true);
                    out.writeUtf(IMAGE_URL_PREFIX + fullFileName);
                    out.writeUtf(IMAGE_URL_PREFIX + thumbFileName);
                });
            } catch (IOException e) {
                LOGGER.error("Failed to save uploaded image", e);
                send(initiator, CH_IMAGE_UPLOAD, out -> {
                    out.writeLong(jobId);
                    out.writeBoolean(false);
                    out.writeUtf(e.toString());
                });
            }
        }
    }

    // ---- image_download (C2S): serve image file chunked (S2C) ----

    private void handleImageDownload(Player initiator, byte[] message) {
        if (!hasPerm(initiator, "worldcomment.image.download")) return;
        FriendlyByteBuf buf = wrap(message);
        String fileName = buf.readUtf();

        Path imageFile = imageDir.resolve(fileName).normalize();
        if (!imageFile.startsWith(imageDir)) {
            LOGGER.warn("Rejected path traversal: {}", fileName);
            sendImageDownloadNotFound(initiator, fileName);
            return;
        }
        if (!Files.exists(imageFile)) {
            sendImageDownloadNotFound(initiator, fileName);
            return;
        }
        try {
            byte[] imageData = Files.readAllBytes(imageFile);
            int totalChunks = (imageData.length + IMAGE_CHUNK_SIZE - 1) / IMAGE_CHUNK_SIZE;
            for (int i = 0; i < totalChunks; i++) {
                final int chunkIndex = i;
                final int chunkLength = Math.min(IMAGE_CHUNK_SIZE, imageData.length - i * IMAGE_CHUNK_SIZE);
                byte[] chunk = Arrays.copyOfRange(imageData, i * IMAGE_CHUNK_SIZE, i * IMAGE_CHUNK_SIZE + chunkLength);
                send(initiator, CH_IMAGE_DOWNLOAD, out -> {
                    out.writeUtf(fileName);
                    out.writeInt(imageData.length);
                    out.writeInt(chunkIndex);
                    out.writeInt(totalChunks);
                    out.writeInt(chunk.length);
                    out.writeBytes(chunk);
                });
            }
        } catch (IOException e) {
            LOGGER.error("Failed to read image file {}", fileName, e);
        }
    }

    private void sendImageUploadFailure(Player target, long jobId, String reason) {
        send(target, CH_IMAGE_UPLOAD, out -> {
            out.writeLong(jobId);
            out.writeBoolean(false);
            out.writeUtf(reason);
        });
        target.sendMessage("§cWorldComment: " + reason);
    }

    private void sendImageDownloadNotFound(Player target, String fileName) {
        send(target, CH_IMAGE_DOWNLOAD, out -> {
            out.writeUtf(fileName);
            out.writeInt(0); // total size 0 = not found
            out.writeInt(0);
            out.writeInt(1);
            out.writeInt(0);
        });
    }

    // ---- presign_request (C2S): no S3 uploader configured -> reject ----

    private void handlePreSignRequest(Player initiator) {
        // The plugin serves images via local storage; S3 presigning is not
        // supported, so reply with an error to the client.
        send(initiator, CH_PRESIGN_RESPONSE, out -> {
            out.writeLong(0L);
            out.writeBoolean(false);
            out.writeUtf("S3 presigning is not supported on this server");
        });
    }

    // ---- helpers ----

    private boolean isAdmin(Player player) {
        return player.hasPermission("worldcomment.admin") || player.isOp();
    }

    /** Check a permission node; notify the player and log a denial if absent. */
    private boolean hasPerm(Player player, String node) {
        if (player.hasPermission(node)) {
            return true;
        }
        LOGGER.info("Denied {} (missing {})", player.getName(), node);
        player.sendMessage("§cWorldComment: 你没有权限执行此操作（需要 " + node + "）");
        return false;
    }

    private static FriendlyByteBuf wrap(byte[] data) {
        return new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
    }

    private void send(Player target, String channel, Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        writer.accept(buf);
        target.sendPluginMessage(plugin, channel, buf.toArray());
    }

    /** Reassembles chunked image uploads (28KB chunks). */
    private static class ChunkCollector {
        private final byte[] completeData;
        private int receivedChunks = 0;
        private final int totalChunks;

        ChunkCollector(int totalSize, int totalChunks) {
            this.completeData = new byte[totalSize];
            this.totalChunks = totalChunks;
        }

        boolean addChunk(int chunkIndex, byte[] chunkData, int offset) {
            System.arraycopy(chunkData, 0, completeData, offset, chunkData.length);
            receivedChunks++;
            return receivedChunks == totalChunks;
        }

        byte[] getCompleteData() {
            return completeData;
        }
    }
}
