package org.skysongdev.skysongCrafting.data.output;

import org.skysongdev.skysongCrafting.api.RollEntry;
import org.skysongdev.skysongCrafting.api.RollRange;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.item.ResultItem;
import org.skysongdev.skysongCrafting.data.item.TemplateItem;
import org.skysongdev.skysongCrafting.data.yield.RollCalculator;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Rolls its entries: {@code rolls_lower_bound} to {@code rolls_upper_bound} times, each roll picking one entry
 * by its share of {@code chances}. The workbench asks {@link org.skysongdev.skysongCrafting.api.CraftRollEvent}
 * for changes first and rolls with {@link #roll(RollCalculator.Plan)}.
 */
public class RandomOutput extends OutputInstance{
    /** One chance per loaded entry, in the same order as {@link #getOutputItems()}. */
    private ArrayList<Float> chances;
    private int lowerBoundOfRolls;
    private int upperBoundOfRolls;

    public RandomOutput(ArrayList<TemplateItem> outputItems, ArrayList<String> outputStrings, ArrayList<Float> chances, int lowerBoundOfRolls, int upperBoundOfRolls) {
        super(outputItems, outputStrings, OutputType.RANDOM);
        this.chances = chances;
        this.lowerBoundOfRolls = lowerBoundOfRolls;
        this.upperBoundOfRolls = upperBoundOfRolls;
    }

    /** @return the entries as the roll event shows them, with their chances scaled to add up to 1 */
    public List<RollEntry> rollEntries() {
        List<Double> base = RollCalculator.normalise(chances);
        List<RollEntry> entries = new ArrayList<>();
        for (int i = 0; i < outputItems.size(); i++) {
            TemplateItem item = outputItems.get(i);
            entries.add(new RollEntry(item.entryIndex(), item.templateId(), base.get(i), item.outputTags()));
        }
        return entries;
    }

    /** @return the roll range written in the file */
    public RollRange baseRolls() {
        return new RollRange(lowerBoundOfRolls, upperBoundOfRolls);
    }

    /** Rolls without modifiers. */
    @Override
    public ArrayList<ResultItem> getOutput(ArrayList<MarkedItem> markedItems) throws OutputException {
        return roll(RollCalculator.base(rollEntries(), baseRolls()));
    }

    /**
     * Rolls with the chances and range of a plan.
     *
     * @param plan from {@link RollCalculator#plan}; its chances follow {@link #getOutputItems()}
     */
    public ArrayList<ResultItem> roll(RollCalculator.Plan plan) throws OutputException {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int rolls = RollCalculator.rollCount(plan.rolls(), random::nextDouble);
        ArrayList<ResultItem> finalOutput = new ArrayList<>();
        for (int i = 0; i < rolls; i++) {
            int picked = RollCalculator.pick(plan.chances(), random.nextDouble());
            if (picked < 0) break; // every chance is 0: nothing can be picked
            finalOutput.add(create(outputItems.get(picked)));
        }
        return finalOutput;
    }

    @Override
    public ArrayList<String> getOutputStrings() {
        // output_strings runs parallel to output_items as written: string i belongs to the entry with file index i.
        ArrayList<String> finalOutput = new ArrayList<String>();
        for(int i = 0; i < outputStrings.size(); i++){
            Float chance = null;
            for(int j = 0; j < outputItems.size(); j++){
                if(outputItems.get(j).entryIndex() == i) chance = chances.get(j);
            }
            finalOutput.add(chance == null ? outputStrings.get(i) : "<gray>" + chance*100 + "% chance of " + outputStrings.get(i));
        }
        return finalOutput;
    }
}
