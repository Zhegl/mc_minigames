package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.HotlineRound.*;
import static me.petr1furious.potatominigames.games.duo.HotlineRound.Result.*;

import java.util.HashSet;
import java.util.Random;

public final class HotlineCheck {
    public static void main(String[] args) {
        checkSpawns();
        checkCamera();
        checkTeams();
        checkCollisions();
    }

    private static HotlineRound heat(int... sides) {
        return new HotlineRound(new Random(349), sides);
    }

    private static void checkSpawns() {
        var rng = new Random(724);
        var maps = new HashSet<String>();
        for (int count : new int[] {2, 3, 4, 5, 8, 16, 32}) {
            int[] sides = new int[count];
            for (int i = 0; i < count; i++) sides[i] = i % Math.min(count, 5);
            int edge = edge(count);
            for (int n = 0; n < 8; n++) {
                var round = new HotlineRound(rng, sides);
                var shape = new HashSet<>(round.obstacles());
                for (var block : shape) {
                    require(
                            shape.contains(new Block(-block.x(), -block.z())),
                            "Mirrored obstacles");
                    require(
                            Math.abs(block.x()) <= edge && Math.abs(block.z()) <= edge,
                            "All gates inside arena");
                }
                maps.add(round.obstacles().toString());
                for (int i = 0; i < count; i++) {
                    var p = round.head(i);
                    near(
                            p.distance(new Point(0, 0)),
                            edge - 3,
                            "All spawns are equally far from centre");
                    for (int j = 0; j < i; j++)
                        require(p.distance(round.head(j)) > 3, "Separated starts");
                    round.aim(i, round.yaw(i), 6);
                }
                if (count == 2) {
                    require(
                            round.head(0).equals(new Point(0, 9))
                                    && round.head(1).equals(new Point(0, -9)),
                            "Original duel starts");
                    require(round.yaw(0) == 180 && round.yaw(1) == 0, "Start facing one another");
                }
                for (int tick = 0; tick < 40; tick++)
                    require(round.step() == RUNNING, "Clear opening");
                for (int i = 0; i < count; i++) require(!round.out(i), "Nobody spawns into a gate");
            }
        }
        require(maps.size() > 45, "New obstacles across heats");
    }

    private static void checkCamera() {
        var round = heat(0, 1);
        round.aim(0, -122, 0);
        round.aim(1, -122, 0);
        round.step();
        for (int rider = 0; rider < 2; rider++) {
            Point p = round.head(rider);
            near(
                    p.x(),
                    Math.sin(Math.toRadians(122)) / 8,
                    "Both teams move eastward at an oblique angle");
            near(
                    p.z() - (rider == 0 ? 9 : -9),
                    Math.cos(Math.toRadians(122)) / 8,
                    "First-person movement each tick");
        }
        round.aim(0, 180, 0);
        double x = round.head(0).x();
        round.step();
        near(round.head(0).x(), x, "A turn takes effect next tick");

        round = heat(0, 1);
        require(!round.aim(0, 180, 64.9f) && round.aim(0, 180, 65), "Nod at 65 degrees");
        require(!round.aim(0, 180, 0) && !round.aim(0, 180, 70), "No stacking during dash");
        for (int i = 0; i < 8; i++) round.step();
        near(round.head(0).z(), 7, "Double speed for one block time");
        near(round.head(1).z(), -8, "No effect on other riders");
        require(
                !round.aim(0, 180, 90) && !round.aim(0, 180, 40.1f) && !round.aim(0, 180, 65),
                "Hold cannot retrigger");
        require(!round.aim(0, 180, 40) && round.aim(0, -90, 65), "Rearm at 40 degrees");
        round.step();
        near(round.head(0).x(), .25, "Turn during boost");
        for (int i = 0; i < 7; i++) round.step();
        require(
                round.fuel(0) == 0 && !round.aim(0, -90, 0) && !round.aim(0, -90, 65),
                "No third charge");
        require(
                ticksPerBlock(199) == 8
                        && ticksPerBlock(200) == 6
                        && ticksPerBlock(399) == 6
                        && ticksPerBlock(400) == 4,
                "Speed increases twice");
    }

    private static void checkTeams() {
        for (int[] sides :
                new int[][] {
                    {0, 1, 2}, {0, 1, 0, 1}, {0, 1, 2, 0, 0, 3, 2}, {0, 1, 1, 2, 3, 4, 5, 4}
                }) {
            var round = heat(sides);
            for (int i = 0; i < 12; i++) round.step();
            for (int i = 0; i < sides.length; i++)
                if (sides[i] != 0) round.aim(i, round.yaw(i) + 180, 0);
            for (int i = 0; i < 5; i++) round.step();
            require(round.step() == WIN && round.winner() == 0, "Only one side left");
            for (int i = 0; i < sides.length; i++)
                require(round.out(i) == (sides[i] != 0), "All remaining teammates win together");
            require(!round.aim(0, 0, 65), "No dash after win");
        }
        var heat = heat(1, 2, 0, 2);
        for (int i = 0; i < 12; i++) heat.step();
        heat.aim(1, heat.yaw(1) + 180, 0);
        for (int i = 0; i < 6; i++)
            require(heat.step() == RUNNING, "Losing one rider does not decide the heat");
        require(heat.out(1) && !heat.aim(1, 0, 70), "Crashed rider cannot dash");
        var parked = heat.head(1);
        for (int rider : new int[] {0, 2}) heat.aim(rider, heat.yaw(rider) + 180, 0);
        for (int i = 0; i < 5; i++) heat.step();
        require(
                heat.step() == WIN && heat.winner() == 2 && !heat.out(3),
                "Nonzero team with a surviving teammate wins");
        require(parked.equals(heat.head(1)), "Eliminated riders do not move");
    }

    private static void checkCollisions() {
        var round = heat(0, 1);
        for (int i = 0; i < 69; i++) require(round.step() == RUNNING, "Duel approach");
        require(
                round.step() == DRAW && round.step() == DRAW && round.winner() == -1,
                "Simultaneous crash remains terminal");
        round = heat(0, 1);
        for (int i = 0; i < 16; i++) round.step();
        round.aim(0, 0, 0);
        for (int i = 0; i < 3; i++) round.step();
        require(round.out(0) && round.winner() == 1, "Reversing into your own trail crashes");
        round = heat(0, 1);
        round.aim(0, 0, 0);
        for (int i = 0; i < 26; i++) round.step();
        require(round.out(0) && round.winner() == 1, "Border crash");
        round = heat(0, 1);
        for (int i = 0; i < 56; i++) round.step();
        round.aim(0, -90, 0);
        for (int i = 0; i < 32; i++) round.step();
        require(
                round.out(1) && round.winner() == 0,
                "Crossing an opponent's continuous trail crashes");
    }

    private static void near(double actual, double expected, String message) {
        require(Math.abs(actual - expected) < 1e-6, message);
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
