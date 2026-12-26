package org.skysongdev.skysongCrafting.data.workstations;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.GUI.AbstractWorkbench;
import org.skysongdev.skysongCrafting.api.WorkstationInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class WorkstationReference {
    private Workstation workstation;
    private UUID ownerID;
    private ArrayList<UUID> authorizedUsers;
    private boolean isPublic;
    private ArrayList<Integer> location;

    public void setOwnerID(UUID ownerID) {
        this.ownerID = ownerID;
    }

    private String worldName;

    public WorkstationReference(Workstation workstation, UUID ownerID, ArrayList<UUID> authorizedUsers, boolean isPublic, ArrayList<Integer> location, String worldName) {
        this.workstation = workstation.copy();
        this.ownerID = ownerID;
        this.authorizedUsers = authorizedUsers;
        this.isPublic = isPublic;
        this.location = location;
        this.worldName = worldName;
        // Each placed workstation has its own GUI; it needs to know which workstation it is for the craft event.
        if(this.workstation.getGui() != null) this.workstation.getGui().setReference(this);
    }

    public void setAuthorizedUsers(ArrayList<UUID> authorizedUsers) {
        this.authorizedUsers = authorizedUsers;
    }

    public String getWorldName() {
        return worldName;
    }

    public Workstation getWorkstation() {
        return workstation;
    }
    public ArrayList<Integer> getLocation() {
        return location;
    }

    public UUID getOwnerID() {
        return ownerID;
    }

    public ArrayList<UUID> getAuthorizedUsers() {
        return authorizedUsers;
    }

    public boolean isPublic() {
        return isPublic;
    }

    public void togglePublic() {
        this.isPublic = !this.isPublic;
    }

    public String getAuthorizedUsersAsString(){
        StringBuilder sb = new StringBuilder();
        for (UUID uuid : authorizedUsers) {
            sb.append(uuid.toString()).append(";");
        }
        if (sb.length() > 0) {
            sb.setLength(sb.length() - 1); // Remove trailing semicolon
        }
        return sb.toString();
    }

    /**
     * Swaps in a fresh menu built from {@code type} (the workstations.yml entry as just reloaded), so a new
     * name, icon or layout shows on workstations that were already placed. Players looking at the old menu
     * are closed out of it; items left in it move to the new menu, and any that don't fit are dropped on
     * top of the block. If they would have to be dropped but the world isn't loaded, nothing changes.
     *
     * @return whether the menu was rebuilt
     */
    public boolean rebuild(Workstation type) {
        AbstractWorkbench oldGui = workstation.getGui();
        Workstation fresh = type.copy();
        AbstractWorkbench newGui = fresh.getGui();
        if (newGui == null) return false;
        if (oldGui == null) {
            workstation = fresh;
            newGui.setReference(this);
            return true;
        }

        Inventory oldInventory = oldGui.getInventory();
        List<ItemStack> inputs = itemsIn(oldInventory, oldGui.getInputSlots());
        List<ItemStack> outputs = itemsIn(oldInventory, oldGui.getOutputSlots());
        SlotCarryOver.Plan<ItemStack> plan = SlotCarryOver.plan(inputs, outputs, newGui.getInputSlots(), newGui.getOutputSlots());
        World world = Bukkit.getWorld(worldName);
        if (!plan.leftovers().isEmpty() && world == null) return false;

        for (HumanEntity viewer : new ArrayList<>(oldInventory.getViewers())) viewer.closeInventory();
        for (int slot : oldGui.getInputSlots()) oldInventory.setItem(slot, null);
        for (int slot : oldGui.getOutputSlots()) oldInventory.setItem(slot, null);

        Inventory newInventory = newGui.getInventory();
        for (SlotCarryOver.Placement<ItemStack> placement : plan.placements()) {
            newInventory.setItem(placement.slot(), placement.item());
        }
        if (!plan.leftovers().isEmpty()) {
            Location top = new Location(world, location.get(0) + 0.5, location.get(1) + 1.0, location.get(2) + 0.5);
            for (ItemStack leftover : plan.leftovers()) world.dropItemNaturally(top, leftover);
        }
        workstation = fresh;
        newGui.setReference(this);
        return true;
    }

    private static List<ItemStack> itemsIn(Inventory inventory, List<Integer> slots) {
        List<ItemStack> items = new ArrayList<>();
        for (int slot : slots) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && !item.getType().isAir()) items.add(item);
        }
        return items;
    }

    /** @return a copy of this workstation for the public API */
    public WorkstationInfo toInfo() {
        return new WorkstationInfo(worldName, location.get(0), location.get(1), location.get(2),
                workstation.getId(), workstation.getType(), ownerID, authorizedUsers, isPublic);
    }
}
