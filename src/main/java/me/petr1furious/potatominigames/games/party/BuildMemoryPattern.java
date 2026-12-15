package me.petr1furious.potatominigames.games.party;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;

import java.util.*;

record BuildMemoryPattern(Component title, Map<Cell, MemoryBlock> blocks, int size) {
    static final int FULL_MODELS = 14;
    static final int MODEL_COUNT = 108;

    static List<Integer> smallModels() {
        var models = new ArrayList<Integer>();
        for (int model = 14; model < 20; model++) models.add(model);
        for (int model = 26; model < 50; model++) models.add(model);
        for (int model = 90; model < 96; model++) models.add(model);
        return List.copyOf(models);
    }

    static List<Integer> mediumModels() {
        var models = new ArrayList<Integer>();
        for (int model = 0; model < FULL_MODELS; model++) models.add(model);
        for (int model = 50; model < 66; model++) models.add(model);
        for (int model = 96; model < 102; model++) models.add(model);
        return List.copyOf(models);
    }

    static List<Integer> advancedModels() {
        var models = new ArrayList<Integer>();
        for (int model = 20; model < 26; model++) models.add(model);
        for (int model = 66; model < 90; model++) models.add(model);
        for (int model = 102; model < MODEL_COUNT; model++) models.add(model);
        return List.copyOf(models);
    }

    record Cell(int x, int y, int z) {}

    BuildMemoryPattern(Component title, Map<Cell, MemoryBlock> blocks) {
        this(
                title,
                blocks,
                blocks.keySet().stream().anyMatch(c -> c.x() >= 5 || c.z() >= 5) ? 7 : 5);
    }

    BuildMemoryPattern {
        blocks = Map.copyOf(blocks);
    }

    static int buildSize(int stage) {
        return stage >= 3 ? 7 : 5;
    }

    private static List<Integer> tier(int stage) {
        if (stage <= 1) return smallModels();
        if (stage == 2) return mediumModels();
        if (stage <= 4) return List.of(20, 21, 66, 67, 68, 69, 70, 71, 72, 73, 102, 103);
        if (stage <= 6) return List.of(22, 23, 25, 74, 75, 76, 77, 78, 79, 80, 104, 105);
        return List.of(24, 81, 82, 83, 84, 85, 86, 87, 88, 89, 106, 107);
    }

    static List<Integer> deck(Random random) {
        List<Integer> models = new ArrayList<>();
        for (int stage = 1; stage <= 8; stage++) {
            List<Integer> candidates = new ArrayList<>(tier(stage));
            candidates.removeAll(models);
            if (stage == 2) {
                int openingSize = generate(1, models.getFirst(), new Random(0)).blocks().size();
                candidates.removeIf(
                        m -> generate(2, m, new Random(0)).blocks().size() < openingSize);
            }
            models.add(candidates.get(random.nextInt(candidates.size())));
        }
        // Order each advanced pair by block count without moving builds between tiers.
        for (int start = 2; start < models.size(); start += 2) {
            if (generate(start + 1, models.get(start), new Random(0)).blocks().size()
                    > generate(start + 2, models.get(start + 1), new Random(0)).blocks().size())
                Collections.swap(models, start, start + 1);
        }
        return List.copyOf(models);
    }

    static BuildMemoryPattern generate(int stage, Random random) {
        var candidates = tier(stage);
        return generate(stage, candidates.get(random.nextInt(candidates.size())), random);
    }

    static BuildMemoryPattern generate(int stage, int model, Random random) {
        if (stage <= 1 && !smallModels().contains(model))
            model = smallModels().get(Math.floorMod(model, smallModels().size()));
        if (!classic(model)) {
            int workspace = advancedModels().contains(model) ? 7 : 5;
            return BuildMemoryDesigns.generate(model, random.nextInt(4), workspace)
                    .rotate(random.nextInt(4))
                    .centered();
        }
        // Preserve the original sequence of material draws and rotations for returning models.
        String wood = List.of("OAK", "SPRUCE", "BIRCH", "CHERRY").get(random.nextInt(4));
        Material planks = Material.valueOf(wood + "_PLANKS"),
                fence = Material.valueOf(wood + "_FENCE"),
                sign = Material.valueOf(wood + "_SIGN"),
                stairs = Material.valueOf(wood + "_STAIRS"),
                slab = Material.valueOf(wood + "_SLAB");
        Material stone = random.nextBoolean() ? Material.STONE_BRICKS : Material.BRICKS;
        Material accent =
                List.of(
                                Material.RED_TERRACOTTA,
                                Material.CYAN_TERRACOTTA,
                                Material.YELLOW_TERRACOTTA,
                                Material.GREEN_TERRACOTTA)
                        .get(random.nextInt(4));
        Material light = random.nextBoolean() ? Material.LANTERN : Material.SOUL_LANTERN;
        if (model >= 90)
            return BuildMemoryMaterialModels.generate(model, random)
                    .rotate(random.nextInt(4))
                    .centered();
        Builder b = new Builder();
        Component title;
        switch (model) {
            case 21 -> {
                title = I18n.tr("party.rounds.build_memory.model.market_stall");
                for (int x = 1; x <= 5; x++) {
                    b.put(planks, x, 0, 3);
                    b.put(stone, x, 0, 4);
                }
                for (int x : new int[] {1, 5}) for (int y = 1; y <= 2; y++) b.put(fence, x, y, 3);
                for (int x = 0; x <= 6; x++)
                    for (int z = 2; z <= 3; z++) b.put(x % 2 == 0 ? accent : planks, x, 3, z);
                b.put(sign, 2, 1, 3, "rotation=0");
                b.put(light, 4, 1, 3);
            }
            case 29 -> {
                title = I18n.tr("party.rounds.build_memory.model.furniture_coat_stand");
                for (int x = 1; x <= 3; x++) b.put(planks, x, 0, 2);
                b.put(fence, 2, 1, 2);
                for (int x = 1; x <= 3; x++) b.put(fence, x, 2, 2);
                b.put(accent, 2, 3, 2);
            }
            case 39 -> {
                title = I18n.tr("party.rounds.build_memory.model.garden_mushroom");
                b.put(Material.MUSHROOM_STEM, 2, 0, 2);
                b.put(Material.MUSHROOM_STEM, 2, 1, 2);
                b.put(Material.RED_MUSHROOM_BLOCK, 2, 2, 2);
                b.put(Material.RED_MUSHROOM_BLOCK, 1, 2, 2);
                b.put(Material.RED_MUSHROOM_BLOCK, 3, 2, 2);
                b.put(Material.RED_MUSHROOM_BLOCK, 1, 2, 3);
                b.put(Material.RED_MUSHROOM_BLOCK, 2, 2, 3);
            }
            case 40 -> {
                title = I18n.tr("party.rounds.build_memory.model.garden_birdhouse");
                b.put(fence, 2, 0, 2);
                b.put(fence, 2, 1, 2);
                b.put(planks, 2, 2, 2);
                b.put(stairs, 1, 3, 2, "facing=east");
                b.put(planks, 2, 3, 2);
                b.put(stairs, 3, 3, 2, "facing=west");
                b.put(Material.valueOf(wood + "_WALL_SIGN"), 2, 2, 1, "facing=north");
            }
            case 45 -> {
                title = I18n.tr("party.rounds.build_memory.model.garden_scarecrow");
                b.put(fence, 2, 0, 2);
                b.put(Material.HAY_BLOCK, 2, 1, 2);
                b.put(Material.HAY_BLOCK, 1, 1, 2, "axis=x");
                b.put(Material.HAY_BLOCK, 3, 1, 2, "axis=x");
                b.put(Material.CARVED_PUMPKIN, 2, 2, 2, "facing=north");
                b.put(slab, 2, 3, 2);
            }
            default -> throw new IllegalArgumentException("Unknown model: " + model);
        }
        return new BuildMemoryPattern(title, b.blocks).rotate(random.nextInt(4)).centered();
    }

    static boolean classic(int model) {
        return switch (model) {
            case 21, 29, 39, 40, 45, 91, 96, 97, 99, 101, 106 -> true;
            default -> false;
        };
    }

    BuildMemoryPattern centered() {
        return centered(size);
    }

    BuildMemoryPattern centered(int workspaceSize) {
        if (workspaceSize != 5 && workspaceSize != 7)
            throw new IllegalArgumentException("Build size must be 5 or 7");
        if (blocks.isEmpty()) return new BuildMemoryPattern(title, blocks, workspaceSize);
        int minX = blocks.keySet().stream().mapToInt(Cell::x).min().orElseThrow();
        int maxX = blocks.keySet().stream().mapToInt(Cell::x).max().orElseThrow();
        int minZ = blocks.keySet().stream().mapToInt(Cell::z).min().orElseThrow();
        int maxZ = blocks.keySet().stream().mapToInt(Cell::z).max().orElseThrow();
        if (maxX - minX >= workspaceSize || maxZ - minZ >= workspaceSize)
            throw new IllegalArgumentException("Model does not fit in the workspace");
        int dx = (workspaceSize - (maxX - minX + 1)) / 2 - minX;
        int dz = (workspaceSize - (maxZ - minZ + 1)) / 2 - minZ;
        Map<Cell, MemoryBlock> centered = new LinkedHashMap<>();
        blocks.forEach((c, block) -> centered.put(new Cell(c.x() + dx, c.y(), c.z() + dz), block));
        return new BuildMemoryPattern(title, centered, workspaceSize);
    }

    Map<Material, Integer> inventory() {
        Map<Material, Integer> result = new EnumMap<>(Material.class);
        blocks.values().forEach(b -> result.merge(b.item(), b.itemCount(), Integer::sum));
        return Map.copyOf(result);
    }

    boolean matches(Map<Cell, MemoryBlock> actual) {
        return sameBlocks(blocks, actual);
    }

    static boolean sameBlocks(Map<Cell, MemoryBlock> expected, Map<Cell, MemoryBlock> actual) {
        return expected.size() == actual.size()
                && expected.entrySet().stream()
                        .allMatch(
                                e ->
                                        MemoryBlock.sameForBuild(
                                                e.getValue(), actual.get(e.getKey())));
    }

    BuildMemoryPattern rotate(int turns) {
        Map<Cell, MemoryBlock> rotated = new HashMap<>();
        blocks.forEach(
                (c, block) -> {
                    int x = c.x, z = c.z;
                    for (int i = 0; i < Math.floorMod(turns, 4); i++) {
                        int next = size() - 1 - z;
                        z = x;
                        x = next;
                    }
                    rotated.put(new Cell(x, c.y, z), block.rotate(turns));
                });
        return new BuildMemoryPattern(title, rotated, size);
    }

    static final class Builder {
        final Map<Cell, MemoryBlock> blocks = new LinkedHashMap<>();

        void put(Material m, int x, int y, int z, String... properties) {
            blocks.put(new Cell(x, y, z), MemoryBlock.of(m, properties));
        }
    }
}
