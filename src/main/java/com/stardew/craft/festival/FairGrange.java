package com.stardew.craft.festival;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;

import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.Map;

/** One farm's exhibits and the score Lewis recorded when he started his tour. */
public final class FairGrange {
    public final UUID farm;
    public final int day;
    public final boolean debug;
    public final SimpleContainer exhibits = new SimpleContainer(9);
    boolean opened;
    int score = Integer.MIN_VALUE;
    final Map<UUID, Integer> personalScores = new LinkedHashMap<>();
    int nextStop = -1;
    long waitUntil;

    public FairGrange(UUID farm, int day, boolean debug) {
        this.farm = farm;
        this.day = day;
        this.debug = debug;
    }

    public CompoundTag save(HolderLookup.Provider provider) {
        var tag = new CompoundTag();
        tag.putUUID("Farm", farm);
        tag.putInt("Day", day);
        tag.putBoolean("Debug", debug);
        tag.putBoolean("Opened", opened);
        tag.putInt("Score", score);
        tag.putInt("NextStop", nextStop);
        tag.putLong("WaitUntil", waitUntil);
        var scores = new net.minecraft.nbt.ListTag();
        personalScores.forEach((viewer, points) -> {
            var row = new CompoundTag();
            row.putUUID("Viewer", viewer);
            row.putInt("Points", points);
            scores.add(row);
        });
        tag.put("PersonalScores", scores);
        ContainerHelper.saveAllItems(tag, com.stardew.craft.port.PortItemStacks.items(exhibits));
        return tag;
    }

    public static FairGrange load(CompoundTag tag, HolderLookup.Provider provider) {
        var display = new FairGrange(tag.getUUID("Farm"), tag.getInt("Day"), tag.getBoolean("Debug"));
        ContainerHelper.loadAllItems(tag, com.stardew.craft.port.PortItemStacks.items(display.exhibits));
        for (var raw : tag.getList("PersonalScores", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            if (row.hasUUID("Viewer")) display.personalScores.put(row.getUUID("Viewer"), row.getInt("Points"));
        }
        display.opened = tag.getBoolean("Opened");
        display.score = tag.getInt("Score");
        display.nextStop = tag.getInt("NextStop");
        display.waitUntil = tag.getLong("WaitUntil");
        return display;
    }

    int scoreFor(UUID viewer) { return personalScores.getOrDefault(viewer, score); }

    public boolean beingJudged() { return nextStop >= 0; }
}
