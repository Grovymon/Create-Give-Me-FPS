package dev.creategmf.optimization.occlusion;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class VisualInboxTest {
    @Test
    void coalescesByIdentityWithoutLosingARejectedCreation() {
        var inbox = new VisualInbox<Object, String>();
        Object world = new Object();
        String oldBlock = new String("same position");
        String newBlock = new String("same position");
        inbox.changeWorld(world);
        assertTrue(inbox.offer(world, oldBlock, false));
        assertTrue(inbox.offer(world, oldBlock, true));
        assertTrue(inbox.offer(world, oldBlock, false));
        assertTrue(inbox.offer(world, newBlock, false));
        var batch = inbox.drain();
        assertEquals(2, batch.size());
        assertEquals(Boolean.TRUE, batch.get(oldBlock));
        assertEquals(Boolean.FALSE, batch.get(newBlock));
        assertTrue(inbox.offer(world, oldBlock, false));
        assertEquals(Boolean.FALSE, inbox.drain().get(oldBlock));
        assertEquals(Boolean.TRUE, batch.get(oldBlock));
    }

    @Test
    void rejectsLateEventsFromAnUnloadedWorld() {
        var inbox = new VisualInbox<Object, Object>();
        Object oldWorld = new Object(), newWorld = new Object(), block = new Object();
        assertFalse(inbox.offer(oldWorld, block, true));
        inbox.changeWorld(oldWorld);
        assertTrue(inbox.offer(oldWorld, block, true));
        inbox.changeWorld(null);
        assertEquals(0, inbox.size());
        assertFalse(inbox.offer(oldWorld, block, true));
        inbox.changeWorld(newWorld);
        assertFalse(inbox.offer(oldWorld, block, false));
        assertTrue(inbox.offer(newWorld, block, false));
        assertEquals(Boolean.FALSE, inbox.drain().get(block));
    }

    @Test
    void concurrentProducersMergeIntoOneBatch() throws Exception {
        var inbox = new VisualInbox<Object, Object>();
        Object world = new Object(), shared = new Object();
        var start = new CountDownLatch(1);
        inbox.changeWorld(world);
        var pool = Executors.newFixedThreadPool(4);
        try {
            var jobs = new ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 4; i++) {
                boolean rejected = i == 0;
                jobs.add(pool.submit(() -> {
                    start.await();
                    inbox.offer(world, new Object(), false);
                    for (int j = 0; j < 1_000; j++) inbox.offer(world, shared, rejected);
                    return null;
                }));
            }
            start.countDown();
            for (var job : jobs) job.get();
        } finally {
            pool.shutdownNow();
        }
        var batch = inbox.drain();
        assertEquals(5, batch.size());
        assertEquals(Boolean.TRUE, batch.get(shared));
        assertEquals(0, inbox.size());
    }
}
