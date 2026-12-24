package dev.creategmf.optimization.occlusion;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

import dev.creategmf.config.GmfConfig;
import dev.creategmf.integration.ModCompatibilityDetector;
import dev.creategmf.integration.SableAnimationPositions;
import dev.engine_room.flywheel.api.visualization.VisualManager;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Client-only visual hand-off adapted from Create: Nowheel.
 *
 * <p>Copyright (c) 2026 Lap2ka, MIT License. See
 * {@code META-INF/THIRD_PARTY_NOTICES.md} in the distributed JAR.</p>
 *
 * <p>Entity Culling decides whether an object is hidden. GMF only mirrors the
 * resulting transition into Flywheel's block-entity visual queue; it never
 * raycasts, changes a kinetic network, or changes a block entity tick.</p>
 */
public final class CreateOcclusionController {
    private static final Map<BlockEntity, Boolean> TRACKED_CULLED = new IdentityHashMap<>();
    private static final VisualInbox<Level, BlockEntity> INBOX = new VisualInbox<>();
    private static ClientLevel activeLevel;
    private static long visualRemovals;
    private static long visualRestores;
    private static long stateChanges;
    private static final LongAdder creationSkips = new LongAdder();
    private static boolean wasActive;
    private static boolean hadManager;
    private static int reconciliationTicks;

    private CreateOcclusionController() {
    }

    /** Returns true only when this mod, not Nowheel, owns the visual queue. */
    public static boolean isActive() {
        return GmfConfig.SPEC.isLoaded()
                && GmfConfig.CLIENT.enabled.get()
                && GmfConfig.CLIENT.createOcclusionCulling.get()
                && EntityCullingBridge.isAvailable()
                && !ModCompatibilityDetector.hasNowheel();
    }

    public static boolean shouldRejectVisualCreation(BlockEntity blockEntity) {
        if (!isLiveClient(blockEntity) || !isCreateBlockEntity(blockEntity)
                || !isActive() || SableAnimationPositions.isInstalled()
                || !EntityCullingBridge.isCulled(blockEntity)) {
            return false;
        }
        if (!INBOX.offer(blockEntity.getLevel(), blockEntity, true)) return false;
        creationSkips.increment();
        return true;
    }

    /**
     * Makes Flywheel-only Create visuals visible to Entity Culling's scan.
     *
     * <p>Many Create block entities intentionally have no vanilla
     * {@code BlockEntityRenderer}: Flywheel owns their visual entirely. Entity
     * Culling normally skips such objects before it can set their cull state.
     * The optional CullTask mixin supplies a no-op renderer only for this
     * visibility test; it never renders a second copy of the mechanism.</p>
     */
    public static boolean shouldExposeToEntityCulling(BlockEntity blockEntity) {
        return isActive() && isLiveClient(blockEntity) && isCreateBlockEntity(blockEntity);
    }

    /** Called only by Entity Culling's own state transition hook. */
    public static void onCullChanged(BlockEntity blockEntity) {
        if (isLiveClient(blockEntity) && isCreateBlockEntity(blockEntity) && isActive()) {
            INBOX.offer(blockEntity.getLevel(), blockEntity, false);
        }
    }

    public static void forget(BlockEntity blockEntity) {
        if (blockEntity.getLevel() instanceof ClientLevel level
                && blockEntity.getClass().getName().startsWith("com.simibubi.create.")) {
            INBOX.offer(level, blockEntity, false);
        }
    }

    public static void onConfigurationChanged() {
        onClientTick();
    }

    public static void onClientTick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread()) return;
        ClientLevel current = minecraft.level;
        if (current != activeLevel) changeWorld(current);
        boolean active = current != null && isActive();
        VisualManager<BlockEntity> visuals = active || !TRACKED_CULLED.isEmpty() ? visualManager(current) : null;
        if (visuals != null && !hadManager) {
            // A rejected creation must be reconsidered even when its cull state
            // didn't send another callback while the manager was unavailable.
            for (BlockEntity block : TRACKED_CULLED.keySet()) INBOX.offer(current, block, false);
        }
        if (active && visuals != null && (!wasActive || !hadManager)) refreshLoadedCreateBlockEntities();
        wasActive = active && visuals != null && minecraft.player != null;
        hadManager = visuals != null;
        if (active && visuals != null && !TRACKED_CULLED.isEmpty() && ++reconciliationTicks >= 20) {
            reconciliationTicks = 0;
            // A provider can disable culling or mark an object force-visible
            // without calling setCulled on that object. Revisit only hidden ones.
            for (BlockEntity block : TRACKED_CULLED.keySet()) {
                if (!EntityCullingBridge.isCulled(block)) INBOX.offer(current, block, false);
            }
        }
        for (var event : INBOX.drain().entrySet()) {
            BlockEntity block = event.getKey();
            if (!isInstalled(current, block)) {
                TRACKED_CULLED.remove(block);
                continue;
            }
            if (event.getValue()) TRACKED_CULLED.putIfAbsent(block, false);
            if (visuals == null && !TRACKED_CULLED.containsKey(block)) continue;
            if (active && EntityCullingBridge.isCulled(block) && SableAnimationPositions.mayUseWorldOcclusion(block)) {
                if (visuals != null && !Boolean.TRUE.equals(TRACKED_CULLED.put(block, true))) {
                    visuals.queueRemove(block);
                    visualRemovals++;
                    stateChanges++;
                }
            } else if (visuals != null && TRACKED_CULLED.remove(block) != null) {
                visuals.queueAdd(block);
                visualRestores++;
                stateChanges++;
            }
        }
        if (!active && visuals != null) {
            for (BlockEntity block : TRACKED_CULLED.keySet()) {
                if (isInstalled(current, block)) {
                    visuals.queueAdd(block);
                    visualRestores++;
                }
            }
            TRACKED_CULLED.clear();
        }
    }

    public static Snapshot snapshot() {
        // Developer reports are snapshotted from the client thread before I/O.
        boolean available = EntityCullingBridge.isAvailable();
        boolean nowheel = ModCompatibilityDetector.hasNowheel();
        return new Snapshot(activeLevel != null && isActive(), available, nowheel,
                nowheel ? "nowheel" : available ? "entityculling" : "none",
                TRACKED_CULLED.size(), visualRemovals, visualRestores, stateChanges, creationSkips.sum(), INBOX.size());
    }

    public static void onWorldUnload(ClientLevel level) {
        if (level == activeLevel) changeWorld(null);
    }

    private static void changeWorld(ClientLevel next) {
        INBOX.changeWorld(next);
        TRACKED_CULLED.clear();
        activeLevel = next;
        wasActive = false;
        hadManager = false;
        reconciliationTicks = 0;
    }

    private static boolean isInstalled(ClientLevel current, BlockEntity block) {
        if (current == null || !isLiveClient(block) || block.getLevel() != current) return false;
        var pos = block.getBlockPos();
        int x = pos.getX() >> 4;
        int z = pos.getZ() >> 4;
        return current.hasChunk(x, z) && current.getChunk(x, z).getBlockEntities().get(pos) == block;
    }

    private static boolean isLiveClient(BlockEntity block) {
        return block != null && block.getLevel() instanceof ClientLevel && !block.isRemoved();
    }

    private static void refreshLoadedCreateBlockEntities() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) return;
        int radius = Math.max(2, minecraft.options.getEffectiveRenderDistance());
        int centerX = minecraft.player.chunkPosition().x;
        int centerZ = minecraft.player.chunkPosition().z;
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                if (!level.hasChunk(x, z)) continue;
                for (BlockEntity blockEntity : level.getChunk(x, z).getBlockEntities().values()) {
                    if (!isCreateBlockEntity(blockEntity)) continue;
                    if (EntityCullingBridge.isCulled(blockEntity)) onCullChanged(blockEntity);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static VisualManager<BlockEntity> visualManager(Level level) {
        if (level == null) return null;
        VisualizationManager manager = VisualizationManager.get(level);
        return manager == null ? null : (VisualManager<BlockEntity>) manager.blockEntities();
    }

    private static boolean isCreateBlockEntity(BlockEntity blockEntity) {
        return blockEntity != null && blockEntity.getClass().getName().startsWith("com.simibubi.create.")
                && VisualizationHelper.canVisualize(blockEntity);
    }

    public record Snapshot(boolean active, boolean entityCullingAvailable, boolean nowheelDetected, String provider,
            int tracked, long visualRemovals, long visualRestores, long stateChanges,
            long creationSkips, int pending) {
    }
}
