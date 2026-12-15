package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.HotlineRound.*;
import static me.petr1furious.potatominigames.games.duo.HotlineRound.Result.*;

import java.util.HashSet;
import java.util.Random;

public final class HotlineCheck {
    public static void main(String[] args) {
        checkSpawns();
        checkCamera();
        checkRecharge();
        checkPane();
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
            int edge = halfSize(count);
            int oldRadius = Math.max(12, Math.max(count, (int) Math.ceil(6 * Math.sqrt(count))));
            require(
                    2 * edge == 2 * (2 * oldRadius + 1),
                    "Twice the playable width for each roster");
            for (int n = 0; n < 8; n++) {
                var round = new HotlineRound(rng, sides);
                var shape = new HashSet<>(round.obstacles());
                for (var block : shape) {
                    require(
                            shape.contains(new Block(-block.x() - 1, -block.z() - 1)),
                            "Mirrored obstacles");
                    require(
                            block.x() >= -edge
                                    && block.x() < edge
                                    && block.z() >= -edge
                                    && block.z() < edge,
                            "All gates inside arena");
                }
                maps.add(round.obstacles().toString());
                for (int i = 0; i < count; i++) {
                    var p = round.head(i);
                    near(
                            p.distance(new Point(0, 0)),
                            2 * (oldRadius - 3),
                            "All spawns are equally far from centre");
                    for (int j = 0; j < i; j++)
                        require(p.distance(round.head(j)) > 3, "Separated starts");
                    round.aim(i, round.yaw(i));
                }
                if (count == 2) {
                    require(
                            round.head(0).equals(new Point(0, 18))
                                    && round.head(1).equals(new Point(0, -18)),
                            "Duel starts at opposite ends");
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
        round.aim(0, -122);
        round.aim(1, -122);
        round.step();
        for (int rider = 0; rider < 2; rider++) {
            Point p = round.head(rider);
            near(
                    p.x(),
                    Math.sin(Math.toRadians(122)) * 3.75 / 20,
                    "Both teams move eastward at an oblique angle");
            near(
                    p.z() - (rider == 0 ? 18 : -18),
                    Math.cos(Math.toRadians(122)) * 3.75 / 20,
                    "First-person movement each tick");
        }
        round.aim(0, 180);
        double x = round.head(0).x();
        round.step();
        near(round.head(0).x(), x, "A turn takes effect next tick");

        round = heat(0, 1);
        require(round.dash(0), "First dash");
        require(!round.dash(0) && round.fuel(0) == 1, "No stacking during dash");
        for (int i = 0; i < 8; i++) round.step();
        near(round.head(0).z(), 15, "Double speed for eight ticks");
        near(round.head(1).z(), -16.5, "No effect on other riders");
        require(round.dash(0), "Second dash");
        round.aim(0, -90);
        round.step();
        near(round.head(0).x(), .375, "Turn during boost");
        for (int i = 0; i < 7; i++) round.step();
        require(round.fuel(0) == 0 && !round.dash(0), "No third charge");
        near(speed(0) * 20, 3.75, "Opening speed");
        near(speed(199) * 20, 3.75, "First ten seconds");
        require(
                speed(200) > speed(199) && speed(399) == speed(200) && speed(400) > speed(399),
                "Speed increases twice");
        near(speed(400) * 20, 8, "Maximum speed after twenty seconds");
        near(speed(2000) * 20, 8, "Maximum speed holds");
    }

    private static void checkRecharge() {
        var round = heat(0, 1);
        require(
                round.dash(0) && round.rechargeSeconds(0) == 12,
                "A spent charge starts a 12 second timer");
        // Ride back and forth in the clear centre corridor, one rider on each half.
        int direction = 1;
        double row = 18;
        for (int tick = 0; tick < 481; tick++) {
            Point from = round.head(0);
            if (from.x() * direction >= 5.5) {
                row = from.z() - .8;
                direction = -direction;
            }
            float yaw = from.z() > row ? 180 : -90 * direction;
            round.aim(0, yaw);
            round.aim(1, yaw + 180);
            if (tick == 100)
                require(
                        round.dash(0) && round.rechargeSeconds(0) == 7,
                        "Second dash keeps the first timer");
            if (tick == 239) require(round.fuel(0) == 0 && !round.dash(0), "No early charge");
            if (tick == 240)
                require(
                        round.fuel(0) == 1 && round.rechargeSeconds(0) == 12,
                        "First charge at 12 seconds");
            if (tick == 479)
                require(
                        round.fuel(0) == 1 && round.rechargeSeconds(0) == 1,
                        "Second charge still pending");
            if (tick == 480) {
                require(round.fuel(0) == 2 && round.rechargeSeconds(0) == 0, "Full in 24 seconds");
                require(
                        round.dash(0) && round.rechargeSeconds(0) == 12,
                        "New cycle after full recovery");
            }
            require(round.step() == RUNNING, "Long heat at tick " + tick);
            require(
                    round.fuel(1) == 2 && round.rechargeSeconds(1) == 0,
                    "Idle rider never exceeds the cap");
            if (tick == 480) near(from.distance(round.head(0)) * 20, 16, "Maximum dash speed");
        }
    }

    private static void checkPane() {
        var matrix = HotlineSession.paneTransform(new Point(0, 0), new Point(1, 1));
        near(matrix.m11(), 1, "Glass trail is one block high");
        near(matrix.m31(), 0, "Glass trail starts at floor level");
    }

    private static void checkTeams() {
        for (int[] sides :
                new int[][] {
                    {0, 1, 2}, {0, 1, 0, 1}, {0, 1, 2, 0, 0, 3, 2}, {0, 1, 1, 2, 3, 4, 5, 4}
                }) {
            var round = heat(sides);
            for (int i = 0; i < 12; i++) round.step();
            for (int i = 0; i < sides.length; i++)
                if (sides[i] != 0) round.aim(i, round.yaw(i) + 180);
            for (int i = 0; i < 5; i++) round.step();
            require(round.step() == WIN && round.winner() == 0, "Only one side left");
            for (int i = 0; i < sides.length; i++)
                require(round.out(i) == (sides[i] != 0), "All remaining teammates win together");
            require(!round.dash(0), "No dash after win");
        }
        var heat = heat(1, 2, 0, 2);
        for (int i = 0; i < 12; i++) heat.step();
        heat.aim(1, heat.yaw(1) + 180);
        for (int i = 0; i < 6; i++)
            require(heat.step() == RUNNING, "Losing one rider does not decide the heat");
        require(heat.out(1) && !heat.dash(1), "Crashed rider cannot dash");
        var parked = heat.head(1);
        for (int rider : new int[] {0, 2}) heat.aim(rider, heat.yaw(rider) + 180);
        for (int i = 0; i < 5; i++) heat.step();
        require(
                heat.step() == WIN && heat.winner() == 2 && !heat.out(3),
                "Nonzero team with a surviving teammate wins");
        require(parked.equals(heat.head(1)), "Eliminated riders do not move");
    }

    private static void checkCollisions() {
        var round = heat(0, 1);
        for (int i = 0; i < 94; i++) require(round.step() == RUNNING, "Duel approach");
        require(
                round.step() == DRAW && round.step() == DRAW && round.winner() == -1,
                "Simultaneous crash remains terminal");
        round = heat(0, 1);
        for (int i = 0; i < 16; i++) round.step();
        round.aim(0, 0);
        for (int i = 0; i < 3; i++) round.step();
        require(round.out(0) && round.winner() == 1, "Reversing into your own trail crashes");
        round = heat(0, 1);
        round.aim(0, 0);
        for (int i = 0; i < 35; i++) require(round.step() == RUNNING, "Playable up to the new rim");
        round.step();
        require(round.out(0) && round.winner() == 1, "Border crash");
        round = heat(0, 1);
        for (int i = 0; i < 80; i++) round.step();
        round.aim(0, -90);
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
