package org.skysongdev.skysongCrafting.commands.management;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.api.RecipesReloadEvent;
import org.skysongdev.skysongCrafting.data.workstations.Workstation;
import org.skysongdev.skysongCrafting.data.workstations.WorkstationReference;
import org.skysongdev.skysongCrafting.listeners.SkysongItemsRegistrationListener;
import org.skysongdev.skysongCrafting.utils.Utils;

import java.util.List;
import java.util.Set;

import static org.skysongdev.skysongCrafting.utils.Constants.PLUGIN_TAG;

public class ReloadCommand implements CommandExecutor {
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        // Works for the console too: no Player cast, permission checked on the sender.
        if(!sender.hasPermission("skysongcrafting.management.reload")){
            sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>You do not have permission to use this command."));
            return true;
        }

        // Same sequence as startup: tags, workstation types, recipes (each initializer clears its own map).
        SkysongCrafting.Instance().InitializeFiles();
        int stale = rebuildPlacedWorkstations();

        sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<green>The plugin has been reloaded successfully."));
        if(stale > 0){
            sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<yellow>" + stale
                    + " placed workstation(s) kept their old menu (see the console). They update after a restart."));
        }

        // SkysongItems only takes new tag registrations during its own load, so a random_id tag that this
        // reload added is unknown until /si reload.
        Set<String> missing = SkysongItemsRegistrationListener.warnAboutMissingTags();
        if(!missing.isEmpty()){
            sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<yellow>SkysongItems does not have these tags yet: "
                    + String.join(", ", missing) + ". Run <white>/si reload</white> so SkysongCrafting can register them."));
        }
        // After the fact, so listeners read the new recipes and tags.
        Bukkit.getPluginManager().callEvent(new RecipesReloadEvent());
        return true;
    }

    /**
     * Placed workstations each hold their own menu, built when they were created or loaded. Rebuild them
     * from the reloaded workstations.yml so a changed name, icon or layout shows without a restart.
     *
     * @return how many kept their old menu
     */
    private int rebuildPlacedWorkstations(){
        int stale = 0;
        for(List<WorkstationReference> refs : Utils.getWorkstationReferences().values()){
            if(refs == null) continue;
            for(WorkstationReference ref : refs){
                if(ref == null) continue;
                String id = ref.getWorkstation().getId();
                Workstation type = Utils.Instance().getWorkstationTypes().get(id);
                if(type == null){
                    SkysongCrafting.Instance().getLogger().warning("Workstation at " + describe(ref) + " has type '" + id
                            + "', which is no longer in workstations.yml. It keeps its old menu.");
                    stale++;
                } else if(!ref.rebuild(type)){
                    SkysongCrafting.Instance().getLogger().warning("Workstation at " + describe(ref)
                            + " kept its old menu: items in it would not fit the new layout and its world isn't loaded.");
                    stale++;
                }
            }
        }
        return stale;
    }

    private static String describe(WorkstationReference ref){
        List<Integer> l = ref.getLocation();
        return ref.getWorldName() + " " + l.get(0) + "," + l.get(1) + "," + l.get(2);
    }
}
