package com.stardew.craft.npc.animation;

/** Shipped native Sam activities; the same aliases are accepted by schedules and scripted actors. */
public enum SamActivity {
    GUITAR("guitar"), GAMEBOY("gameboy"), SKATEBOARD("skateboard"), SWEEP("sweep"), SIT("sit"), SLEEP("sleep"), POOL("pool");

    private final String name;
    private final String asset;
    private final String playClip;
    private final String holdClip;
    SamActivity(String name) {
        this.name=name;
        this.asset="sam_"+name;
        this.playClip="animation.sam."+name+"_play";
        this.holdClip="animation.sam."+name+"_hold";
    }
    public String asset() { return asset; }
    public String playClip() { return playClip; }
    public String holdClip() { return holdClip; }
    public String scriptClip(String request) {
        return request.startsWith("animation.sam.") ? request : playClip();
    }
    public boolean supported() { return this == SIT || this == SLEEP; }
    public int enterTicks() { return this == SLEEP ? 104 : this == SIT ? 32 : 16; }
    public int exitTicks() { return this == SLEEP ? 108 : this == SIT ? 32 : 16; }
    public String enterClip() { return "animation.sam."+name+"_enter"+(this == SLEEP ? "_full" : ""); }
    public String exitClip() { return "animation.sam."+name+"_exit"+(this == SLEEP ? "_full" : ""); }
    /**
     * NPC ticks ask this several times each; the table holds the same answers as the ordered scan:
     * the legacy aliases first, then the first activity whose asset, play or hold clip matches.
     */
    private static final java.util.Map<String,SamActivity> BY_ANIMATION;
    static {
        var table=new java.util.HashMap<String,SamActivity>();
        table.put("sam_skateboarding",SKATEBOARD);
        table.put("animation.sam.skateboard_street",SKATEBOARD);
        table.put("animation.sam.skateboard_loose",SKATEBOARD);
        table.put("sam_work",SWEEP);
        for(var action:values()) {
            table.putIfAbsent(action.asset,action);
            table.putIfAbsent(action.playClip,action);
            table.putIfAbsent(action.holdClip,action);
        }
        BY_ANIMATION=java.util.Collections.unmodifiableMap(table);
    }
    public static SamActivity fromAnimation(String name) {
        return name == null ? null : BY_ANIMATION.get(name);
    }
}
