package org.skysongdev.skysongCrafting.apiimpl;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.skysongdev.skysongCrafting.api.TierLadders;
import org.skysongdev.skysongCrafting.data.tiers.TierLadder;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongCrafting.utils.Utils;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** The {@link TierLadders} service, reading the ladders of the last load. */
final class TierLaddersImpl implements TierLadders {
    @Override
    public @NotNull List<String> ids() {
        return Utils.Instance().getTierLadders().keySet().stream().sorted().toList();
    }

    @Override
    public @NotNull Optional<String> skillOf(@NotNull String ladderId) {
        return Optional.ofNullable(Utils.Instance().getTierLadders().get(Objects.requireNonNull(ladderId, "ladderId"))).map(TierLadder::skillId);
    }

    @Override
    public @NotNull Optional<String> tierOf(@NotNull String ladderId, @NotNull ItemStack item) {
        TierLadder ladder = Utils.Instance().getTierLadders().get(Objects.requireNonNull(ladderId, "ladderId"));
        if (ladder == null) return Optional.empty();
        String tagValue = ladder.sourceTag() == null ? null : SkysongApis.items().tags().getString(item, ladder.sourceTag()).orElse(null);
        return ladder.verdict(SkysongApis.craftingId(item), tagValue) instanceof TierLadder.Verdict.Needs needs
                ? Optional.of(needs.levelId()) : Optional.empty();
    }
}
