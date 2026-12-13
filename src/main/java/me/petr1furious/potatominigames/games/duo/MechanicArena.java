package me.petr1furious.potatominigames.games.duo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;

import java.util.ArrayList;
import java.util.List;

final class MechanicArena {
    private static final int Y = 80;
    private static final Material[] KEYS = {
        Material.RED_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.YELLOW_CONCRETE,
        Material.LIME_CONCRETE, Material.PURPLE_CONCRETE, Material.ORANGE_CONCRETE
    };
    private final World world;
    private final List<TextDisplay> labels = new ArrayList<>();

    MechanicArena(World world) {
        this.world = world;
    }

    private static int center(int side) {
        return side == 0 ? -4 : 4;
    }

    Location spawn(int side) {
        return new Location(world, center(side) + .5, Y + 1, 1.5, 180, 4);
    }

    void build() {
        for (int side = 0; side < 2; side++) {
            int mid = center(side);
            for (int x = -4; x <= 4; x++)
                for (int z = -2; z <= 4; z++) {
                    boolean edge = Math.abs(x) == 4 || z == -2 || z == 4;
                    put(
                            mid + x,
                            0,
                            z,
                            Math.abs(x) == 2 ? Material.CUT_COPPER : Material.POLISHED_DEEPSLATE);
                    put(
                            mid + x,
                            6,
                            z,
                            Math.abs(x) == 2 ? Material.SEA_LANTERN : Material.TINTED_GLASS);
                    if (edge)
                        for (int y = 1; y <= 5; y++) {
                            Material m =
                                    y == 1 || y == 5
                                            ? Material.CUT_COPPER
                                            : Material.DEEPSLATE_TILES;
                            if (Math.abs(x) == 4 && z == 1 && y > 1 && y < 5)
                                m = Material.OCHRE_FROGLIGHT;
                            put(mid + x, y, z, m);
                        }
                }
            put(mid, 1, -2, Material.NOTE_BLOCK);
            for (int i = 0; i < KEYS.length; i++) {
                int x = mid - 1 + i % 3, y = 3 - i / 3;
                put(x, y, -2, KEYS[i]);
                labels.add(
                        world.spawn(
                                new Location(world, x + .5, Y + y + .22, -.97),
                                TextDisplay.class,
                                label -> {
                                    label.setPersistent(false);
                                    label.setBrightness(new Display.Brightness(15, 15));
                                    label.text(
                                            Component.text(
                                                    iNumber(x - mid, y), NamedTextColor.WHITE));
                                    label.setShadowed(true);
                                    var t = label.getTransformation();
                                    t.getScale().set(2.3f);
                                    label.setTransformation(t);
                                }));
            }
        }
    }

    private void put(int x, int y, int z, Material material) {
        world.getBlockAt(x, Y + y, z).setType(material, false);
    }

    private static int iNumber(int x, int y) {
        return (3 - y) * 3 + x + 2;
    }

    int key(int side, Block block) {
        if (!world.equals(block.getWorld()) || block.getZ() != -2) return -1;
        int x = block.getX() - center(side), y = block.getY() - Y;
        if (y == 1 && x == 0) return 0;
        if (Math.abs(x) > 1 || (y != 2 && y != 3)) return -1;
        return iNumber(x, y);
    }

    void update(MechanicRound game) {
        for (int side = 0; side < 2; side++) {
            int mid = center(side);
            for (int i = 0; i < 6; i++)
                put(
                        mid + (i < 3 ? -3 : 3),
                        4 - i % 3,
                        -2,
                        i < game.solved() ? Material.SEA_LANTERN : Material.GRAY_CONCRETE);
            for (int i = 0; i < 5; i++)
                put(
                        mid - 2 + i,
                        4,
                        -2,
                        i < game.step()
                                ? Material.LIME_CONCRETE
                                : i >= game.length()
                                        ? Material.DEEPSLATE_TILES
                                        : side == game.mechanic()
                                                ? Material.CYAN_CONCRETE
                                                : Material.YELLOW_CONCRETE);
        }
    }

    void close() {
        labels.forEach(TextDisplay::remove);
        labels.clear();
    }
}
