package org.skysongdev.skysongCrafting.data.tiers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Checks the inputs of one craft against tier ladders. Pure, so it can be tested without a server. */
public final class TierCheck {
    private TierCheck() {}

    /** One input as a ladder sees it. */
    public record Input(String displayName, String craftingId, Function<String, String> tagValue) {}

    /**
     * @param levelOrder   every skills.yml level id, lowest first
     * @param playerLevel  the player's level id in a skill, {@code null} when they have none (no active character)
     * @param levelName    a level id's display name, for messages
     * @param skillName    a skill id's display name, for messages
     * @return one message per input the player may not use; empty when all pass
     */
    public static List<String> failures(List<TierLadder> ladders, List<Input> inputs, List<String> levelOrder,
                                        Function<String, String> playerLevel, Function<String, String> levelName,
                                        Function<String, String> skillName) {
        List<String> order = levelOrder.stream().map(l -> l.toLowerCase(Locale.ROOT)).toList();
        List<String> failures = new ArrayList<>();
        for (TierLadder ladder : ladders) {
            String have = playerLevel.apply(ladder.skillId());
            int haveIndex = have == null ? -1 : order.indexOf(have.toLowerCase(Locale.ROOT));
            for (Input input : inputs) {
                String value = ladder.sourceTag() == null ? null : input.tagValue().apply(ladder.sourceTag());
                switch (ladder.verdict(input.craftingId(), value)) {
                    case TierLadder.Verdict.Free free -> { }
                    case TierLadder.Verdict.Unknown unknown ->
                            failures.add(input.displayName() + " has no " + skillName.apply(ladder.skillId()) + " tier");
                    case TierLadder.Verdict.Needs needs -> {
                        int needIndex = order.indexOf(needs.levelId());
                        if (needIndex < 0) {
                            failures.add(input.displayName() + " has an unknown " + skillName.apply(ladder.skillId()) + " tier '" + needs.levelId() + "'");
                        } else if (haveIndex < needIndex) {
                            failures.add(input.displayName() + " needs " + levelName.apply(needs.levelId()) + " " + skillName.apply(ladder.skillId()));
                        }
                    }
                }
            }
        }
        return failures;
    }
}
