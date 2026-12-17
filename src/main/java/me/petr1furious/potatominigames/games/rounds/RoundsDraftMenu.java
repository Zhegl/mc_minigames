package me.petr1furious.potatominigames.games.rounds;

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
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-viewer draft chest menus: 45-slot starter weapon draft and 54-slot sequential shared-pool
 * between-round draft.
 */
final class RoundsDraftMenu {
    private static final int INVENTORY_SIZE = 45;
    private static final int INVENTORY_SIZE_SHARED = 54;
    private static final int PROGRESS_SLOT = 39;
    private static final int BUILD_SLOT = 41;
    private static final int SHARED_QUEUE_SLOT = 48;
    private static final int SHARED_BUILD_SLOT = 50;
    private static final int MAX_BUILD_LINES = 12;
    private static final int[] BORDER_SLOTS = {
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 17, 18, 26, 27, 35, 36, 37, 38, 40, 42, 43, 44
    };
    private static final int[] SHARED_BORDER_SLOTS = {
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 17, 18, 26, 27, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45,
        46, 47, 49, 51, 52, 53
    };

    enum Action {
        NONE,
        PICK,
        REROLL
    }

    record ClickResult(Action action, int choiceIndex) {
        static final ClickResult NONE = new ClickResult(Action.NONE, -1);
    }

    private static final class Holder implements InventoryHolder {
        final RoundsDraftMenu owner;
        final UUID player;
        final Map<Integer, Integer> choiceSlots = new HashMap<>();
        final boolean isCurrentPicker;
        Inventory inventory;

        Holder(RoundsDraftMenu owner, UUID player, boolean isCurrentPicker) {
            this.owner = owner;
            this.player = player;
            this.isCurrentPicker = isCurrentPicker;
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
                || !holder.player.equals(player.getUniqueId())
                || !holder.isCurrentPicker) {
            return ClickResult.NONE;
        }
        Integer index = holder.choiceSlots.get(slot);
        if (index != null) {
            return new ClickResult(Action.PICK, index);
        }
        return ClickResult.NONE;
    }

    void open(
            Player player,
            List<RoundsCard> offer,
            int pickNumber,
            int totalPicks,
            int rerolls,
            boolean underdog,
            Map<RoundsCard, Integer> ownedStacks,
            List<RoundsCard> ownedWeapons,
            boolean weaponOnly) {
        open(
                player,
                offer,
                pickNumber,
                totalPicks,
                rerolls,
                underdog,
                ownedStacks,
                ownedWeapons,
                weaponOnly,
                Map.of());
    }

    void open(
            Player player,
            List<RoundsCard> offer,
            int pickNumber,
            int totalPicks,
            int rerolls,
            boolean underdog,
            Map<RoundsCard, Integer> ownedStacks,
            List<RoundsCard> ownedWeapons,
            boolean weaponOnly,
            Map<RoundsCard, String> counterHints) {
        Holder holder = new Holder(this, player.getUniqueId(), true);
        Component title =
                totalPicks == 1
                        ? I18n.tr(
                                weaponOnly
                                        ? "rounds.draft.title_weapon_single"
                                        : "rounds.draft.title_single")
                        : I18n.tr(
                                weaponOnly ? "rounds.draft.title_weapon" : "rounds.draft.title",
                                pickNumber,
                                totalPicks);
        holder.inventory =
                Bukkit.createInventory(holder, INVENTORY_SIZE, I18n.render(title, player));

        ItemStack borderPane = buildBorderPane();
        for (int borderSlot : BORDER_SLOTS) {
            holder.inventory.setItem(borderSlot, borderPane);
        }

        int[] slots = choiceSlotsFor(offer.size());
        int count = Math.min(offer.size(), slots.length);
        for (int i = 0; i < count; i++) {
            RoundsCard card = offer.get(i);
            int slot = slots[i];
            int current = ownedStacks != null ? ownedStacks.getOrDefault(card, 0) : 0;
            String hintKey = counterHints != null ? counterHints.get(card) : null;
            holder.choiceSlots.put(slot, i);
            holder.inventory.setItem(slot, buildCardItem(card, current, hintKey, true, player));
            holder.inventory.setItem(slot + 9, buildRarityPane(card.rarity, player));
        }

        holder.inventory.setItem(
                PROGRESS_SLOT,
                I18n.item(buildProgressItem(pickNumber, totalPicks, underdog), player));
        holder.inventory.setItem(
                BUILD_SLOT, I18n.item(buildSummaryBook(ownedStacks, ownedWeapons), player));

        player.openInventory(holder.inventory);
    }

    void openShared(
            Player viewer,
            RoundsDraftEngine.SharedDraftState shared,
            Map<UUID, String> playerNames,
            long turnSecondsLeft,
            Map<RoundsCard, Integer> ownedStacks,
            List<RoundsCard> ownedWeapons) {
        if (viewer == null || shared == null) return;
        UUID currentPicker = shared.currentPicker();
        boolean isCurrentPicker = viewer.getUniqueId().equals(currentPicker);
        String currentPickerName =
                currentPicker == null
                        ? "?"
                        : (playerNames != null
                                ? playerNames.getOrDefault(currentPicker, "?")
                                : "?");

        Holder holder = new Holder(this, viewer.getUniqueId(), isCurrentPicker);
        Component title =
                isCurrentPicker
                        ? I18n.tr("rounds.draft.turn_yours", Math.max(0L, turnSecondsLeft))
                                .color(NamedTextColor.GOLD)
                        : I18n.tr(
                                        "rounds.draft.turn_waiting",
                                        currentPickerName,
                                        Math.max(0L, turnSecondsLeft))
                                .color(NamedTextColor.YELLOW);
        holder.inventory =
                Bukkit.createInventory(holder, INVENTORY_SIZE_SHARED, I18n.render(title, viewer));

        ItemStack borderPane = buildBorderPane();
        for (int borderSlot : SHARED_BORDER_SLOTS) {
            holder.inventory.setItem(borderSlot, borderPane);
        }

        int[] slots = sharedSlotsFor(shared.pool.size());
        int count = Math.min(shared.pool.size(), slots.length);
        for (int i = 0; i < count; i++) {
            RoundsCard card = shared.pool.get(i);
            int slot = slots[i];
            if (shared.claimedBy.containsKey(i)) {
                UUID claimer = shared.claimedBy.get(i);
                String claimerName =
                        playerNames != null ? playerNames.getOrDefault(claimer, "?") : "?";
                boolean byViewer = viewer.getUniqueId().equals(claimer);
                holder.inventory.setItem(
                        slot, buildClaimedPane(card, claimerName, byViewer, viewer));
            } else {
                int current = ownedStacks != null ? ownedStacks.getOrDefault(card, 0) : 0;
                if (isCurrentPicker) {
                    holder.choiceSlots.put(slot, i);
                }
                holder.inventory.setItem(
                        slot, buildCardItem(card, current, null, isCurrentPicker, viewer));
            }
        }

        holder.inventory.setItem(
                SHARED_QUEUE_SLOT,
                I18n.item(buildQueueItem(shared, playerNames, viewer.getUniqueId()), viewer));
        holder.inventory.setItem(
                SHARED_BUILD_SLOT, I18n.item(buildSummaryBook(ownedStacks, ownedWeapons), viewer));

        viewer.openInventory(holder.inventory);
    }

    ItemStack openerItem(Player viewer) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        item.editMeta(
                meta -> {
                    meta.displayName(
                            I18n.tr("rounds.draft.opener_name").color(NamedTextColor.GOLD));
                    meta.lore(
                            List.of(
                                    I18n.tr("rounds.draft.opener_lore")
                                            .color(NamedTextColor.GRAY)));
                });
        return I18n.item(item, viewer);
    }

    void close(Player player) {
        if (player != null && owns(player.getOpenInventory().getTopInventory())) {
            player.closeInventory();
        }
    }

    private static int[] choiceSlotsFor(int offerSize) {
        return switch (offerSize) {
            case 0 -> new int[0];
            case 1 -> new int[] {13};
            case 2 -> new int[] {12, 14};
            case 3 -> new int[] {11, 13, 15};
            default -> new int[] {10, 12, 14, 16};
        };
    }

    private static int[] sharedSlotsFor(int poolSize) {
        int count = Math.min(21, Math.max(0, poolSize));
        if (count == 0) return new int[0];
        if (count <= 7) {
            return centerRow(19, count);
        }
        if (count <= 14) {
            int row1 = (count + 1) / 2;
            int row2 = count - row1;
            return concat(centerRow(10, row1), centerRow(19, row2));
        }
        int row1 = Math.min(7, (count + 2) / 3);
        int rem = count - row1;
        int row2 = Math.min(7, (rem + 1) / 2);
        int row3 = count - row1 - row2;
        return concat(centerRow(10, row1), centerRow(19, row2), centerRow(28, row3));
    }

    private static int[] centerRow(int base, int count) {
        return switch (count) {
            case 1 -> new int[] {base + 3};
            case 2 -> new int[] {base + 2, base + 4};
            case 3 -> new int[] {base + 1, base + 3, base + 5};
            case 4 -> new int[] {base, base + 2, base + 4, base + 6};
            case 5 -> new int[] {base + 1, base + 2, base + 3, base + 4, base + 5};
            case 6 -> new int[] {base, base + 1, base + 2, base + 4, base + 5, base + 6};
            case 7 -> new int[] {base, base + 1, base + 2, base + 3, base + 4, base + 5, base + 6};
            default -> new int[0];
        };
    }

    private static int[] concat(int[]... parts) {
        int len = 0;
        for (int[] p : parts) len += p.length;
        int[] out = new int[len];
        int pos = 0;
        for (int[] p : parts) {
            System.arraycopy(p, 0, out, pos, p.length);
            pos += p.length;
        }
        return out;
    }

    private static ItemStack buildClaimedPane(
            RoundsCard card, String claimerName, boolean byViewer, Player viewer) {
        Material mat =
                byViewer ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
        ItemStack pane = new ItemStack(mat);
        pane.editMeta(
                meta -> {
                    meta.displayName(card.title().decoration(TextDecoration.ITALIC, false));
                    meta.lore(
                            List.of(
                                    I18n.tr("rounds.draft.claimed_by", claimerName)
                                            .color(
                                                    byViewer
                                                            ? NamedTextColor.GREEN
                                                            : NamedTextColor.GRAY)
                                            .decoration(TextDecoration.ITALIC, false)));
                });
        return viewer != null ? I18n.item(pane, viewer) : I18n.item(pane, Locale.ENGLISH);
    }

    private static ItemStack buildQueueItem(
            RoundsDraftEngine.SharedDraftState shared,
            Map<UUID, String> playerNames,
            UUID viewerId) {
        ItemStack item = new ItemStack(Material.PAPER);
        List<Component> lines = new ArrayList<>(shared.pickOrder.size());
        for (int i = 0; i < shared.pickOrder.size(); i++) {
            UUID id = shared.pickOrder.get(i);
            String name = playerNames != null ? playerNames.getOrDefault(id, "?") : "?";
            boolean isViewer = id.equals(viewerId);
            if (i < shared.currentIndex) {
                lines.add(
                        Component.text("✓ " + (i + 1) + ". " + name, NamedTextColor.GREEN)
                                .decoration(TextDecoration.ITALIC, false));
            } else if (i == shared.currentIndex) {
                lines.add(
                        Component.text(
                                        "▶ " + (i + 1) + ". " + name,
                                        isViewer ? NamedTextColor.GOLD : NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false));
            } else {
                lines.add(
                        Component.text(
                                        "  " + (i + 1) + ". " + name,
                                        isViewer ? NamedTextColor.AQUA : NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false));
            }
        }
        item.editMeta(
                meta -> {
                    meta.displayName(
                            I18n.tr("rounds.draft.queue_title")
                                    .color(NamedTextColor.GOLD)
                                    .decoration(TextDecoration.ITALIC, false));
                    meta.lore(lines);
                });
        return item;
    }

    private static ItemStack buildBorderPane() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        pane.editMeta(
                meta -> {
                    meta.displayName(Component.empty());
                    meta.setHideTooltip(true);
                });
        return pane;
    }

    private static ItemStack buildRarityPane(CardRarity rarity, Player viewer) {
        Material material =
                switch (rarity) {
                    case COMMON -> Material.WHITE_STAINED_GLASS_PANE;
                    case RARE -> Material.LIGHT_BLUE_STAINED_GLASS_PANE;
                    case EPIC -> Material.MAGENTA_STAINED_GLASS_PANE;
                    case LEGENDARY -> Material.YELLOW_STAINED_GLASS_PANE;
                    case CURSED -> Material.RED_STAINED_GLASS_PANE;
                };
        ItemStack pane = new ItemStack(material);
        pane.editMeta(
                meta -> meta.displayName(rarity.label().decoration(TextDecoration.ITALIC, false)));
        return viewer != null ? I18n.item(pane, viewer) : I18n.item(pane, Locale.ENGLISH);
    }

    private static ItemStack buildCardItem(
            RoundsCard card,
            int currentStacks,
            String counterHintKey,
            boolean canPick,
            Player viewer) {
        ItemStack icon = new ItemStack(card.icon);
        boolean glint =
                card.rarity == CardRarity.EPIC
                        || card.rarity == CardRarity.LEGENDARY
                        || card.rarity == CardRarity.CURSED;
        icon.editMeta(
                meta -> {
                    meta.displayName(card.title().decoration(TextDecoration.ITALIC, false));
                    Component header =
                            card.rarity
                                    .label()
                                    .append(Component.text(" • ", NamedTextColor.DARK_GRAY))
                                    .append(card.rolesLabel());
                    if (currentStacks > 0) {
                        header =
                                header.append(Component.text(" • ", NamedTextColor.DARK_GRAY))
                                        .append(
                                                I18n.tr(
                                                                "rounds.draft.stack",
                                                                currentStacks,
                                                                card.maxStacks)
                                                        .color(NamedTextColor.YELLOW));
                    }
                    List<Component> lore = new ArrayList<>();
                    lore.add(header.decoration(TextDecoration.ITALIC, false));
                    lore.add(Component.empty());
                    lore.addAll(
                            RoundsText.wrapLore(
                                    card.description(),
                                    viewer,
                                    RoundsText.DEFAULT_LORE_WIDTH,
                                    NamedTextColor.GRAY));
                    if (counterHintKey != null && !counterHintKey.isBlank()) {
                        lore.add(Component.empty());
                        lore.addAll(
                                RoundsText.wrapLore(
                                        I18n.tr(counterHintKey),
                                        viewer,
                                        RoundsText.DEFAULT_LORE_WIDTH,
                                        NamedTextColor.YELLOW));
                    }
                    lore.add(Component.empty());
                    lore.add(
                            (canPick
                                            ? I18n.tr("rounds.draft.click")
                                                    .color(NamedTextColor.GREEN)
                                            : I18n.tr("rounds.draft.wait_turn_lore")
                                                    .color(NamedTextColor.YELLOW))
                                    .decoration(TextDecoration.ITALIC, false));
                    meta.lore(lore);
                    meta.setEnchantmentGlintOverride(glint);
                });
        return viewer != null ? I18n.item(icon, viewer) : I18n.item(icon, Locale.ENGLISH);
    }

    private static ItemStack buildProgressItem(int pickNumber, int totalPicks, boolean underdog) {
        ItemStack item = new ItemStack(Material.CLOCK);
        item.editMeta(
                meta -> {
                    Component title =
                            totalPicks == 1
                                    ? I18n.tr("rounds.draft.progress_single")
                                    : I18n.tr("rounds.draft.progress", pickNumber, totalPicks);
                    meta.displayName(title.color(NamedTextColor.AQUA));
                    if (underdog) {
                        meta.lore(
                                List.of(
                                        I18n.tr("rounds.draft.underdog")
                                                .color(NamedTextColor.GOLD)));
                    }
                });
        return item;
    }

    private static ItemStack buildSummaryBook(
            Map<RoundsCard, Integer> ownedStacks, List<RoundsCard> ownedWeapons) {
        ItemStack book = new ItemStack(Material.BOOK);
        List<Component> lines = new ArrayList<>();

        Set<RoundsCard> weapons = new LinkedHashSet<>();
        if (ownedWeapons != null) {
            weapons.addAll(ownedWeapons);
        }
        List<Map.Entry<RoundsCard, Integer>> perks = new ArrayList<>();
        if (ownedStacks != null) {
            for (var entry : ownedStacks.entrySet()) {
                RoundsCard card = entry.getKey();
                int stacks = entry.getValue() == null ? 0 : entry.getValue();
                if (stacks <= 0) continue;
                if (card.isWeapon()) {
                    weapons.add(card);
                } else {
                    perks.add(entry);
                }
            }
        }

        List<Component> allCardLines = new ArrayList<>();
        for (RoundsCard weapon : weapons) {
            allCardLines.add(weapon.title());
        }
        for (var entry : perks) {
            RoundsCard perk = entry.getKey();
            int stacks = entry.getValue();
            Component line = perk.title();
            if (stacks > 1) {
                line = line.append(Component.text(" x" + stacks, NamedTextColor.GRAY));
            }
            allCardLines.add(line);
        }

        if (allCardLines.isEmpty()) {
            lines.add(I18n.tr("rounds.draft.build_empty").color(NamedTextColor.GRAY));
        } else {
            int shown = Math.min(MAX_BUILD_LINES, allCardLines.size());
            for (int i = 0; i < shown; i++) {
                lines.add(allCardLines.get(i));
            }
            if (allCardLines.size() > MAX_BUILD_LINES) {
                lines.add(
                        I18n.tr("rounds.draft.build_more", allCardLines.size() - MAX_BUILD_LINES)
                                .color(NamedTextColor.DARK_GRAY));
            }
            lines.add(
                    I18n.tr("rounds.draft.build_summary", weapons.size(), perks.size())
                            .color(NamedTextColor.YELLOW));
        }

        book.editMeta(
                meta -> {
                    meta.displayName(
                            I18n.tr("rounds.draft.build_title").color(NamedTextColor.AQUA));
                    meta.lore(lines);
                });
        return book;
    }
}
