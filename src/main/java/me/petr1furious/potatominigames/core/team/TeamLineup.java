package me.petr1furious.potatominigames.core.team;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import java.util.*;

/** Team numbers are independent of the finite wool palette. */
public final class TeamLineup {
    public enum Rule {
        PAIRS,
        SPREAD,
        TWO_SIDES
    }

    private final Rule rule;
    private final List<TeamColor> palette;
    private final Map<UUID, Integer> picks = new LinkedHashMap<>();

    public TeamLineup(Rule rule, List<TeamColor> palette) {
        this.rule = rule;
        this.palette = List.copyOf(palette);
    }

    public boolean pairs() {
        return rule == Rule.PAIRS;
    }

    public int slot(UUID id) {
        return picks.getOrDefault(id, -1);
    }

    public TeamColor color(int slot) {
        return palette.get(slot % palette.size());
    }

    public Component label(int slot) {
        var color = color(slot);
        return slot < palette.size()
                ? color.displayNameComponent()
                : I18n.tr("core.team.numbered", slot + 1, color.displayNameComponent())
                        .color(color.textColor());
    }

    public int slots() {
        if (rule == Rule.TWO_SIDES) return 2;
        int last = picks.values().stream().mapToInt(i -> i).max().orElse(-1);
        return Math.max(palette.size(), Math.max(last + 1, picks.size() + 1));
    }

    public List<UUID> members(int slot) {
        return picks.keySet().stream().filter(id -> slot(id) == slot).toList();
    }

    public void remove(UUID id) {
        picks.remove(id);
    }

    public boolean pick(UUID id, int slot) {
        if (slot < 0 || slot >= slots() || pairs() && slot(id) != slot && members(slot).size() >= 2)
            return false;
        picks.put(id, slot);
        return true;
    }

    public int auto(UUID id) {
        remove(id);
        var counts = new LinkedHashMap<Integer, Integer>();
        for (int slot : picks.values()) counts.merge(slot, 1, Integer::sum);
        int slot = 0;
        if (rule == Rule.TWO_SIDES) {
            if (counts.getOrDefault(0, 0) > counts.getOrDefault(1, 0)) slot = 1;
        } else {
            while (counts.containsKey(slot)) slot++;
            if (pairs())
                for (var entry : counts.entrySet())
                    if (entry.getValue() == 1) {
                        slot = entry.getKey();
                        break;
                    }
        }
        picks.put(id, slot);
        return slot;
    }

    public boolean ready() {
        int teams = new HashSet<>(picks.values()).size();
        return pairs() ? picks.size() > teams : teams >= 2;
    }

    /** Never split a pair at the player limit. */
    public Map<UUID, Integer> roster(List<UUID> online, int max) {
        var chosen = new LinkedHashMap<UUID, Integer>();
        var available = new HashSet<>(online);
        for (UUID id : online) {
            int slot = slot(id);
            if (slot < 0 || chosen.containsKey(id)) continue;
            if (pairs()) {
                var pair = members(slot);
                if (pair.size() != 2 || !available.containsAll(pair)) continue;
                if (max > 0 && chosen.size() + 2 > max) break;
                for (UUID member : pair) chosen.put(member, slot);
            } else {
                if (max > 0 && chosen.size() >= max) break;
                chosen.put(id, slot);
            }
        }
        return chosen;
    }
}
