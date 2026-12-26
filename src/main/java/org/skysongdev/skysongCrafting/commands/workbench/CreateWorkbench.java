package org.skysongdev.skysongCrafting.commands.workbench;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.api.WorkstationCreateEvent;
import org.skysongdev.skysongCrafting.api.WorkstationRemoveEvent;
import org.skysongdev.skysongCrafting.data.workstations.Workstation;
import org.skysongdev.skysongCrafting.data.workstations.WorkstationReference;
import org.skysongdev.skysongCrafting.utils.Utils;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.skysongdev.skysongCrafting.utils.Constants.PLUGIN_TAG;

public class CreateWorkbench implements TabExecutor {
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        if(args.length == 0){
            sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>No workbench type provided! Usage: /sc workbench create <type>"));
            return true;
        }
        // Ids are the workstations.yml keys as written; match them ignoring case (lower-casing the input broke ids with capitals).
        Workstation workstationType = Utils.Instance().findWorkstationType(args[0]);
        if(workstationType == null){
            Set<String> loaded = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            loaded.addAll(Utils.Instance().getWorkstationTypes().keySet());
            String known = loaded.isEmpty() ? "none (check workstations.yml and the console)" : String.join(", ", loaded);
            sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Invalid workbench type provided! Loaded types: <white>"
                    + SkysongCrafting.GetMM().escapeTags(known)));
            return true;
        }
        Player target;
        if(args.length > 1){
            target = Bukkit.getPlayer(args[1]);
            if(target == null){
                sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Player " + args[1] + " not found!"));
                return true;
            }
        } else {
            target = (Player) sender;
        }
        Player player = (Player) sender;

        Block targetBlock = player.getTargetBlock(null, 10);
        if(targetBlock.getType().isAir()){
            sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Please look at a valid block within 10 blocks!"));
            return true;
        }

        ArrayList<Integer> location = new ArrayList<Integer>(List.of(targetBlock.getLocation().getBlockX(),
                targetBlock.getLocation().getBlockY(),
                targetBlock.getLocation().getBlockZ()));
        WorkstationReference reference = new WorkstationReference(workstationType, target.getUniqueId(), new ArrayList<UUID>(), false, location, targetBlock.getLocation().getWorld().getName());

        try {
            SkysongCrafting.Instance().getDatabase().createWorkstationData(reference);
        } catch (SQLException e){
            sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<red>Error creating workbench in database: " + e.getMessage()));
            return true;
        }

        ArrayList<WorkstationReference> existingRefs = Utils.getWorkstationReferences().get(location);
        WorkstationReference replaced = Utils.Instance().getWorkstationReferenceByWorld(existingRefs, reference.getWorldName());
        existingRefs = Utils.Instance().addOrReplaceWorkstationReference(existingRefs, reference);
        Utils.getWorkstationReferences().put(location, existingRefs);

        if(replaced != null){
            Bukkit.getPluginManager().callEvent(new WorkstationRemoveEvent(replaced.toInfo(), WorkstationRemoveEvent.Cause.REPLACED));
        }
        Bukkit.getPluginManager().callEvent(new WorkstationCreateEvent(reference.toInfo()));

        sender.sendMessage(SkysongCrafting.GetMM().deserialize(PLUGIN_TAG + "<green>Successfully created a " + workstationType.getType() + " workbench for " + target.getName() + "!"));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        if(args.length == 1){
            ArrayList<String> completions = new ArrayList<>(Utils.Instance().getWorkstationTypes().keySet());
            return completions.stream().filter(a -> a.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if(args.length == 2){
            ArrayList<String> completions = new ArrayList<>();
            for(Player player : Bukkit.getOnlinePlayers()){
                completions.add(player.getName());
            }
            return completions.stream().filter(a -> a.startsWith(args[1])).toList();
        }
        return List.of();
    }
}
