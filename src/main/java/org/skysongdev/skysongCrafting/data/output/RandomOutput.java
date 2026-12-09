package org.skysongdev.skysongCrafting.data.output;

import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.item.ResultItem;
import org.skysongdev.skysongCrafting.data.item.TemplateItem;

import java.util.ArrayList;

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

    @Override
    public ArrayList<ResultItem> getOutput(ArrayList<MarkedItem> markedItems) throws OutputException {
        int rolls = (int) Math.floor(Math.random() * (upperBoundOfRolls - lowerBoundOfRolls + 1) + lowerBoundOfRolls);
        ArrayList<ResultItem> finalOutput = new ArrayList<>();
        // Normalize chances so they sum to 1.0
        float total = 0f;
        for (float c : chances) total += c;
        if (total <= 0) return finalOutput;

        for (int i = 0; i < rolls; i++) {
            float roll = (float) Math.random();
            float cumulativeChance = 0f;

            for (int j = 0; j < chances.size(); j++) {
                cumulativeChance += chances.get(j) / total; // normalize
                if (roll <= cumulativeChance) {
                    finalOutput.add(create(getOutputItems().get(j)));
                    break;
                }
            }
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
