package com.ragevirus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class InfectionData {

    // Stage timers
    public static final int TICKS_TO_STAGE_2 = 20 * 60 * 10; // 10 minutes
    public static final int TICKS_TO_STAGE_3 = 20 * 60 * 25; // 25 minutes

    // How long with no target before hunting the player (30 seconds)
    public static final int TICKS_UNTIL_PLAYER_HUNT = 20 * 30;

    private boolean infected;
    private int stage;
    private int ticksInfected;

    // Whether this mob is the original Patient Zero boss
    // Serialized so it persists through chunk reloads
    private boolean boss;

    // How many ticks this mob has gone without finding an uninfected target
    // NOT serialized - resets on chunk reload which is fine
    private transient int ticksWithNoTarget;

    public InfectionData() {
        this.infected = false;
        this.stage = 0;
        this.ticksInfected = 0;
        this.boss = false;
        this.ticksWithNoTarget = 0;
    }

    public static final Codec<InfectionData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.BOOL.fieldOf("infected").forGetter(d -> d.infected),
                    Codec.INT.fieldOf("stage").forGetter(d -> d.stage),
                    Codec.INT.fieldOf("ticksInfected").forGetter(d -> d.ticksInfected),
                    Codec.BOOL.fieldOf("boss").forGetter(d -> d.boss)
            ).apply(instance, (inf, st, ticks, b) -> {
                InfectionData data = new InfectionData();
                data.infected = inf;
                data.stage = st;
                data.ticksInfected = ticks;
                data.boss = b;
                return data;
            })
    );

    public boolean isInfected() { return infected; }
    public void setInfected(boolean infected) { this.infected = infected; }

    public int getStage() { return stage; }
    public void setStage(int stage) { this.stage = stage; }

    public int getTicksInfected() { return ticksInfected; }
    public void setTicksInfected(int ticksInfected) { this.ticksInfected = ticksInfected; }

    public boolean isBoss() { return boss; }
    public void setBoss(boolean boss) { this.boss = boss; }

    public int getTicksWithNoTarget() { return ticksWithNoTarget; }
    public void setTicksWithNoTarget(int t) { this.ticksWithNoTarget = t; }
    public void incrementNoTargetTimer() { this.ticksWithNoTarget++; }
    public void resetNoTargetTimer() { this.ticksWithNoTarget = 0; }

    public void tick() { this.ticksInfected++; }
}
