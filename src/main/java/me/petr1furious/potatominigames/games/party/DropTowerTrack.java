package me.petr1furious.potatominigames.games.party;

import org.bukkit.Material;

/** Each private lane advances one landing at a time. Hidden pads have no collision. */
final class DropTowerTrack {
    private DropTowerTrack() {}

    static void show(Scenery lane, DropTowerCourse course, int stage) {
        if (stage > 0) {
            pad(lane, course.pads().get(stage - 1), Material.AIR, Material.AIR);
            barriers(lane, course.jumps().get(stage - 1), Material.AIR);
        }
        var current = course.pads().get(stage);
        if (stage == DropTowerCourse.JUMPS) {
            pad(lane, current, Material.LIME_CONCRETE, Material.VERDANT_FROGLIGHT);
            return;
        }
        var jump = course.jumps().get(stage);
        Material takeoff =
                jump.kind().isGap() ? Material.ORANGE_CONCRETE : Material.PRISMARINE_BRICKS;
        pad(lane, current, takeoff, takeoff);
        barriers(lane, jump, Material.MAGENTA_CONCRETE);
        boolean finish = stage + 1 == DropTowerCourse.JUMPS;
        pad(
                lane,
                course.pads().get(stage + 1),
                finish ? Material.LIME_CONCRETE : Material.LIGHT_BLUE_CONCRETE,
                finish ? Material.VERDANT_FROGLIGHT : Material.SEA_LANTERN);
        if (!finish)
            pad(lane, course.pads().get(stage + 2), Material.GRAY_CONCRETE, Material.GRAY_CONCRETE);
    }

    private static void pad(
            Scenery lane, DropTowerCourse.Pad pad, Material floor, Material center) {
        for (int x = -pad.radius(); x <= pad.radius(); x++)
            for (int z = -pad.radius(); z <= pad.radius(); z++)
                if (pad.tile(x, z))
                    lane.put(
                            pad.x() + x,
                            pad.floor(),
                            pad.z() + z,
                            x == 0 && z == 0 ? center : floor);
    }

    private static void barriers(Scenery lane, DropTowerCourse.Jump jump, Material tile) {
        for (var baffle : jump.baffles())
            lane.box(
                    baffle.minX(),
                    baffle.floor(),
                    baffle.minZ(),
                    baffle.maxX(),
                    baffle.floor(),
                    baffle.maxZ(),
                    tile);
    }
}
