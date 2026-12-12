package me.petr1furious.potatominigames.games.clash;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Color;

import java.util.Locale;

enum ClashTeam {
    BLUE(-1, NamedTextColor.BLUE, Color.fromRGB(0x3B82F6), BossBar.Color.BLUE),
    RED(1, NamedTextColor.RED, Color.fromRGB(0xEF4444), BossBar.Color.RED);

    private final int sign;
    private final NamedTextColor color;
    private final Color bukkitColor;
    private final BossBar.Color bossBarColor;

    ClashTeam(int sign, NamedTextColor color, Color bukkitColor, BossBar.Color bossBarColor) {
        this.sign = sign;
        this.color = color;
        this.bukkitColor = bukkitColor;
        this.bossBarColor = bossBarColor;
    }

    ClashTeam opposite() {
        return this == BLUE ? RED : BLUE;
    }

    NamedTextColor color() {
        return color;
    }

    Color bukkitColor() {
        return bukkitColor;
    }

    BossBar.Color bossBarColor() {
        return bossBarColor;
    }

    /** -1 for BLUE (Z &lt; 0), +1 for RED (Z &gt; 0). */
    int sign() {
        return sign;
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String i18nKey() {
        return "clash.team." + id();
    }
}
