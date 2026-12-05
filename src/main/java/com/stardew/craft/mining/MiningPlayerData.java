package com.stardew.craft.mining;

import net.minecraft.nbt.CompoundTag;

/**
 * 玩家矿井数据 - 记录当前层数和最深到达层数
 */
public class MiningPlayerData {
    
    private int currentFloor = 0;  // 当前所在层数（0=大厅）
    private int maxFloorReached = 0;  // 最深到达的层数
    private int timesReachedMineBottom;
    
    public MiningPlayerData() {
        this.currentFloor = 0;
        this.maxFloorReached = 0;
    }
    
    /**
     * 获取当前层数
     */
    public int getCurrentFloor() {
        return currentFloor;
    }
    
    /**
     * 设置当前层数
     */
    public void setCurrentFloor(int floor) {
        setCurrentFloor(floor, true);
    }

    public void setCurrentFloor(int floor, boolean recordPersonalDepth) {
        this.currentFloor = floor;
        if (recordPersonalDepth && floor > maxFloorReached) {
            this.maxFloorReached = floor;
        }
    }
    
    /**
     * 获取最深到达层数
     */
    public int getMaxFloorReached() {
        return maxFloorReached;
    }

    public int timesReachedMineBottom() {
        return timesReachedMineBottom;
    }

    void recordMineBottomVisit() {
        timesReachedMineBottom++;
    }

    /**
     * 保存到 NBT
     */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("currentFloor", currentFloor);
        tag.putInt("timesReachedMineBottom", timesReachedMineBottom);
        tag.putInt("maxFloorReached", maxFloorReached);
        return tag;
    }
    
    /**
     * 从 NBT 加载
     */
    public void load(CompoundTag tag) {
        this.currentFloor = tag.getInt("currentFloor");
        this.maxFloorReached = tag.getInt("maxFloorReached");
        this.timesReachedMineBottom = tag.contains("timesReachedMineBottom") ? tag.getInt("timesReachedMineBottom")
                : maxFloorReached >= 120 ? 1 : 0;
    }
    
    /**
     * 从 NBT 创建
     */
    public static MiningPlayerData fromNBT(CompoundTag tag) {
        MiningPlayerData data = new MiningPlayerData();
        data.load(tag);
        return data;
    }
}
