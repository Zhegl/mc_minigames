package me.petr1furious.potatominigames.games.party;

import static me.petr1furious.potatominigames.games.party.WaitForItRound.Task.*;

import me.petr1furious.potatominigames.games.party.WaitForItLayout.Point;
import me.petr1furious.potatominigames.games.party.WaitForItRound.Task;

import org.bukkit.*;
import org.bukkit.block.Block;

import java.util.Random;

final class WaitForItArena {
    static final int FLOOR = 80;
    private final World world;
    private final int count, columns;
    private Task task;
    private WaitForItLayout layout;
    private int copies = 1;

    WaitForItArena(World world, int count) {
        this.world = world;
        this.count = count;
        columns = (int) Math.ceil(Math.sqrt(count));
    }

    void build() {
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        int width = Math.max(8, columns * 5);
        int depth = Math.max(8, ((count + columns - 1) / columns) * 5);
        for (int x = -width; x <= width; x++)
            for (int z = 7 - depth; z <= 7 + depth; z++) {
                boolean edge = Math.abs(x) == width || Math.abs(z - 7) == depth;
                world.getBlockAt(x, FLOOR, z)
                        .setType(edge ? Material.POLISHED_DEEPSLATE : Material.SMOOTH_STONE, false);
            }
        // Keep both landing pools contained, including below the deck.
        for (int y = -3; y < 0; y++)
            for (int x = -4; x <= 4; x++)
                for (int z = 3; z <= 10; z++)
                    world.getBlockAt(x, FLOOR + y, z).setType(Material.PRISMARINE, false);
    }

    void prepare(Task next, Random random) {
        if (layout != null)
            for (int i = 0; i < copies; i++) {
                for (var at : layout.placements.keySet()) reset(i, at);
                for (var at : layout.tiles.keySet()) reset(i, at);
                if (task.personal()) outline(i, Material.SMOOTH_STONE);
            }
        task = next;
        layout = WaitForItLayout.generate(task, count, random);
        copies = task.personal() ? count : 1;
        for (int i = 0; i < copies; i++) {
            if (task.personal()) outline(i, Material.CYAN_TERRACOTTA);
            for (var at : layout.tiles.keySet()) layout.place(at, block(i, at));
        }
    }

    private void reset(int bay, Point at) {
        block(bay, at)
                .setType(
                        at.y() > 0
                                ? Material.AIR
                                : at.y() == 0 ? Material.SMOOTH_STONE : Material.PRISMARINE,
                        false);
    }

    private void outline(int bay, Material type) {
        for (int i = -4; i <= 5; i++) {
            block(bay, new Point(5, 0, i + 4)).setType(type, false);
            block(bay, new Point(i, 0, 9)).setType(type, false);
        }
    }

    private int x(int bay) {
        return task != null && task.personal() ? (bay % columns) * 10 - (columns - 1) * 5 : 0;
    }

    private int z(int bay) {
        return task != null && task.personal()
                ? 3 + (bay / columns) * 10 - ((count - 1) / columns) * 5
                : 0;
    }

    Location spawn(int bay) {
        boolean personal = task != null && task.personal();
        boolean high = task != null && task.family == WaitForItRound.Family.LANDING;
        if (task != null && task.field()) {
            double angle = 2 * Math.PI * bay / count;
            double dx = Math.sin(angle), dz = Math.cos(angle);
            double scale = (layout.fieldRadius + 1) / Math.max(Math.abs(dx), Math.abs(dz));
            return new Location(
                    world,
                    .5 + dx * scale,
                    FLOOR + 1,
                    7.5 + dz * scale,
                    (float) (180 - Math.toDegrees(angle)),
                    25);
        }
        double sx = personal ? 0 : (bay - (count - 1) * .5) * (high ? .6 : 1);
        double sz = personal ? 8 : 12;
        return new Location(
                world,
                x(bay) + sx + .5,
                FLOOR + (high ? 11 : task == BEAM || task == BRIDGE ? 2 : 1),
                z(bay) + sz + .5,
                180,
                high ? 58 : 12);
    }

    Location viewpoint() {
        return new Location(world, .5, FLOOR + 25, 22, 180, 55);
    }

    boolean contains(int bay, Location loc) {
        int dx = loc.getBlockX() - x(bay), dz = loc.getBlockZ() - z(bay);
        boolean plot = task != null && task.personal();
        return world.equals(loc.getWorld())
                && Math.abs(dx) <= (plot ? 4 : 7)
                && dz >= 0
                && dz <= (plot ? 8 : 14)
                && loc.getY() > FLOOR - 3
                && loc.getY() < FLOOR + 15;
    }

    private Block block(int bay, Point p) {
        return world.getBlockAt(x(bay) + p.x(), FLOOR + p.y(), z(bay) + p.z());
    }

    Point point(int bay, Block block) {
        return new Point(block.getX() - x(bay), block.getY() - FLOOR, block.getZ() - z(bay));
    }

    boolean choice(int bay, Block block) {
        return world.equals(block.getWorld()) && layout.choicesToClick.contains(point(bay, block));
    }

    boolean target(int bay, Block block) {
        return world.equals(block.getWorld()) && layout.targets.contains(point(bay, block));
    }

    boolean canBreak(int bay, Block block) {
        var p = point(bay, block);
        return world.equals(block.getWorld())
                && layout.breakable.contains(p)
                && block.getType() == layout.tiles.get(p);
    }

    boolean canPlace(int bay, Block block, Material type) {
        return type != null
                && world.equals(block.getWorld())
                && layout.placements.get(point(bay, block)) == type;
    }

    int plantingStock() {
        return layout.placements.size();
    }

    Material sample() {
        return layout.sample;
    }

    Location guide(int bay, int step) {
        if (step < layout.route.size()) {
            var p = layout.route.get(step);
            return block(bay, p).getLocation().add(1, 1.3, 1);
        }
        if (task.family == WaitForItRound.Family.BUILD)
            for (var p : layout.placements.keySet())
                if (block(bay, p).isEmpty()) return block(bay, p).getLocation().add(.5, .25, .5);
        return null;
    }

    boolean onPad(int bay, int step, Block floor) {
        if (step >= layout.route.size()) return false;
        var p = point(bay, floor);
        var at = layout.route.get(step);
        return at.y() == p.y()
                && p.x() >= at.x()
                && p.x() <= at.x() + 1
                && p.z() >= at.z()
                && p.z() <= at.z() + 1;
    }
}
