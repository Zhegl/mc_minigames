package me.petr1furious.potatominigames.games.party;

import me.petr1furious.potatominigames.i18n.I18n;

import org.bukkit.Material;

import java.util.List;
import java.util.Random;

/** Recognizable objects with deliberate silhouettes and material-specific details. */
final class BuildMemoryMaterialModels {
    private BuildMemoryMaterialModels() {}

    static BuildMemoryPattern generate(int model, Random random) {
        var b = new BuildMemoryPattern.Builder();
        String color = List.of("RED", "BLUE", "YELLOW", "LIME").get(random.nextInt(4));
        Material concrete = Material.valueOf(color + "_CONCRETE");
        Material wool = Material.valueOf(color + "_WOOL");
        boolean polished = random.nextBoolean();
        Material diorite = polished ? Material.POLISHED_DIORITE : Material.DIORITE;
        Material granite = polished ? Material.POLISHED_GRANITE : Material.GRANITE;
        String sand = random.nextBoolean() ? "SANDSTONE" : "RED_SANDSTONE";
        Material sandstone = Material.valueOf(sand);
        Material sandSlab = Material.valueOf(sand + "_SLAB");
        String key;
        switch (model) {
            case 91 -> {
                key = "gift";
                for (int x = 1; x <= 2; x++)
                    for (int y = 0; y <= 1; y++)
                        for (int z = 1; z <= 2; z++)
                            b.put(x == 1 ? Material.WHITE_WOOL : wool, x, y, z);
                b.put(wool, 1, 2, 1);
                b.put(Material.WHITE_WOOL, 2, 2, 2);
            }
            case 96 -> {
                key = "robot";
                for (int x = 1; x <= 3; x++) {
                    for (int z = 1; z <= 2; z++) b.put(concrete, x, 1, z);
                    b.put(concrete, x, 2, 2);
                }
                for (int x : new int[] {1, 3})
                    for (int z = 1; z <= 2; z++) b.put(Material.GRAY_CONCRETE, x, 0, z);
                for (int x : new int[] {1, 3}) b.put(Material.BLACK_CONCRETE, x, 2, 1);
                b.put(Material.IRON_CHAIN, 2, 3, 2);
            }
            case 97 -> {
                key = "duck";
                for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) b.put(wool, x, 1, z);
                for (int x : new int[] {1, 3}) b.put(Material.ORANGE_WOOL, x, 0, 2);
                for (int y = 2; y <= 3; y++) b.put(wool, 2, y, 1);
                b.put(Material.ORANGE_WOOL, 2, 2, 0);
                b.put(wool, 2, 2, 3);
                for (int x : new int[] {0, 4}) b.put(Material.WHITE_WOOL, x, 1, 2);
            }
            case 99 -> {
                key = "snowman";
                for (int x = 1; x <= 3; x++) b.put(diorite, x, 0, 2);
                for (int z : new int[] {1, 3}) b.put(diorite, 2, 0, z);
                for (int x = 1; x <= 3; x++) b.put(diorite, x, 1, 2);
                b.put(diorite, 2, 2, 2);
                b.put(Material.ORANGE_CONCRETE, 2, 2, 1);
                for (int x = 1; x <= 3; x++)
                    for (int z = 1; z <= 3; z++) b.put(Material.BLACK_WOOL, x, 3, z);
            }
            case 101 -> {
                key = "sandcastle";
                for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) b.put(sandstone, x, 0, z);
                for (int x : new int[] {1, 3})
                    for (int z : new int[] {1, 3}) {
                        for (int y = 1; y <= 2; y++) b.put(sandstone, x, y, z);
                        b.put(sandSlab, x, 3, z);
                    }
                b.put(sandstone, 2, 1, 2);
                b.put(Material.OAK_FENCE, 2, 2, 2);
                b.put(wool, 2, 3, 2);
            }
            case 106 -> {
                key = "elephant";
                for (int x = 1; x <= 5; x++)
                    for (int z = 2; z <= 4; z++)
                        for (int y = 1; y <= 2; y++) b.put(granite, x, y, z);
                for (int x : new int[] {1, 5})
                    for (int z : new int[] {2, 4}) b.put(granite, x, 0, z);
                for (int y = 1; y <= 2; y++) for (int z = 2; z <= 4; z++) b.put(granite, 0, y, z);
                b.put(granite, 0, 0, 3);
                for (int z : new int[] {1, 5})
                    for (int y = 1; y <= 2; y++) b.put(Material.POLISHED_GRANITE, 1, y, z);
                for (int x = 2; x <= 4; x++) b.put(granite, x, 3, 3);
                for (int z : new int[] {2, 4}) b.put(Material.BLACK_CONCRETE, 0, 2, z);
            }
            default -> throw new IllegalArgumentException("Unknown material model: " + model);
        }
        return new BuildMemoryPattern(
                I18n.tr("party.memory_materials." + key), b.blocks, model >= 102 ? 7 : 5);
    }
}
