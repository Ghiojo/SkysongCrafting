package org.skysongdev.skysongCrafting.api;

import java.util.Objects;

/**
 * One of a recipe's {@code skill_requirements}: the player needs at least this level in this skill.
 * Both ids are SkysongStats ids from its {@code skills.yml}, so they can be passed straight to the
 * SkysongStats API.
 *
 * @param skillId the skill's id (not an alias), such as {@code metalworking}
 * @param levelId the required level's id, such as {@code novice}. A requirement written as an amount of
 *                XP gives the id of the level that XP reaches.
 * @since 1.2.0
 */
public record SkillRequirementInfo(String skillId, String levelId) {
    public SkillRequirementInfo {
        Objects.requireNonNull(skillId, "skillId");
        Objects.requireNonNull(levelId, "levelId");
    }
}
