package cn.zbx1425.worldcomment.bukkit.storage;

import cn.zbx1425.worldcomment.bukkit.protocol.BlockPos;
import cn.zbx1425.worldcomment.bukkit.protocol.ChunkPos;
import cn.zbx1425.worldcomment.bukkit.protocol.CommentEntry;
import cn.zbx1425.worldcomment.bukkit.protocol.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the SQLite store persists and queries comments correctly.
 */
class SqliteCommentStoreTest {

    private static final Identifier LEVEL = Identifier.of("minecraft", "overworld");
    private static final UUID PLAYER_A = UUID.randomUUID();

    private Path dbFile;
    private SqliteCommentStore store;

    @BeforeEach
    void setUp() throws Exception {
        Path dir = Files.createTempDirectory("wc-test-");
        dbFile = dir.resolve("test.db");
        store = new SqliteCommentStore(dbFile);
    }

    @AfterEach
    void tearDown() {
        if (store != null) {
            store.close();
        }
    }

    private CommentEntry makeEntry(String msg, int x, int z) {
        CommentEntry e = CommentEntry.newEntry(PLAYER_A, "P", LEVEL, new BlockPos(x, 64, z), 0, msg);
        return e;
    }

    @Test
    void insertAndQueryRegion() {
        CommentEntry e1 = makeEntry("one", 10, 10);
        CommentEntry e2 = makeEntry("two", 90, 90);
        store.insert(e1);
        store.insert(e2);

        List<CommentEntry> regionA0 = store.queryRegion(LEVEL, new ChunkPos(0, 0));
        assertEquals(1, regionA0.size());
        assertEquals("one", regionA0.get(0).message);

        List<CommentEntry> regionA1 = store.queryRegion(LEVEL, new ChunkPos(1, 1));
        assertEquals(1, regionA1.size());
        assertEquals("two", regionA1.get(0).message);
    }

    @Test
    void queryLatestOrdersByTimestampDesc() throws InterruptedException {
        store.insert(makeEntry("old", 10, 10));
        Thread.sleep(5);
        store.insert(makeEntry("new", 11, 11));

        List<CommentEntry> latest = store.queryLatest(0, 10);
        assertEquals(2, latest.size());
        assertEquals("new", latest.get(0).message);
        assertEquals("old", latest.get(1).message);
    }

    @Test
    void queryPlayer() {
        store.insert(makeEntry("one", 10, 10));
        store.insert(makeEntry("two", 11, 11));
        assertEquals(2, store.queryPlayer(PLAYER_A).size());
        assertEquals(0, store.queryPlayer(UUID.randomUUID()).size());
    }

    @Test
    void updatePatchesLikeAndDeleted() {
        CommentEntry e = makeEntry("hello", 10, 10);
        store.insert(e);

        e.like = 7;
        store.update(e);

        CommentEntry reloaded = store.queryLatest(0, 10).get(0);
        assertEquals(7, reloaded.like);
        assertEquals("hello", reloaded.message);

        e.deleted = true;
        store.update(e);
        assertTrue(store.queryLatest(0, 10).isEmpty());
    }

    @Test
    void worldIdIsStable() {
        UUID first = store.getWorldId();
        UUID second = store.getWorldId();
        assertEquals(first, second);
    }

    @Test
    void dataSurvivesReopen() throws Exception {
        store.insert(makeEntry("persisted", 10, 10));
        store.close();
        store = null;

        SqliteCommentStore reopened = new SqliteCommentStore(dbFile);
        List<CommentEntry> entries = reopened.queryLatest(0, 10);
        assertEquals(1, entries.size());
        assertEquals("persisted", entries.get(0).message);
        reopened.close();
    }

    @Test
    void queryFilteredByPlayerTimeAndBounds() {
        CommentEntry e1 = makeEntry("alice-near", 100, 100);
        e1.initiator = PLAYER_A;
        CommentEntry e2 = makeEntry("alice-far", 5000, 5000);
        e2.initiator = PLAYER_A;
        store.insert(e1);
        store.insert(e2);
        store.insert(makeEntry("other", 100, 100)); // PLAYER_A by makeEntry

        // By player only
        List<CommentEntry> byPlayer = store.queryFiltered(PLAYER_A, null, null, null, null, null, null, null, null);
        assertEquals(3, byPlayer.size());

        // By player + bounding box
        List<CommentEntry> byPlayerBox = store.queryFiltered(
                PLAYER_A, null, null, null, 0, 500, 0, 500, null);
        assertEquals(2, byPlayerBox.size());

        // By time window (last 1s should include all three inserted now)
        long now = System.currentTimeMillis();
        List<CommentEntry> byTime = store.queryFiltered(
                null, now - 1000, now, null, null, null, null, null, null);
        assertEquals(3, byTime.size());
    }

    @Test
    void queryFilteredDeletedOnly() {
        CommentEntry e1 = makeEntry("live", 10, 10);
        CommentEntry e2 = makeEntry("gone", 11, 11);
        store.insert(e1);
        store.insert(e2);

        e2.deleted = true;
        store.update(e2);

        assertEquals(1, store.queryFiltered(null, null, null, null, null, null, null, null, Boolean.TRUE).size());
        assertEquals(1, store.queryFiltered(null, null, null, null, null, null, null, null, Boolean.FALSE).size());
        assertEquals(2, store.queryFiltered(null, null, null, null, null, null, null, null, null).size());
    }

    @Test
    void updateDeletedFlagBulk() {
        CommentEntry e1 = makeEntry("one", 10, 10);
        CommentEntry e2 = makeEntry("two", 11, 11);
        store.insert(e1);
        store.insert(e2);

        store.updateDeletedFlag(List.of(e1, e2), true);
        assertEquals(0, store.queryLatest(0, 100).size());
        assertEquals(2, store.queryFiltered(null, null, null, null, null, null, null, null, Boolean.TRUE).size());

        store.updateDeletedFlag(List.of(e1, e2), false);
        assertEquals(2, store.queryLatest(0, 100).size());
    }
}
