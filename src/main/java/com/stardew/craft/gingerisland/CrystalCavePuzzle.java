package com.stardew.craft.gingerisland;

import java.util.function.IntUnaryOperator;

/** IslandWestCave1's sequence rules. Times are milliseconds, independent of client frame rate. */
public final class CrystalCavePuzzle {
    public enum Phase { IDLE, INTRO, PLAY, INPUT, SUCCESS, OUTRO, COMPLETE }
    public interface Effects {
        void note(int index);
        void failed();
        void roundPassed(boolean finalRound);
        void completed();
    }
    private Phase phase=Phase.IDLE;
    private int difficulty=2, failures, input, playback;
    private int[] sequence=new int[0];
    private double deadline, nextNote, successSound=-1;

    public Phase phase() { return phase; }
    public int difficulty() { return difficulty; }
    public int failures() { return failures; }
    public void restoreFailures(int count) { failures=com.stardew.craft.port.PortJava.clamp(count,0,8); }
    public int inputIndex() { return input; }
    public int[] sequence() { return sequence.clone(); }
    public boolean running() { return phase!=Phase.IDLE && phase!=Phase.COMPLETE; }
    public void reset() { phase=Phase.IDLE;input=playback=0;sequence=new int[0];successSound=-1; }
    public void restoreCompleted() { reset();phase=Phase.COMPLETE; }
    public boolean start(double now) {
        if(phase!=Phase.IDLE) return false;
        difficulty=2;input=playback=0;sequence=new int[0];successSound=-1;
        phase=Phase.INTRO;deadline=now+1200;return true;
    }
    public boolean enter(int index,double now,Effects effects) {
        if(index<0 || index>=5 || (phase!=Phase.INPUT && phase!=Phase.IDLE && phase!=Phase.OUTRO && phase!=Phase.COMPLETE)) return false;
        if(phase==Phase.INPUT) {
            if(sequence[input]!=index) {
                reset();failures=Math.min(8,failures+1);effects.failed();return true;
            }
            if(++input==sequence.length) {
                phase=Phase.SUCCESS;deadline=now+2000;successSound=now+500;
            }
        }
        effects.note(index);return true;
    }
    public void tick(double now,IntUnaryOperator random,Effects effects) {
        if(successSound>=0 && now>=successSound) {
            successSound=-1;effects.roundPassed(difficulty==7);
        }
        if((phase==Phase.INTRO || phase==Phase.SUCCESS) && now>=deadline) {
            difficulty++;input=playback=0;
            if(difficulty>(failures<8?7:6)) { phase=Phase.OUTRO;deadline=now+10;return; }
            sequence=new int[difficulty];
            for(int i=0;i<sequence.length;i++) sequence[i]=random.applyAsInt(5);
            phase=Phase.PLAY;nextNote=now+600;
        }
        if(phase==Phase.OUTRO && now>=deadline) { phase=Phase.COMPLETE;effects.completed();return; }
        if(phase==Phase.PLAY && now>=nextNote) {
            effects.note(sequence[playback++]);
            nextNote+=noteInterval(difficulty,failures);
            if(playback==sequence.length) { phase=Phase.INPUT;input=0; }
        }
    }
    public static double noteInterval(int difficulty,int failures) {
        int divisor=difficulty;
        if(difficulty>5) {
            divisor--;
            if(failures>=4) divisor--;
            if(failures>=6) divisor--;
            if(failures>=8) divisor=3;
        } else if(failures>=4 && difficulty>4) divisor--;
        return 1500D/divisor;
    }
}
