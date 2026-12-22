package dev.modvoxel.engine.raid;

import dev.modvoxel.api.event.Event;

import java.util.Objects;

/**
 * 一次袭击结束（胜利或失败）时发布的事件，携带权威结果供模组和网络层发放奖励。
 */
public final class RaidEndedEvent extends Event {

    private final RaidOutcome outcome;

    public RaidEndedEvent(RaidOutcome outcome) {
        super(false);
        this.outcome = Objects.requireNonNull(outcome, "outcome");
    }

    public RaidOutcome outcome() {
        return outcome;
    }
}
