package org.skysongdev.skysongCrafting.GUI;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.api.VariantAppliedEvent;
import org.skysongdev.skysongCrafting.api.VariantApplyEvent;
import org.skysongdev.skysongCrafting.api.VariantCost;
import org.skysongdev.skysongCrafting.api.WorkstationInfo;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import org.skysongdev.skysongCrafting.data.menus.MenuItems;
import org.skysongdev.skysongCrafting.data.menus.MenuLayout;
import org.skysongdev.skysongCrafting.data.menus.Paging;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.data.output.steps.OutputStep;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;
import org.skysongdev.skysongCrafting.data.variants.ColorSpec;
import org.skysongdev.skysongCrafting.data.variants.ColorText;
import org.skysongdev.skysongCrafting.data.variants.CostEntry;
import org.skysongdev.skysongCrafting.data.output.utils.PlaceholderParser;
import org.skysongdev.skysongCrafting.data.variants.CostPlanner;
import org.skysongdev.skysongCrafting.data.variants.VariantMenu;
import org.skysongdev.skysongCrafting.data.variants.VariantOption;
import org.skysongdev.skysongCrafting.data.variants.VariantSet;
import org.skysongdev.skysongCrafting.data.variants.VariantSetParser;
import org.skysongdev.skysongCrafting.utils.GUIUtils;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongCrafting.utils.Utils;
import org.skysongdev.skysongstats.api.CharacterId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

import static org.skysongdev.skysongCrafting.utils.Constants.PLUGIN_TAG;

/**
 * A variant station's menu: the player puts one item in, picks a category (skipped when there is only one),
 * then one option from a paged list. Each option's icon is the item with that look applied. Shared by everyone
 * looking at the same placed station, like the workbenches.
 */
public class VariantGUI extends AbstractWorkbench {
    private static final String ACTION_PREFIX = "variant:";

    private final MenuLayout menu;
    private final List<VariantSet> sets;
    /** The category being shown; {@code null} on the category page. */
    private String categoryId;
    private int page = 1;
    private ItemStack lastInput;
    /** Option previews for the item in the slot, by set/category/option; cleared when the item changes. */
    private final Map<String, Preview> previews = new HashMap<>();

    private record Preview(ItemStack item, String error) {}

    /** An option as one player sees it. */
    private record OptionState(List<String> skillFailures, CostPlanner.Plan plan, boolean current, String error) {
        boolean usable() {
            return skillFailures.isEmpty() && plan.affordable() && !current && error == null;
        }
    }

    public VariantGUI(String type, ItemStack icon, String name, MenuLayout menu, List<VariantSet> sets) {
        super(type, icon, name, WorkbenchGUIType.VARIANT);
        this.menu = menu;
        this.sets = List.copyOf(sets);
        this.inventory = SkysongCrafting.Instance().getServer().createInventory(this, menu.size(),
                MenuItems.text(SkysongCrafting.GetMM(), menu.title(), Map.of("station", name)));
        this.inputSlotReferences = new ArrayList<>(List.of(menu.inputSlot()));
        this.outputSlotReferences = new ArrayList<>();
        this.craftingButtonLocation = -1;
        SetupGUI();
    }

    @Override
    protected void SetupGUI() {
        for (int slot = 0; slot < menu.size(); slot++) {
            if (slot == menu.inputSlot()) continue;
            inventory.setItem(slot, menu.filler() == null ? null : locked(MenuItems.build(menu.filler(), Map.of())));
        }
    }

    @Override
    public void CheckForRecipes(Player player) {
        refresh(player);
    }

    @Override
    public void UpdateRecipeDisplay(Player player) {
        refresh(player);
    }

    @Override
    public void CraftItem(Player player) {
        // variant stations apply options instead of crafting
    }

    // ---- clicks ----

    /** Every click in this menu comes here: only the input slot takes items, every other slot is a button or locked. */
    public void onClick(InventoryClickEvent event) {
        Player player = (Player) event.getWhoClicked();
        int raw = event.getRawSlot();
        boolean top = raw >= 0 && raw < menu.size();
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        if (!top) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
                ItemStack moving = event.getCurrentItem();
                if (moving != null && moving.getType() != Material.AIR && isEmpty(inventory.getItem(menu.inputSlot()))) {
                    inventory.setItem(menu.inputSlot(), moving.clone());
                    event.setCurrentItem(null);
                }
                later(player);
            }
            return;
        }
        if (raw == menu.inputSlot()) {
            if (event.getClick() == ClickType.DOUBLE_CLICK) event.setCancelled(true);
            later(player);
            return;
        }
        event.setCancelled(true);
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getItemMeta() == null) return;
        String action = clicked.getItemMeta().getPersistentDataContainer().get(GUIUtils.ClickableKey, PersistentDataType.STRING);
        if (action == null || !action.startsWith(ACTION_PREFIX)) return;
        String[] parts = action.substring(ACTION_PREFIX.length()).split(":", 2);
        switch (parts[0]) {
            case "back" -> { categoryId = null; page = 1; }
            case "previous" -> page--;
            case "next" -> page++;
            case "category" -> { categoryId = parts[1]; page = 1; }
            case "option" -> apply(player, parts[1]);
            default -> { return; }
        }
        click(player);
        refresh(player);
    }

    public void onDrag(InventoryDragEvent event) {
        for (int raw : event.getRawSlots()) {
            if (raw < menu.size() && raw != menu.inputSlot()) {
                event.setCancelled(true);
                return;
            }
        }
        later((Player) event.getWhoClicked());
    }

    private void later(Player player) {
        Bukkit.getScheduler().runTaskLater(SkysongCrafting.Instance(), () -> refresh(player), 1L);
    }

    // ---- drawing ----

    /** Redraws the menu for the item in the slot, as {@code player} sees it. */
    public void refresh(Player player) {
        ItemStack input = inventory.getItem(menu.inputSlot());
        if (isEmpty(input)) input = null;
        if (!sameItem(input, lastInput)) {
            previews.clear();
            categoryId = null;
            page = 1;
            lastInput = input == null ? null : input.clone();
        }
        SetupGUI();
        if (input == null) return;

        List<VariantMenu.Category> categories = VariantMenu.categories(applicableSets(input));
        if (input.getAmount() > 1) {
            showNothing(menu.lore("one_item"));
            return;
        }
        if (categories.isEmpty()) {
            showNothing(null);
            return;
        }
        VariantMenu.Category shown = null;
        if (categories.size() == 1) {
            shown = categories.get(0);
        } else if (categoryId != null) {
            for (VariantMenu.Category category : categories) if (category.id().equals(categoryId)) shown = category;
        }
        if (shown == null) {
            categoryId = null;
            drawCategories(categories);
            return;
        }
        categoryId = shown.id();
        drawOptions(player, input, shown, categories.size() > 1);
    }

    private void drawCategories(List<VariantMenu.Category> categories) {
        Paging paging = Paging.of(categories.size(), menu.contentSlots().size(), page);
        page = paging.page();
        for (int i = paging.first(); i < paging.end(); i++) {
            VariantMenu.Category category = categories.get(i);
            ItemStack icon = MenuItems.build(ItemSpec.of(category.icon(), category.name()), Map.of());
            inventory.setItem(menu.contentSlots().get(i - paging.first()), action(icon, "category:" + category.id()));
        }
        drawPaging(paging, false);
    }

    private void drawOptions(Player player, ItemStack input, VariantMenu.Category category, boolean withBack) {
        List<VariantMenu.Entry> shown = new ArrayList<>();
        List<OptionState> states = new ArrayList<>();
        for (VariantMenu.Entry entry : category.entries()) {
            OptionState state = state(player, input, entry);
            if (!state.usable() && !state.current() && !entry.showLocked()) continue;
            shown.add(entry);
            states.add(state);
        }
        if (shown.isEmpty()) {
            showNothing(null);
            if (withBack) drawButton("back", Map.of(), "back");
            return;
        }
        Paging paging = Paging.of(shown.size(), menu.contentSlots().size(), page);
        page = paging.page();
        for (int i = paging.first(); i < paging.end(); i++) {
            VariantMenu.Entry entry = shown.get(i);
            inventory.setItem(menu.contentSlots().get(i - paging.first()),
                    action(optionIcon(input, entry, states.get(i)), "option:" + key(entry)));
        }
        drawPaging(paging, withBack);
    }

    private ItemStack optionIcon(ItemStack input, VariantMenu.Entry entry, OptionState state) {
        MiniMessage mm = SkysongCrafting.GetMM();
        VariantOption option = entry.option();
        boolean locked = !state.usable() && !state.current();
        ItemStack icon;
        if (locked && menu.states().lockedIcon() != null) {
            icon = MenuItems.build(menu.states().lockedIcon(), Map.of());
        } else {
            Preview preview = preview(input, entry);
            icon = preview.item() == null ? input.clone() : preview.item().clone();
        }
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) return icon;
        String name = locked ? menu.states().lockedNameColor() + mm.stripTags(option.name()) : option.name();
        meta.displayName(MenuItems.text(mm, name, Map.of()));
        List<Component> lore = new ArrayList<>();
        for (String line : option.lore()) lore.add(MenuItems.text(mm, line, Map.of()));
        for (String line : option.costLore()) lore.add(MenuItems.text(mm, line, Map.of()));
        if (state.error() != null) lore.add(MenuItems.text(mm, "<red>{reason}", Map.of("reason", state.error())));
        for (String failure : state.skillFailures()) {
            String[] parts = failure.split("\u0000", 2);
            addLine(lore, menu.lore("locked_skill"), Map.of("skill", parts[0], "level", parts.length > 1 ? parts[1] : ""));
        }
        if (!state.plan().affordable()) addLine(lore, menu.lore("missing_cost"), Map.of());
        if (state.current()) addLine(lore, menu.lore("current"), Map.of());
        else if (state.usable()) addLine(lore, menu.lore("click"), Map.of());
        meta.lore(lore);
        if (state.current() && menu.states().currentGlint()) meta.setEnchantmentGlintOverride(true);
        icon.setItemMeta(meta);
        return icon;
    }

    private static void addLine(List<Component> lore, String written, Map<String, String> placeholders) {
        if (written == null || written.isEmpty()) return;
        lore.add(MenuItems.text(SkysongCrafting.GetMM(), written, placeholders));
    }

    private void drawPaging(Paging paging, boolean withBack) {
        Map<String, String> pages = Map.of("page", String.valueOf(paging.page()), "pages", String.valueOf(paging.pages()));
        drawButton("page", pages, null);
        if (paging.hasPrevious()) drawButton("previous", pages, "previous");
        if (paging.hasNext()) drawButton("next", pages, "next");
        if (withBack) drawButton("back", pages, "back");
    }

    private void drawButton(String name, Map<String, String> placeholders, String action) {
        MenuLayout.Button button = menu.button(name);
        if (button == null || button.slot() < 0) return;
        ItemStack item = MenuItems.build(button.item(), placeholders);
        inventory.setItem(button.slot(), action == null ? locked(item) : action(item, action));
    }

    private void showNothing(String extraLine) {
        MenuLayout.Button button = menu.button("nothing");
        ItemStack item = MenuItems.build(button.item(), Map.of());
        if (extraLine != null && !extraLine.isEmpty()) {
            ItemMeta meta = item.getItemMeta();
            List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
            lore.add(MenuItems.text(SkysongCrafting.GetMM(), extraLine, Map.of()));
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        inventory.setItem(menu.contentSlots().get(0), locked(item));
    }

    // ---- options ----

    /** The station's sets that apply to the item: accepts its crafting id and its where checks pass. */
    private List<VariantSet> applicableSets(ItemStack item) {
        return applicableSets(sets, item);
    }

    /** The sets that apply to the item, in order: each accepts its crafting id and its where checks pass. */
    public static List<VariantSet> applicableSets(List<VariantSet> sets, ItemStack item) {
        String id = SkysongApis.craftingId(item);
        List<VariantSet> applicable = new ArrayList<>();
        for (VariantSet set : sets) {
            if (!set.accepts(id)) continue;
            if (holds(set.where(), item)) applicable.add(set);
        }
        return applicable;
    }

    /** Whether every check holds on the item, read as {@code marked:0}; a check that can't be read fails. */
    public static boolean holds(List<RecipeCondition> checks, ItemStack item) {
        StepData data = data(item);
        for (RecipeCondition check : checks) {
            try {
                if (check.test(data) != null) return false;
            } catch (OutputException e) {
                return false;
            }
        }
        return true;
    }

    private static StepData data(ItemStack item) {
        return new StepData(new ArrayList<>(List.of(new MarkedItem(0, item.clone()))), null, new ArrayList<>());
    }

    private OptionState state(Player player, ItemStack input, VariantMenu.Entry entry) {
        VariantOption option = entry.option();
        List<String> skillFailures = skillFailures(player, option);
        boolean current = option.currentWhen() != null && holds(List.of(option.currentWhen()), input);
        CostPlanner.Plan plan = CostPlanner.plan(option.costs(), stacks(player.getInventory()));
        String error = preview(input, entry).error();
        return new OptionState(skillFailures, plan, current, error);
    }

    /** One entry per skill requirement the player doesn't meet: skill name, a NUL, the level needed. */
    public static List<String> skillFailures(Player player, VariantOption option) {
        List<String> failures = new ArrayList<>();
        if (option.skills().isEmpty()) return failures;
        Optional<CharacterId> character = SkysongApis.stats().profiles().active(player.getUniqueId());
        for (SkillRequirement requirement : option.skills()) {
            SkillRequirement.Check check = requirement.check(SkysongApis.stats().skills(), character);
            if (!check.met()) failures.add(check.skillName() + "\u0000" + check.requiredLevel());
        }
        return failures;
    }

    /** The item with the option applied, run once per item and option. */
    private Preview preview(ItemStack input, VariantMenu.Entry entry) {
        return previews.computeIfAbsent(key(entry), k -> {
            try {
                return new Preview(run(entry.option().steps(), input, defaults(entry.option())), null);
            } catch (OutputException e) {
                return new Preview(null, e.getMessage());
            }
        });
    }

    /** A colour option's icon shows its default colour. */
    private static Map<String, String> defaults(VariantOption option) {
        return option.color() == null ? Map.of() : ColorText.variables(option.color().defaultColor());
    }

    /** Runs an option's steps on a copy of the item; the result is the pivot. */
    private static ItemStack run(List<OutputStep> steps, ItemStack input, Map<String, String> variables) throws OutputException {
        return run(steps, input, variables, List.of());
    }

    private static ItemStack run(List<OutputStep> steps, ItemStack input, Map<String, String> variables, List<String> paidCosts) throws OutputException {
        StepData data = data(input);
        data.setVariables(variables);
        data.setPaidCosts(paidCosts);
        for (int i = 0; i < steps.size(); i++) {
            OutputStep step = steps.get(i);
            try {
                data = step.execute(data);
            } catch (OutputException e) {
                throw new OutputException("Step " + i + " (" + step.getType() + "): " + e.getMessage());
            } catch (RuntimeException e) {
                throw new OutputException("Step " + i + " (" + step.getType() + ") failed unexpectedly: " + e);
            }
        }
        if (data.getPivotItem() == null) throw new OutputException("the option's steps left no item");
        return data.getPivotItem();
    }

    private static String key(VariantMenu.Entry entry) {
        return entry.setId() + "/" + entry.categoryId() + "/" + entry.option().id();
    }

    /** The option behind a click, for the item in the slot now; {@code null} when it no longer applies. */
    private VariantMenu.Entry find(ItemStack input, String optionKey) {
        for (VariantMenu.Category category : VariantMenu.categories(applicableSets(input))) {
            for (VariantMenu.Entry candidate : category.entries()) if (key(candidate).equals(optionKey)) return candidate;
        }
        return null;
    }

    /** Checks an option before applying or picking a colour; tells the player and returns false when it can't be used. */
    private boolean precheck(Player player, ItemStack input, VariantMenu.Entry entry) {
        MiniMessage mm = SkysongCrafting.GetMM();
        OptionState state = state(player, input, entry);
        if (state.current()) {
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<gray>That is already this item's look."));
            return false;
        }
        if (!state.skillFailures().isEmpty()) {
            List<String> needs = new ArrayList<>();
            for (String failure : state.skillFailures()) needs.add(failure.replace("\u0000", ": "));
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>You need <gray>" + mm.escapeTags(String.join(", ", needs))));
            return false;
        }
        if (!state.plan().affordable()) {
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>Missing materials: <gray>" + mm.escapeTags(String.join(", ", state.plan().missing()))));
            return false;
        }
        return true;
    }

    /** A click on an option: a colour option asks for the colour first, any other is applied now. */
    private void apply(Player player, String optionKey) {
        ItemStack input = inventory.getItem(menu.inputSlot());
        if (isEmpty(input) || input.getAmount() != 1) return;
        VariantMenu.Entry entry = find(input, optionKey);
        if (entry == null || !precheck(player, input, entry)) return;
        if (entry.option().color() != null) {
            pickColor(player, optionKey, entry.option().color());
            return;
        }
        finish(player, optionKey, null, null, null, -1);
    }

    // ---- colour options ----

    /** Players picking a colour, by the station they picked it at: its item stays while they pick. */
    private static final Map<java.util.UUID, VariantGUI> PICKING = new HashMap<>();

    private void pickColor(Player player, String optionKey, ColorSpec spec) {
        PICKING.put(player.getUniqueId(), this);
        Runnable hex = () -> {
            player.closeInventory();
            ColorDialogs.typeHex(player, menu, spec, ColorText.hex(spec.defaultColor()), null,
                    rgb -> colorPreview(optionKey, rgb),
                    rgb -> {
                        finish(player, optionKey, rgb, "hex", null, -1);
                        endPick(player);
                    },
                    () -> endPick(player));
        };
        Runnable dye = () -> {
            DyeMenuGUI dyeMenu = new DyeMenuGUI(menu.dyeMenu(),
                    item -> {
                        Integer rgb = dyeColor(spec, item);
                        return rgb == null ? null : colorPreview(optionKey, rgb).item();
                    },
                    (inv, slot) -> {
                        Integer rgb = dyeColor(spec, inv.getItem(slot));
                        return rgb != null && finish(player, optionKey, rgb, "dye", inv, slot);
                    },
                    () -> endPick(player));
            player.openInventory(dyeMenu.getInventory());
        };
        if (spec.inputs().size() > 1) {
            player.closeInventory();
            ColorDialogs.choose(player, menu, hex, dye, () -> endPick(player));
        } else if (spec.inputs().contains(ColorSpec.Input.HEX)) {
            hex.run();
        } else {
            dye.run();
        }
    }

    /** Back to the station after picking (or cancelling). */
    private void endPick(Player player) {
        if (PICKING.get(player.getUniqueId()) != this) return;
        PICKING.remove(player.getUniqueId());
        if (!player.isOnline()) return;
        player.openInventory(inventory);
        refresh(player);
    }

    /** A player who quits while picking: the station's item goes back to them if no one else is looking. */
    public static void onQuit(Player player) {
        VariantGUI gui = PICKING.remove(player.getUniqueId());
        if (gui != null && gui.inventory.getViewers().isEmpty()) gui.ReturnItems(player);
    }

    /** The station keeps its item while someone is picking a colour for it, even with no one looking. */
    @Override
    public void ReturnItems(Player player) {
        if (PICKING.containsValue(this)) return;
        super.ReturnItems(player);
    }

    /** The item with the option applied in a colour. */
    private ColorDialogs.Preview colorPreview(String optionKey, int rgb) {
        ItemStack input = inventory.getItem(menu.inputSlot());
        if (isEmpty(input)) return new ColorDialogs.Preview(null, "the item is no longer in the station");
        VariantMenu.Entry entry = find(input, optionKey);
        if (entry == null) return new ColorDialogs.Preview(null, "this look no longer applies to the item");
        try {
            return new ColorDialogs.Preview(run(entry.option().steps(), input, ColorText.variables(rgb)), null);
        } catch (OutputException e) {
            return new ColorDialogs.Preview(null, e.getMessage());
        }
    }

    /** A dye's colour for this option (blended with the item's when the option says so); {@code null} when it isn't an accepted dye. */
    private Integer dyeColor(ColorSpec spec, ItemStack dye) {
        if (isEmpty(dye) || spec.dyeFor(SkysongApis.craftingId(dye)) == null) return null;
        OptionalInt rgb = SkysongApis.items().tags().getInt(dye, spec.dyeTag());
        if (rgb.isEmpty()) return null;
        if (!spec.blend()) return rgb.getAsInt() & 0xFFFFFF;
        ItemStack input = inventory.getItem(menu.inputSlot());
        if (isEmpty(input)) return null;
        try {
            org.bukkit.Color current = PlaceholderParser.resolveColor(spec.current(), data(input), "the item's current colour");
            return current.mixColors(org.bukkit.Color.fromRGB(rgb.getAsInt() & 0xFFFFFF)).asRGB();
        } catch (OutputException e) {
            return rgb.getAsInt() & 0xFFFFFF;
        }
    }

    /**
     * Applies an option: checks again, asks listeners, runs the steps, takes the cost (and the dye), then swaps
     * the item. Nothing is taken unless the steps produced an item.
     *
     * @param color   the picked colour for a colour option, else {@code null}
     * @param dyeInv  the dye menu holding the dye that pays for the colour, else {@code null}
     * @return whether it was applied
     */
    private boolean finish(Player player, String optionKey, Integer color, String source, org.bukkit.inventory.Inventory dyeInv, int dyeSlot) {
        ItemStack input = inventory.getItem(menu.inputSlot());
        if (isEmpty(input) || input.getAmount() != 1) return false;
        VariantMenu.Entry entry = find(input, optionKey);
        if (entry == null || !precheck(player, input, entry)) return false;
        VariantOption option = entry.option();
        MiniMessage mm = SkysongCrafting.GetMM();

        ConsumptionRule dyeRule = null;
        if (dyeInv != null) {
            ItemStack dye = dyeInv.getItem(dyeSlot);
            CostEntry accepted = isEmpty(dye) || option.color() == null ? null : option.color().dyeFor(SkysongApis.craftingId(dye));
            if (accepted == null) return false;
            dyeRule = accepted.rule();
            if (dyeRule.getKind() == ConsumptionRule.Kind.CHARGES
                    && SkysongApis.items().charges().get(dye).orElse(-1) < dyeRule.getCharges()) {
                player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>That dye has no charges left."));
                return false;
            }
        }

        List<VariantCost> costs = new ArrayList<>();
        for (CostEntry cost : option.costs()) costs.add(new VariantCost(cost.ingredient(), cost.amount()));
        WorkstationInfo workstation = reference == null ? null : reference.toInfo();
        VariantApplyEvent event = new VariantApplyEvent(player, workstation, input, entry.setId(), entry.categoryId(), option.id(),
                costs, color, source);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>").append(event.getCancelMessage().orElse(Component.text("You can't change this item right now."))));
            return false;
        }
        List<CostEntry> allCosts = new ArrayList<>(option.costs());
        try {
            for (VariantCost added : event.getAddedCosts()) {
                allCosts.add(VariantSetParser.parseCost(added.ingredient() + "*" + added.amount(), Utils.Instance().getTagMap()));
            }
        } catch (IllegalArgumentException e) {
            SkysongCrafting.Instance().getLogger().warning("A VariantApplyEvent listener added a cost that can't be read: " + e.getMessage());
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>Could not change the item: <gray>a cost can't be read."));
            return false;
        }
        CostPlanner.Plan plan = CostPlanner.plan(allCosts, stacks(player.getInventory()));
        if (!plan.affordable()) {
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>Missing materials: <gray>" + mm.escapeTags(String.join(", ", plan.missing()))));
            return false;
        }
        List<String> paid = new ArrayList<>();
        for (CostPlanner.Take take : plan.takes()) {
            String id = SkysongApis.craftingId(player.getInventory().getItem(take.slot()));
            for (int n = 0; n < take.amount() && id != null; n++) paid.add(id);
        }
        if (dyeInv != null && dyeRule.getKind() == ConsumptionRule.Kind.CONSUME) {
            String id = SkysongApis.craftingId(dyeInv.getItem(dyeSlot));
            if (id != null) paid.add(id);
        }
        ItemStack result;
        try {
            result = run(option.steps(), input, color == null ? Map.of() : ColorText.variables(color), paid);
        } catch (OutputException e) {
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>Could not change the item: <gray>" + mm.escapeTags(e.getMessage())));
            SkysongCrafting.Instance().getLogger().warning("Variant '" + optionKey + "' refused for " + player.getName() + ": " + e.getMessage());
            return false;
        }
        ItemStack before = input.clone();
        if (!pay(player, plan)) {
            player.sendMessage(mm.deserialize(PLUGIN_TAG + "<red>Missing materials."));
            return false;
        }
        if (dyeInv != null) useDye(player, dyeInv, dyeSlot, dyeRule);
        inventory.setItem(menu.inputSlot(), result);
        Bukkit.getPluginManager().callEvent(new VariantAppliedEvent(player, workstation, before, result,
                entry.setId(), entry.categoryId(), option.id()));
        playSound(player, option.sound());
        return true;
    }

    /** A dye is always used up: one item, or its charges for a ^N dye. */
    private static void useDye(Player player, org.bukkit.inventory.Inventory inv, int slot, ConsumptionRule rule) {
        ItemStack dye = inv.getItem(slot);
        if (isEmpty(dye)) return;
        if (rule.getKind() == ConsumptionRule.Kind.CHARGES) {
            SkysongApis.items().charges().add(player, dye, -rule.getCharges());
            inv.setItem(slot, dye);
        } else if (dye.getAmount() > 1) {
            dye.setAmount(dye.getAmount() - 1);
            inv.setItem(slot, dye);
        } else {
            inv.setItem(slot, null);
        }
    }

    /** Takes the planned items and charges from the player's inventory; false (nothing taken) if it changed. */
    private static boolean pay(Player player, CostPlanner.Plan plan) {
        PlayerInventory inv = player.getInventory();
        for (CostPlanner.Take take : plan.takes()) {
            ItemStack item = inv.getItem(take.slot());
            if (isEmpty(item) || item.getAmount() < take.amount()) return false;
            if (take.charges() > 0 && SkysongApis.items().charges().get(item).orElse(-1) < take.charges()) return false;
        }
        for (CostPlanner.Take take : plan.takes()) {
            ItemStack item = inv.getItem(take.slot());
            if (take.charges() > 0) {
                SkysongApis.items().charges().add(player, item, -take.charges());
                inv.setItem(take.slot(), item);
            }
            if (take.amount() > 0) {
                if (item.getAmount() > take.amount()) {
                    item.setAmount(item.getAmount() - take.amount());
                    inv.setItem(take.slot(), item);
                } else {
                    inv.setItem(take.slot(), null);
                }
            }
        }
        return true;
    }

    /** The player's inventory as the cost planner sees it. */
    public static List<CostPlanner.Stack> stacks(PlayerInventory inv) {
        List<CostPlanner.Stack> stacks = new ArrayList<>();
        ItemStack[] contents = inv.getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (isEmpty(item)) continue;
            String id = SkysongApis.craftingId(item);
            if (id == null) continue;
            OptionalInt charges = SkysongApis.items().charges().get(item);
            stacks.add(new CostPlanner.Stack(slot, id, item.getAmount(), charges.orElse(-1)));
        }
        return stacks;
    }

    // ---- helpers ----

    private static ItemStack action(ItemStack item, String action) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        meta.getPersistentDataContainer().set(GUIUtils.ClickableKey, PersistentDataType.STRING, ACTION_PREFIX + action);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack locked(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        meta.getPersistentDataContainer().set(GUIUtils.NonSelectableKey, PersistentDataType.BOOLEAN, true);
        item.setItemMeta(meta);
        return item;
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType() == Material.AIR;
    }

    private static boolean sameItem(ItemStack a, ItemStack b) {
        if (a == null || b == null) return a == b;
        return a.isSimilar(b) && a.getAmount() == b.getAmount();
    }

    private static void click(Player player) {
        Sound sound = Registry.SOUND_EVENT.get(new NamespacedKey("minecraft", "ui.button.click"));
        if (sound != null) player.playSound(player.getLocation(), sound, 0.5f, 1.0f);
    }

    private static void playSound(Player player, String key) {
        Sound sound = null;
        if (key != null) {
            NamespacedKey parsed = NamespacedKey.fromString(key.toLowerCase(java.util.Locale.ROOT));
            if (parsed != null) sound = Registry.SOUND_EVENT.get(parsed);
        }
        if (sound == null) sound = Registry.SOUND_EVENT.get(new NamespacedKey("minecraft", "ui.cartography_table.take_result"));
        if (sound != null) player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
    }
}
