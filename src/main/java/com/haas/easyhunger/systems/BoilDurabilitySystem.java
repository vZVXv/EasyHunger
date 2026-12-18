package com.haas.easyhunger.systems;

import com.hypixel.hytale.builtin.crafting.component.ProcessingBenchBlock;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.SystemGroup;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.Collections;
import java.util.WeakHashMap;

/**
 * Preserves the exact remaining sips (durability) of EasyHunger water containers
 * when boiling dirty/salt water in Campfire or Furnace processing benches.
 */
public class BoilDurabilitySystem extends EntityTickingSystem<ChunkStore> {

    private static class SlotSnap {
        final String containerKind; // "Odre" or "WaterBowl"
        final boolean dirty;
        final boolean clean;
        final double durability;
        final double maxDurability;

        SlotSnap(String containerKind, boolean dirty, boolean clean, double durability, double maxDurability) {
            this.containerKind = containerKind;
            this.dirty = dirty;
            this.clean = clean;
            this.durability = durability;
            this.maxDurability = maxDurability;
        }
    }

    private static class PendingBoil {
        final String containerKind;
        final double durability;
        final long expireTick;

        PendingBoil(String containerKind, double durability, long expireTick) {
            this.containerKind = containerKind;
            this.durability = durability;
            this.expireTick = expireTick;
        }
    }

    private static class BenchTracker {
        SlotSnap[] prevInputs;
        SlotSnap[] prevOutputs;
        final Deque<PendingBoil> pending = new ArrayDeque<>();
        long tick = 0L;
    }

    private final Map<ProcessingBenchBlock, BenchTracker> trackers = Collections.synchronizedMap(new WeakHashMap<>());

    @Nullable
    @Override
    public SystemGroup<ChunkStore> getGroup() {
        return null;
    }

    @Nonnull
    @Override
    public Query<ChunkStore> getQuery() {
        return Query.and(ProcessingBenchBlock.getComponentType());
    }

    @Override
    public void tick(
            float dt,
            int index,
            @Nonnull ArchetypeChunk<ChunkStore> archetypeChunk,
            @Nonnull Store<ChunkStore> store,
            @Nonnull CommandBuffer<ChunkStore> commandBuffer
    ) {
        ProcessingBenchBlock bench = archetypeChunk.getComponent(index, ProcessingBenchBlock.getComponentType());
        if (bench == null) return;

        ItemContainer input = bench.getInputContainer();
        ItemContainer output = bench.getOutputContainer();
        if (input == null || output == null) return;

        short inCap = input.getCapacity();
        short outCap = output.getCapacity();
        if (inCap <= 0 || outCap <= 0) return;

        BenchTracker tracker = trackers.computeIfAbsent(bench, k -> new BenchTracker());
        tracker.tick++;

        if (tracker.prevInputs == null || tracker.prevInputs.length != inCap) {
            tracker.prevInputs = new SlotSnap[inCap];
            for (short s = 0; s < inCap; s++) {
                tracker.prevInputs[s] = inspect(input.getItemStack(s));
            }
            tracker.prevOutputs = new SlotSnap[outCap];
            for (short s = 0; s < outCap; s++) {
                tracker.prevOutputs[s] = inspect(output.getItemStack(s));
            }
            return;
        }

        if (tracker.prevOutputs == null || tracker.prevOutputs.length != outCap) {
            tracker.prevOutputs = new SlotSnap[outCap];
            for (short s = 0; s < outCap; s++) {
                tracker.prevOutputs[s] = inspect(output.getItemStack(s));
            }
        }

        // Expire stale pending entries (e.g. player manually removed dirty container from input)
        while (!tracker.pending.isEmpty() && tracker.pending.peekFirst().expireTick < tracker.tick) {
            tracker.pending.pollFirst();
        }

        // 1. Detect dirty water containers consumed from input slots
        for (short s = 0; s < inCap; s++) {
            SlotSnap prev = tracker.prevInputs[s];
            SlotSnap cur = inspect(input.getItemStack(s));

            if (prev != null && prev.dirty) {
                boolean disappeared = (cur == null)
                        || !cur.dirty
                        || !prev.containerKind.equals(cur.containerKind)
                        || Math.abs(prev.durability - cur.durability) > 0.001;
                if (disappeared) {
                    tracker.pending.addLast(new PendingBoil(prev.containerKind, prev.durability, tracker.tick + 4L));
                }
            }

            tracker.prevInputs[s] = cur;
        }

        // 2. Detect newly created boiled water containers in output slots and transfer exact durability
        for (short s = 0; s < outCap; s++) {
            SlotSnap prev = tracker.prevOutputs[s];
            ItemStack curStack = output.getItemStack(s);
            SlotSnap cur = inspect(curStack);

            if (cur != null && cur.clean && !tracker.pending.isEmpty()) {
                boolean newlyAppeared = (prev == null)
                        || !prev.clean
                        || !cur.containerKind.equals(prev.containerKind)
                        || (cur.durability > prev.durability + 0.001);

                if (newlyAppeared) {
                    PendingBoil match = pollPending(tracker.pending, cur.containerKind);
                    if (match != null && match.durability > 0.0 && match.durability < cur.durability - 0.001) {
                        ItemStack adjusted = curStack.withDurability(match.durability);
                        output.setItemStackForSlot(s, adjusted, false);
                        cur = new SlotSnap(cur.containerKind, false, true, match.durability, cur.maxDurability);
                    }
                }
            }

            tracker.prevOutputs[s] = cur;
        }
    }

    @Nullable
    private PendingBoil pollPending(Deque<PendingBoil> pending, String kind) {
        Iterator<PendingBoil> it = pending.iterator();
        while (it.hasNext()) {
            PendingBoil p = it.next();
            if (kind.equals(p.containerKind)) {
                it.remove();
                return p;
            }
        }
        return null;
    }

    @Nullable
    private SlotSnap inspect(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        String id = stack.getItemId();
        if (id == null) return null;

        String kind;
        if (id.contains("EasyHunger_Odre_Empty_State_Filled_")) {
            kind = "Odre";
        } else if (id.contains("EasyHunger_WaterBowl_Empty_State_Filled_")) {
            kind = "WaterBowl";
        } else {
            return null;
        }

        boolean clean = id.endsWith("_State_Filled_Water");
        boolean dirty = id.endsWith("_State_Filled_River")
                || id.endsWith("_State_Filled_Murky")
                || id.endsWith("_State_Filled_Swamp")
                || id.endsWith("_State_Filled_Salt");

        if (!clean && !dirty) return null;
        return new SlotSnap(kind, dirty, clean, stack.getDurability(), stack.getMaxDurability());
    }
}