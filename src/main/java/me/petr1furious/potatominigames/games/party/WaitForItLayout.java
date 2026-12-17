package me.petr1furious.potatominigames.games.party;

import static org.bukkit.Material.*;

import me.petr1furious.potatominigames.games.party.WaitForItRound.Task;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Farmland;

import java.util.*;

/** One shared layout, or translated copies on adjacent open plots for mutable objectives. */
final class WaitForItLayout {
    record Point(int x, int y, int z) {}

    final Map<Point, Material> tiles = new LinkedHashMap<>();
    final Map<Point, Material> placements = new LinkedHashMap<>();
    final Set<Point> breakable = new HashSet<>();
    final List<Point> route = new ArrayList<>();
    final Set<Point> choicesToClick = new HashSet<>();
    final Set<Point> targets = new HashSet<>();
    Material sample;
    int fieldRadius;

    private static final List<Material> COLORS =
            List.of(LIME_CONCRETE, YELLOW_CONCRETE, RED_CONCRETE);

    static WaitForItLayout generate(Task task, int players, Random random) {
        var layout = new WaitForItLayout();
        layout.build(task, players, random);
        return layout;
    }

    void place(Point at, Block block) {
        var type = tiles.get(at);
        block.setType(type, false);
        switch (type) {
            case LADDER, OAK_FENCE_GATE -> {
                var data = (Directional) block.getBlockData();
                data.setFacing(BlockFace.SOUTH);
                block.setBlockData(data, false);
            }
            case REDSTONE_LAMP -> {
                var data = (Lightable) block.getBlockData();
                data.setLit(targets.contains(at));
                block.setBlockData(data, false);
            }
            case FARMLAND -> {
                var soil = (Farmland) block.getBlockData();
                soil.setMoisture(soil.getMaximumMoisture());
                block.setBlockData(soil, false);
            }
            case WHEAT -> {
                var crop = (Ageable) block.getBlockData();
                crop.setAge(crop.getMaximumAge());
                block.setBlockData(crop, false);
            }
            default -> {}
        }
    }

    private void build(Task task, int players, Random random) {
        switch (task) {
            case SKY, NOD, SPIN, FARM, FISH, MILK -> {}
            case BOW_DOWN, FREEZE -> fill(-2, 2, 0, 5, 7, LIME_CONCRETE);
            case JUMPS -> {
                for (int z : new int[] {10, 7, 4}) fill(-7, 7, 0, z, z + 1, GOLD_BLOCK);
            }
            case SPRINT, SNEAK, REVERSE -> {
                if (task != Task.SPRINT) fill(-7, 7, 0, 6, 9, YELLOW_CONCRETE);
                fill(-7, 7, 0, 5, 5, LIME_CONCRETE);
            }
            case SHUTTLE -> {
                fill(-7, 7, 0, 3, 3, LIME_CONCRETE);
                fill(-7, 7, 0, 11, 11, YELLOW_CONCRETE);
            }
            case GOLD, ICE, HAY -> {
                var pads = new ArrayList<>(List.of(GOLD_BLOCK, BLUE_ICE, HAY_BLOCK, COAL_BLOCK));
                Collections.shuffle(pads, random);
                for (int i = 0; i < 4; i++) {
                    int x = -6 + i * 3;
                    var pad = pads.get(i);
                    fill(x, x + 2, pad == HAY_BLOCK ? 1 : 0, 5, 7, pad);
                }
            }
            case BELL, MUSIC -> {
                set(0, 1, 6, POLISHED_ANDESITE);
                target(0, 2, 6, task == Task.BELL ? Material.BELL : NOTE_BLOCK);
            }
            case PUMPKIN, LIGHT, MELON, DIAMOND -> patch(task, players, random);
            case CRAFT, LADDER, BOOTS, STAIRS -> {
                for (int x = -6; x <= 6; x += 2) set(x, 1, 9, CRAFTING_TABLE);
            }
            case LOGS -> {
                for (int x : new int[] {-5, 0, 5})
                    for (int z : new int[] {3, 8}) {
                        fill(x - 1, x + 1, 4, z - 1, z + 1, OAK_LEAVES);
                        set(x, 5, z, OAK_LEAVES);
                        for (int y = 1; y <= 4; y++) dig(x, y, z, OAK_LOG);
                    }
            }
            case GRASS, SNOW, WHEAT, GARDEN, PAINT -> {
                // Leave one clear row all around the shared field for starting positions.
                fieldRadius = Math.clamp((int) Math.ceil((Math.sqrt(14 * players) - 1) / 2), 3, 6);
                for (int x = -fieldRadius; x <= fieldRadius; x++)
                    for (int z = 7 - fieldRadius; z <= 7 + fieldRadius; z++) {
                        var soil =
                                switch (task) {
                                    case WHEAT -> FARMLAND;
                                    case PAINT -> WHITE_CONCRETE;
                                    case GARDEN -> DIRT;
                                    default -> GRASS_BLOCK;
                                };
                        set(x, 0, z, soil);
                        switch (task) {
                            case GARDEN -> placements.put(new Point(x, 1, z), OAK_SAPLING);
                            case PAINT -> targets.add(new Point(x, 0, z));
                            default ->
                                    dig(
                                            x,
                                            1,
                                            z,
                                            task == Task.WHEAT
                                                    ? Material.WHEAT
                                                    : task == Task.SNOW ? SNOW_BLOCK : SHORT_GRASS);
                        }
                    }
            }
            case CHECKPOINTS -> {
                pad(-5, 0, 9);
                pad(4, 0, 6);
                pad(-1, 0, 2);
            }
            case CORNERS -> {
                pad(-7, 0, 1);
                pad(5, 0, 12);
            }
            case PARKOUR -> {
                pad(-1, 1, 9);
                pad(0, 2, 6);
                pad(-1, 3, 3);
            }
            case SLALOM -> {
                for (int i = 0; i < 3; i++) {
                    boolean right = i % 2 == 0;
                    int z = 10 - i * 3;
                    for (int y = 1; y <= 2; y++)
                        fill(right ? -7 : -4, right ? 4 : 7, y, z, z, GLASS);
                    pad(right ? 5 : -7, 0, z - 1);
                }
                route.add(route.get(1));
                route.add(route.get(0));
            }
            case BRIDGE, STEPS, TOWER -> buildCourse(task);
            case DIVE, BOUNCE, BULLSEYE -> {
                fill(-6, 6, 10, 11, 14, SMOOTH_QUARTZ);
                int offset = random.nextInt(3) - 1;
                int size = task == Task.BULLSEYE ? 3 : 2;
                fill(offset - 2, offset + 2, 0, 5, 9, WHITE_CONCRETE);
                fill(
                        offset - 1,
                        offset + size - 2,
                        0,
                        6,
                        5 + size,
                        task == Task.DIVE
                                ? WATER
                                : task == Task.BOUNCE ? SLIME_BLOCK : RED_CONCRETE);
            }
            case GATES, TUNNEL, WEBS -> {
                for (int z : new int[] {9, 5}) {
                    for (int y = 1; y <= 2; y++) fill(-7, 7, y, z, z, GLASS);
                    for (int x : new int[] {-5, 0, 5}) {
                        int opening = x + (z == 9 ? 1 : -1);
                        if (task == Task.GATES) {
                            target(opening, 1, z, OAK_FENCE_GATE);
                            tiles.remove(new Point(opening, 2, z));
                        } else
                            for (int y = 1; y <= 2; y++)
                                dig(opening, y, z, task == Task.TUNNEL ? CLAY : COBWEB);
                    }
                }
                fill(-7, 7, 0, 1, 2, LIME_CONCRETE);
            }
            case HURDLES, LAVA -> {
                for (int z : new int[] {10, 7, 4})
                    fill(-7, 7, task == Task.LAVA ? 0 : 1, z, z, RED_CONCRETE);
                fill(-7, 7, 0, 1, 2, LIME_CONCRETE);
            }
            case BEAM -> {
                fill(-6, 6, 1, 12, 14, OAK_PLANKS);
                fill(-1, 0, 1, 8, 11, OAK_LOG);
                fill(-1, 3, 1, 7, 8, OAK_LOG);
                fill(2, 3, 1, 3, 6, OAK_LOG);
                fill(1, 4, 1, 1, 2, LIME_CONCRETE);
            }
            case ODD, MATCH, LAMP, FOCUS -> puzzle(task, random);
            case TARGETS -> {
                for (int x = -3; x <= 3; x += 3) {
                    set(x, 1, 1, POLISHED_DEEPSLATE);
                    target(x, 2, 1, TARGET);
                }
            }
            case CLIMB -> {
                for (int y = 1; y <= 4; y++) {
                    fill(-3, 3, y, 5, 5, y == 4 ? LIME_CONCRETE : GLASS);
                    for (int x = -3; x <= 3; x++) set(x, y, 6, Material.LADDER);
                }
                fill(-3, 3, 4, 3, 4, LIME_CONCRETE);
            }
            case WELL -> {
                for (int y = -2; y <= 0; y++) fill(-3, 3, y, 4, 9, WATER);
            }
        }
    }

    private void patch(Task task, int players, Random random) {
        var sites = new ArrayList<Point>();
        for (int z : new int[] {3, 6, 9})
            for (int x = -6; x <= 6; x++) sites.add(new Point(x, 1, z));
        Collections.shuffle(sites, random);
        // Each finisher stops consuming the shared stock. Leave extra choices for late arrivals.
        int stock =
                task == Task.DIAMOND
                        ? Math.max(3, players)
                        : Math.max(7, players * task.needed + 2);
        for (int i = 0; i < sites.size(); i++) {
            var at = sites.get(i);
            if (i >= stock) {
                tiles.put(
                        at,
                        switch (task) {
                            case LIGHT -> POLISHED_ANDESITE;
                            case DIAMOND -> i % 2 == 0 ? COAL_ORE : IRON_ORE;
                            case MELON -> PUMPKIN;
                            default -> MELON;
                        });
            } else
                switch (task) {
                    case LIGHT -> {
                        tiles.put(at, GOLD_BLOCK);
                        placements.put(new Point(at.x(), 2, at.z()), TORCH);
                    }
                    case PUMPKIN -> target(at.x(), 1, at.z(), PUMPKIN);
                    case MELON, DIAMOND ->
                            dig(at.x(), 1, at.z(), task == Task.MELON ? MELON : DIAMOND_ORE);
                    default -> throw new IllegalArgumentException(task.key);
                }
        }
    }

    private void buildCourse(WaitForItRound.Task task) {
        if (task == Task.BRIDGE) {
            fill(-3, 3, 1, 7, 8, OAK_PLANKS);
            fill(-3, 3, 1, 0, 1, LIME_CONCRETE);
            fill(-4, 4, 0, 2, 6, BLUE_CONCRETE);
            for (int z = 2; z <= 6; z++) {
                if (z % 2 == 1) set(0, 1, z, OAK_PLANKS);
                else gap(0, 0, z);
            }
        } else if (task == Task.STEPS) {
            for (int i = 0; i < 3; i++) gap(0, i, 6 - i);
            fill(-1, 1, 3, 1, 3, LIME_CONCRETE);
        } else {
            set(0, 0, 6, GOLD_BLOCK);
            for (int y = 1; y <= 3; y++) placements.put(new Point(0, y, 6), OAK_PLANKS);
            fill(-1, 1, 4, 2, 5, LIME_CONCRETE);
            // A short side stair gives a way back onto a partially built pillar.
            for (int y = 1; y <= 2; y++) set(y - 3, y, 6, STONE_BRICKS);
        }
    }

    private void gap(int x, int y, int z) {
        set(x, y, z, GOLD_BLOCK);
        placements.put(new Point(x, y + 1, z), OAK_PLANKS);
    }

    private void puzzle(WaitForItRound.Task task, Random random) {
        var choices =
                new ArrayList<>(
                        List.of(
                                AMETHYST_BLOCK,
                                REDSTONE_BLOCK,
                                LAPIS_BLOCK,
                                GOLD_BLOCK,
                                EMERALD_BLOCK));
        Collections.shuffle(choices, random);
        int correct = random.nextInt(5);
        if (task == Task.ODD) {
            choices.set(3, choices.get(1));
            choices.set(4, choices.get(0));
            Collections.shuffle(choices, random);
            for (int i = 0; i < 5; i++)
                if (Collections.frequency(choices, choices.get(i)) == 1) correct = i;
        }
        if (task == Task.FOCUS) correct = choices.indexOf(EMERALD_BLOCK);
        sample = choices.get(correct);
        for (int i = 0; i < 5; i++) {
            int x = 3 * i - 6;
            set(x, 1, 6, POLISHED_DEEPSLATE);
            var block = task == Task.LAMP ? REDSTONE_LAMP : choices.get(i);
            choicesToClick.add(new Point(x, 2, 6));
            if (i == correct) target(x, 2, 6, block);
            else set(x, 2, 6, block);
        }
    }

    private void pad(int x, int y, int z) {
        fill(x, x + 1, y, z, z + 1, COLORS.get(route.size()));
        route.add(new Point(x, y, z));
    }

    private void fill(int from, int to, int y, int z1, int z2, Material material) {
        for (int x = from; x <= to; x++) for (int z = z1; z <= z2; z++) set(x, y, z, material);
    }

    private void set(int x, int y, int z, Material material) {
        tiles.put(new Point(x, y, z), material);
    }

    private void target(int x, int y, int z, Material material) {
        set(x, y, z, material);
        targets.add(new Point(x, y, z));
    }

    private void dig(int x, int y, int z, Material material) {
        set(x, y, z, material);
        breakable.add(new Point(x, y, z));
    }
}
