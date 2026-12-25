package org.skysongdev.skysongCrafting.GUI;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.data.menus.MenuItems;
import org.skysongdev.skysongCrafting.data.menus.MenuLayout;
import org.skysongdev.skysongCrafting.data.variants.ColorSpec;
import org.skysongdev.skysongCrafting.data.variants.ColorText;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * The Minecraft dialog screens of colour options, built with Paper's dialog API (1.21.6+). Paper still marks
 * that API experimental, so all of it is kept in this class.
 * <p>
 * Every button's callback runs on the server's main thread (scheduled), and buttons work once. The dialogs
 * can't be closed with Escape, so the player always ends on Accept or Cancel and goes back to the station.
 */
final class ColorDialogs {
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build();
    private static final String FIELD = "hex";

    private ColorDialogs() {}

    /** The preview of a colour: the item with it applied, or why it can't be applied. */
    record Preview(ItemStack item, String error) {}

    /** Asks whether to type a hex code or use a dye. */
    static void choose(Player player, MenuLayout menu, Runnable hex, Runnable dye, Runnable cancel) {
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(base(menu, List.of(DialogBody.plainMessage(text(menu, "choose", Map.of()))), List.of()))
                .type(DialogType.multiAction(List.of(button(menu, "hex_button", v -> hex.run()), button(menu, "dye_button", v -> dye.run())))
                        .exitAction(button(menu, "cancel_button", v -> cancel.run()))
                        .columns(2)
                        .build()));
        player.showDialog(dialog);
    }

    /**
     * Step 1: the field for the code, with {@code error} under it when the last try wasn't valid.
     *
     * @param preview the item with a colour applied
     * @param accept  called with the colour once the player accepts its preview
     */
    static void typeHex(Player player, MenuLayout menu, ColorSpec spec, String typed, String error,
                        IntFunction<Preview> preview, Consumer<Integer> accept, Runnable cancel) {
        List<DialogBody> body = new ArrayList<>();
        if (error != null) body.add(DialogBody.plainMessage(MenuItems.text(SkysongCrafting.GetMM(), error, Map.of())));
        DialogInput field = DialogInput.text(FIELD, text(menu, "field", Map.of())).initial(typed).maxLength(7).width(200).build();
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(base(menu, body, List.of(field)))
                .type(DialogType.multiAction(List.of(button(menu, "preview_button", view -> {
                            String written = view == null ? "" : String.valueOf(view.getText(FIELD));
                            int rgb = ColorText.parse(written);
                            Map<String, String> values = Map.of("typed", written, "color_hex", rgb < 0 ? written : ColorText.hex(rgb));
                            if (rgb < 0) {
                                typeHex(player, menu, spec, written, fill(menu.dialog("invalid"), values), preview, accept, cancel);
                            } else if (!ColorText.allowed(rgb, spec.palette())) {
                                typeHex(player, menu, spec, written, fill(menu.dialog("not_in_palette"), values), preview, accept, cancel);
                            } else {
                                Preview result = preview.apply(rgb);
                                if (result.item() == null) {
                                    typeHex(player, menu, spec, written, "<red>" + SkysongCrafting.GetMM().escapeTags(result.error()), preview, accept, cancel);
                                } else {
                                    showPreview(player, menu, spec, rgb, result.item(), preview, accept, cancel);
                                }
                            }
                        })))
                        .exitAction(button(menu, "cancel_button", v -> cancel.run()))
                        .build()));
        player.showDialog(dialog);
    }

    /** Step 2: the real item in the colour, with Accept, Change colour and Cancel. */
    private static void showPreview(Player player, MenuLayout menu, ColorSpec spec, int rgb, ItemStack item,
                                    IntFunction<Preview> preview, Consumer<Integer> accept, Runnable cancel) {
        Map<String, String> values = ColorText.variables(rgb);
        DialogBody itemBody = DialogBody.item(item)
                .description(DialogBody.plainMessage(text(menu, "preview_text", values)))
                .showTooltip(true)
                .build();
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(base(menu, List.of(itemBody), List.of()))
                .type(DialogType.multiAction(List.of(
                                button(menu, "accept_button", v -> accept.accept(rgb)),
                                button(menu, "change_button", v -> typeHex(player, menu, spec, ColorText.hex(rgb), null, preview, accept, cancel))))
                        .exitAction(button(menu, "cancel_button", v -> cancel.run()))
                        .columns(2)
                        .build()));
        player.showDialog(dialog);
    }

    private static DialogBase base(MenuLayout menu, List<? extends DialogBody> body, List<? extends DialogInput> inputs) {
        return DialogBase.builder(text(menu, "title", Map.of()))
                .canCloseWithEscape(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .body(body)
                .inputs(inputs)
                .build();
    }

    private static ActionButton button(MenuLayout menu, String name, Consumer<io.papermc.paper.dialog.DialogResponseView> onClick) {
        return ActionButton.builder(text(menu, name, Map.of()))
                .action(DialogAction.customClick((view, audience) ->
                        Bukkit.getScheduler().runTask(SkysongCrafting.Instance(), () -> onClick.accept(view)), ONCE))
                .build();
    }

    private static Component text(MenuLayout menu, String name, Map<String, String> values) {
        return MenuItems.text(SkysongCrafting.GetMM(), menu.dialog(name), values);
    }

    private static String fill(String written, Map<String, String> values) {
        String result = written;
        for (Map.Entry<String, String> value : values.entrySet()) {
            result = result.replace("{" + value.getKey() + "}", SkysongCrafting.GetMM().escapeTags(value.getValue()));
        }
        return result;
    }
}
