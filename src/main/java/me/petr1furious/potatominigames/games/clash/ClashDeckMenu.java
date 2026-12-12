package me.petr1furious.potatominigames.games.clash;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-viewer 54-slot localized pre-match Deck Builder GUI. Players can pick one of four balanced
 * preset decks or toggle any 8 of the 20 cards to assemble a custom deck, then lock in Ready.
 */
final class ClashDeckMenu {
    private static final int INVENTORY_SIZE = 54;
    private static final int[] PRESET_SLOTS = {1, 3, 5, 7};
    private static final int[] CARD_SLOTS = {
        // Row 1: 9 troops
        9,
        10,
        11,
        12,
        13,
        14,
        15,
        16,
        17,
        // Row 2: 3 remaining troops (18..20) + 3 buildings (22..24)
        18,
        19,
        20,
        22,
        23,
        24,
        // Row 3: 5 spells centered (29..33)
        29,
        30,
        31,
        32,
        33
    };
    private static final int DECK_PREVIEW_START = 36;
    private static final int SUMMARY_SLOT = 44;
    private static final int CLEAR_SLOT = 45;
    private static final int CONFIRM_SLOT = 49;

    enum Action {
        NONE,
        SELECT_PRESET,
        TOGGLE_CARD,
        CLEAR,
        TOGGLE_READY
    }

    record ClickResult(Action action, ClashDeck.Preset preset, ClashCard card) {
        static final ClickResult NONE = new ClickResult(Action.NONE, null, null);
    }

    private static final class Holder implements InventoryHolder {
        final ClashDeckMenu owner;
        final UUID player;
        final Map<Integer, ClashDeck.Preset> presetSlots = new HashMap<>();
        final Map<Integer, ClashCard> cardSlots = new HashMap<>();
        Inventory inventory;

        Holder(ClashDeckMenu owner, UUID player) {
            this.owner = owner;
            this.player = player;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    boolean owns(Inventory inv) {
        return inv != null && inv.getHolder() instanceof Holder holder && holder.owner == this;
    }

    ClickResult inspectClick(Inventory inv, Player player, int slot) {
        if (inv == null
                || player == null
                || !(inv.getHolder() instanceof Holder holder)
                || holder.owner != this
                || !holder.player.equals(player.getUniqueId())) {
            return ClickResult.NONE;
        }
        ClashDeck.Preset preset = holder.presetSlots.get(slot);
        if (preset != null) {
            return new ClickResult(Action.SELECT_PRESET, preset, null);
        }
        ClashCard card = holder.cardSlots.get(slot);
        if (card != null) {
            return new ClickResult(Action.TOGGLE_CARD, null, card);
        }
        if (slot == CLEAR_SLOT) {
            return new ClickResult(Action.CLEAR, null, null);
        }
        if (slot == CONFIRM_SLOT) {
            return new ClickResult(Action.TOGGLE_READY, null, null);
        }
        return ClickResult.NONE;
    }

    void open(Player player, List<ClashCard> selectedCards, boolean ready, int secondsRemaining) {
        Holder holder = new Holder(this, player.getUniqueId());
        Component title =
                I18n.tr("clash.menu.title", selectedCards.size(), Math.max(0, secondsRemaining));
        holder.inventory =
                Bukkit.createInventory(holder, INVENTORY_SIZE, I18n.render(title, player));
        populate(holder, player, selectedCards, ready);
        player.openInventory(holder.inventory);
    }

    void refreshIfOpen(
            Player player, List<ClashCard> selectedCards, boolean ready, int secondsRemaining) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top != null
                && top.getHolder() instanceof Holder holder
                && holder.owner == this
                && holder.player.equals(player.getUniqueId())) {
            populate(holder, player, selectedCards, ready);
        }
    }

    void close(Player player) {
        if (player != null && owns(player.getOpenInventory().getTopInventory())) {
            player.closeInventory();
        }
    }

    ItemStack openerItem(Player viewer) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        item.editMeta(
                meta -> {
                    meta.displayName(
                            plain(I18n.tr("clash.menu.opener.name").color(NamedTextColor.GOLD)));
                    meta.lore(
                            List.of(
                                    plain(
                                            I18n.tr("clash.menu.opener.lore")
                                                    .color(NamedTextColor.GRAY))));
                    meta.setEnchantmentGlintOverride(true);
                });
        return I18n.item(item, viewer);
    }

    private void populate(
            Holder holder, Player viewer, List<ClashCard> selectedCards, boolean ready) {
        holder.inventory.clear();
        holder.presetSlots.clear();
        holder.cardSlots.clear();

        Set<ClashCard> selectedSet = EnumSet.noneOf(ClashCard.class);
        selectedSet.addAll(selectedCards);

        // Row 0: 4 preset decks
        ClashDeck.Preset[] presets = ClashDeck.Preset.values();
        for (int i = 0; i < presets.length && i < PRESET_SLOTS.length; i++) {
            ClashDeck.Preset preset = presets[i];
            int slot = PRESET_SLOTS[i];
            boolean matches =
                    selectedSet.size() == ClashDeck.DECK_SIZE
                            && selectedSet.containsAll(preset.cards());
            holder.presetSlots.put(slot, preset);
            holder.inventory.setItem(slot, I18n.item(buildPresetItem(preset, matches), viewer));
        }

        // Rows 1..3: all 20 cards grouped by Troops / Buildings / Spells
        ClashCard[] allCards = ClashCard.values();
        for (int i = 0; i < allCards.length && i < CARD_SLOTS.length; i++) {
            ClashCard card = allCards[i];
            int slot = CARD_SLOTS[i];
            boolean selected = selectedSet.contains(card);
            boolean full = selectedCards.size() >= ClashDeck.DECK_SIZE;
            holder.cardSlots.put(slot, card);
            holder.inventory.setItem(
                    slot, I18n.item(buildCatalogCardItem(card, selected, full), viewer));
        }

        // Row 4: Selected deck bar (slots 36..43) + Summary (slot 44)
        for (int i = 0; i < ClashDeck.DECK_SIZE; i++) {
            int slot = DECK_PREVIEW_START + i;
            if (i < selectedCards.size()) {
                ClashCard card = selectedCards.get(i);
                holder.cardSlots.put(slot, card);
                holder.inventory.setItem(slot, I18n.item(buildSelectedSlotItem(card), viewer));
            } else {
                holder.inventory.setItem(slot, I18n.item(buildEmptySlotItem(), viewer));
            }
        }
        holder.inventory.setItem(SUMMARY_SLOT, I18n.item(buildSummaryItem(selectedCards), viewer));

        // Row 5: Clear button (45) & Confirm/Ready button (49)
        holder.inventory.setItem(CLEAR_SLOT, I18n.item(buildClearItem(), viewer));
        holder.inventory.setItem(
                CONFIRM_SLOT, I18n.item(buildConfirmItem(selectedCards.size(), ready), viewer));
    }

    private static ItemStack buildPresetItem(ClashDeck.Preset preset, boolean active) {
        ItemStack item = new ItemStack(preset.icon());
        item.editMeta(
                meta -> {
                    meta.displayName(
                            plain(I18n.tr(preset.titleKey()).color(NamedTextColor.GOLD))
                                    .decorate(TextDecoration.BOLD));
                    List<Component> lore = new ArrayList<>();
                    lore.add(plain(I18n.tr(preset.descriptionKey()).color(NamedTextColor.GRAY)));
                    lore.add(
                            plain(
                                    I18n.tr(
                                                    "clash.menu.preset.avg",
                                                    formatAvg(preset.averageCost()))
                                            .color(NamedTextColor.LIGHT_PURPLE)));
                    lore.add(
                            plain(
                                    I18n.tr(
                                                    active
                                                            ? "clash.menu.preset.selected"
                                                            : "clash.menu.preset.click")
                                            .color(
                                                    active
                                                            ? NamedTextColor.GREEN
                                                            : NamedTextColor.AQUA)));
                    meta.lore(lore);
                    meta.setEnchantmentGlintOverride(active);
                });
        return item;
    }

    private static ItemStack buildCatalogCardItem(ClashCard card, boolean selected, boolean full) {
        ItemStack item = new ItemStack(card.icon(), Math.max(1, card.cost()));
        item.editMeta(
                meta -> {
                    meta.displayName(
                            cardDisplayName(
                                    card, selected ? NamedTextColor.GREEN : NamedTextColor.GOLD));
                    List<Component> lore = cardStatsLore(card);
                    if (selected) {
                        lore.add(
                                plain(
                                        I18n.tr("clash.menu.card.selected")
                                                .color(NamedTextColor.GREEN)));
                    } else if (full) {
                        lore.add(plain(I18n.tr("clash.menu.card.full").color(NamedTextColor.RED)));
                    } else {
                        lore.add(plain(I18n.tr("clash.menu.card.add").color(NamedTextColor.AQUA)));
                    }
                    meta.lore(lore);
                    meta.setEnchantmentGlintOverride(selected);
                });
        return item;
    }

    private static ItemStack buildSelectedSlotItem(ClashCard card) {
        ItemStack item = new ItemStack(card.icon(), Math.max(1, card.cost()));
        item.editMeta(
                meta -> {
                    meta.displayName(cardDisplayName(card, NamedTextColor.AQUA));
                    meta.lore(
                            List.of(
                                    plain(
                                            I18n.tr("clash.card.stat.cost", card.cost())
                                                    .color(NamedTextColor.LIGHT_PURPLE)),
                                    plain(
                                            I18n.tr("clash.menu.slot_remove")
                                                    .color(NamedTextColor.RED))));
                    meta.setEnchantmentGlintOverride(true);
                });
        return item;
    }

    private static ItemStack buildEmptySlotItem() {
        ItemStack item = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        item.editMeta(
                meta ->
                        meta.displayName(
                                plain(
                                        I18n.tr("clash.menu.slot_empty")
                                                .color(NamedTextColor.DARK_GRAY))));
        return item;
    }

    private static ItemStack buildSummaryItem(List<ClashCard> selectedCards) {
        ItemStack item = new ItemStack(Material.BOOK);
        double avg = averageCost(selectedCards);
        item.editMeta(
                meta -> {
                    meta.displayName(
                            plain(I18n.tr("clash.menu.info.title").color(NamedTextColor.GOLD)));
                    meta.lore(
                            List.of(
                                    plain(
                                            I18n.tr("clash.menu.info.count", selectedCards.size())
                                                    .color(NamedTextColor.YELLOW)),
                                    plain(
                                            I18n.tr("clash.menu.info.avg", formatAvg(avg))
                                                    .color(NamedTextColor.LIGHT_PURPLE))));
                });
        return item;
    }

    private static ItemStack buildClearItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        item.editMeta(
                meta -> {
                    meta.displayName(plain(I18n.tr("clash.menu.clear").color(NamedTextColor.RED)));
                    meta.lore(
                            List.of(
                                    plain(
                                            I18n.tr("clash.menu.clear.lore")
                                                    .color(NamedTextColor.GRAY))));
                });
        return item;
    }

    private static ItemStack buildConfirmItem(int count, boolean ready) {
        boolean complete = count == ClashDeck.DECK_SIZE;
        Material mat =
                !complete
                        ? Material.REDSTONE_BLOCK
                        : (ready ? Material.LIME_CONCRETE : Material.EMERALD_BLOCK);
        ItemStack item = new ItemStack(mat);
        item.editMeta(
                meta -> {
                    if (!complete) {
                        int missing = ClashDeck.DECK_SIZE - count;
                        meta.displayName(
                                plain(
                                                I18n.tr("clash.menu.confirm.incomplete", missing)
                                                        .color(NamedTextColor.RED))
                                        .decorate(TextDecoration.BOLD));
                    } else if (ready) {
                        meta.displayName(
                                plain(
                                                I18n.tr("clash.menu.confirm.ready")
                                                        .color(NamedTextColor.GREEN))
                                        .decorate(TextDecoration.BOLD));
                        meta.lore(
                                List.of(
                                        plain(
                                                I18n.tr("clash.menu.confirm.lore_ready")
                                                        .color(NamedTextColor.GRAY))));
                        meta.setEnchantmentGlintOverride(true);
                    } else {
                        meta.displayName(
                                plain(
                                                I18n.tr("clash.menu.confirm.click")
                                                        .color(NamedTextColor.GREEN))
                                        .decorate(TextDecoration.BOLD));
                        meta.lore(
                                List.of(
                                        plain(
                                                I18n.tr("clash.menu.confirm.lore_click")
                                                        .color(NamedTextColor.GRAY))));
                    }
                });
        return item;
    }

    /** Builds a fresh localized hotbar item for a playable card in slots 0..3. */
    static ItemStack buildHandCardItem(ClashCard card, int wholeElixir, Player viewer) {
        boolean affordable = wholeElixir >= card.cost();
        ItemStack item = new ItemStack(card.icon(), Math.max(1, card.cost()));
        item.editMeta(
                meta -> {
                    meta.displayName(
                            cardDisplayName(
                                    card, affordable ? NamedTextColor.GOLD : NamedTextColor.GRAY));
                    List<Component> lore = cardStatsLore(card);
                    if (affordable) {
                        lore.add(
                                plain(
                                        I18n.tr("clash.hotbar.card.ready")
                                                .color(NamedTextColor.GREEN)));
                    } else {
                        lore.add(
                                plain(
                                        I18n.tr(
                                                        "clash.hotbar.card.low_elixir",
                                                        card.cost() - wholeElixir)
                                                .color(NamedTextColor.RED)));
                    }
                    meta.lore(lore);
                    meta.setEnchantmentGlintOverride(affordable);
                });
        return I18n.item(item, viewer);
    }

    /** Builds a fresh localized preview item for the Next Card in hotbar slot 4. */
    static ItemStack buildNextCardItem(ClashCard card, Player viewer) {
        ItemStack item = new ItemStack(card.icon(), Math.max(1, card.cost()));
        item.editMeta(
                meta -> {
                    meta.displayName(
                            plain(
                                    I18n.tr("clash.hotbar.next.title", I18n.tr(card.titleKey()))
                                            .color(NamedTextColor.AQUA)));
                    meta.lore(
                            List.of(
                                    plain(
                                            I18n.tr("clash.card.stat.cost", card.cost())
                                                    .color(NamedTextColor.LIGHT_PURPLE)),
                                    plain(
                                            I18n.tr("clash.hotbar.next.lore")
                                                    .color(NamedTextColor.GRAY))));
                });
        return I18n.item(item, viewer);
    }

    /** Builds a fresh localized deck status book for hotbar slot 6. */
    static ItemStack buildDeckBookItem(ClashDeck deck, Player viewer) {
        ItemStack item = new ItemStack(Material.BOOK);
        item.editMeta(
                meta -> {
                    meta.displayName(
                            plain(
                                    I18n.tr(
                                                    "clash.hotbar.deck.title",
                                                    formatAvg(deck.averageCost()))
                                            .color(NamedTextColor.GOLD)));
                    List<Component> lore = new ArrayList<>();
                    lore.add(
                            plain(
                                    I18n.tr("clash.hotbar.deck.lore_controls")
                                            .color(NamedTextColor.YELLOW)));
                    for (ClashCard card : deck.allCards()) {
                        lore.add(
                                plain(
                                        Component.text("• ", NamedTextColor.DARK_GRAY)
                                                .append(
                                                        I18n.tr(card.titleKey())
                                                                .color(NamedTextColor.WHITE))
                                                .append(
                                                        Component.text(
                                                                " (" + card.cost() + ")",
                                                                NamedTextColor.LIGHT_PURPLE))));
                    }
                    meta.lore(lore);
                });
        return I18n.item(item, viewer);
    }

    /** Builds a fresh localized quick-emote item for hotbar slot 8. */
    static ItemStack buildEmoteItem(String emoteKey, Player viewer) {
        ItemStack item = new ItemStack(Material.NAME_TAG);
        item.editMeta(
                meta -> {
                    meta.displayName(
                            plain(
                                    I18n.tr("clash.hotbar.emote.title", I18n.tr(emoteKey))
                                            .color(NamedTextColor.YELLOW)));
                    meta.lore(
                            List.of(
                                    plain(
                                            I18n.tr("clash.hotbar.emote.lore")
                                                    .color(NamedTextColor.GRAY))));
                });
        return I18n.item(item, viewer);
    }

    static List<Component> cardStatsLore(ClashCard card) {
        List<Component> lore = new ArrayList<>();
        lore.add(
                plain(
                        I18n.tr("clash.card.stat.cost", card.cost())
                                .color(NamedTextColor.LIGHT_PURPLE)
                                .append(Component.text(" · ", NamedTextColor.DARK_GRAY))
                                .append(
                                        categoryLabel(card.category())
                                                .color(NamedTextColor.AQUA))));
        if (card.isTroop()) {
            lore.add(
                    plain(
                            I18n.tr(
                                            "clash.card.stat.troop",
                                            (int) Math.round(card.hp()),
                                            (int) Math.round(card.damage()),
                                            card.count())
                                    .color(NamedTextColor.YELLOW)));
        } else if (card.isBuilding()) {
            if (card == ClashCard.TOMBSTONE) {
                lore.add(
                        plain(
                                I18n.tr(
                                                "clash.card.stat.spawner",
                                                (int) Math.round(card.hp()),
                                                card.lifetimeSeconds())
                                        .color(NamedTextColor.YELLOW)));
            } else {
                lore.add(
                        plain(
                                I18n.tr(
                                                "clash.card.stat.building",
                                                (int) Math.round(card.hp()),
                                                (int) Math.round(card.damage()),
                                                card.lifetimeSeconds())
                                        .color(NamedTextColor.YELLOW)));
            }
        } else if (card == ClashCard.GOBLIN_BARREL) {
            lore.add(
                    plain(
                            I18n.tr("clash.card.stat.barrel", card.count())
                                    .color(NamedTextColor.YELLOW)));
        } else {
            lore.add(
                    plain(
                            I18n.tr(
                                            "clash.card.stat.spell",
                                            (int) Math.round(card.damage()),
                                            formatRadius(card.spellRadius()))
                                    .color(NamedTextColor.YELLOW)));
        }
        if (card.targetRule() != ClashCard.TargetRule.NONE) {
            lore.add(
                    plain(
                            I18n.tr("clash.card.stat.target", targetLabel(card.targetRule()))
                                    .color(NamedTextColor.GRAY)));
        }
        if (card.flying()) {
            lore.add(plain(I18n.tr("clash.card.stat.flying").color(NamedTextColor.AQUA)));
        } else if (card.jumpsRiver()) {
            lore.add(plain(I18n.tr("clash.card.stat.jumps_river").color(NamedTextColor.GOLD)));
        }
        lore.add(plain(I18n.tr(card.descriptionKey()).color(NamedTextColor.GRAY)));
        return lore;
    }

    private static Component cardDisplayName(ClashCard card, NamedTextColor color) {
        return plain(
                I18n.tr(card.titleKey())
                        .color(color)
                        .append(
                                Component.text(
                                        " [" + card.cost() + "]", NamedTextColor.LIGHT_PURPLE)));
    }

    private static Component categoryLabel(ClashCard.Category category) {
        return I18n.tr(
                switch (category) {
                    case TROOP -> "clash.category.troop";
                    case BUILDING -> "clash.category.building";
                    case SPELL -> "clash.category.spell";
                });
    }

    private static Component targetLabel(ClashCard.TargetRule rule) {
        return I18n.tr(
                switch (rule) {
                    case GROUND -> "clash.target.ground";
                    case AIR_AND_GROUND -> "clash.target.air_and_ground";
                    case BUILDINGS_ONLY -> "clash.target.buildings_only";
                    case NONE -> "clash.target.none";
                });
    }

    private static double averageCost(List<ClashCard> cards) {
        if (cards.isEmpty()) {
            return 0.0;
        }
        int sum = 0;
        for (ClashCard card : cards) {
            sum += card.cost();
        }
        return sum / (double) cards.size();
    }

    static String formatAvg(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String formatRadius(double blocks) {
        return String.format(Locale.ROOT, "%.1f", blocks / 2.0);
    }

    private static Component plain(Component component) {
        return component.decoration(TextDecoration.ITALIC, false);
    }
}
