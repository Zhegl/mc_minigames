package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.HotlineRound.*;
import static me.petr1furious.potatominigames.games.duo.HotlineRound.Direction.*;
import static me.petr1furious.potatominigames.games.duo.HotlineRound.Result.*;

import java.util.HashSet;
import java.util.Random;

public final class HotlineCheck {
    public static void main(String[] args) {
        checkCamera();
        checkTeams();
        var rng = new Random(724);
        var maps = new HashSet<String>();
        for (int n = 0; n < 128; n++) {
            var heat = new HotlineRound(rng);
            StringBuilder shape = new StringBuilder();
            for (int x = -EDGE; x <= EDGE; x++)
                for (int z = -EDGE; z <= EDGE; z++) {
                    Cell cell = new Cell(x, z);
                    require(heat.blocked(cell) == heat.blocked(cell.mirror()), "Mirrored map");
                    if (heat.blocked(cell)) shape.append(cell);
                }
            maps.add(shape.toString());
            heat.input(0, DOWN, false);
            heat.input(1, UP, false);
            for (int i = 1; i <= 8; i++) {
                require(heat.step() == RUNNING, "Clear opening");
                require(
                        heat.head(0).equals(new Cell(0, 9 - i))
                                && heat.head(0).mirror().equals(heat.head(1)),
                        "No reversal");
            }
            require(heat.step() == DRAW && heat.step() == DRAW, "Head-on tie remains terminal");
        }
        require(maps.size() > 100, "Replay variety");

        var heat = new HotlineRound(rng);
        for (int i = 0; i < 3; i++) {
            heat.input(0, null, true);
            heat.input(0, null, true);
            heat.step();
        }
        require(
                heat.fuel(0) == 0 && heat.head(0).z() == 4 && heat.head(1).z() == -6,
                "No stacked or extra dashes");
        require(
                heat.blocked(new Cell(0, 8)) && heat.blocked(new Cell(0, 6)),
                "Dash leaves continuous trail");
        for (int i = 0; i < 4; i++) heat.step();
        require(heat.step() == DRAW, "Collision after boost");

        heat = new HotlineRound(rng);
        for (int i = 0; i < 8; i++) heat.step();
        heat.aim(1, -90, 0);
        heat.input(0, null, true);
        require(heat.step() == ORANGE, "Second dash cell hits fresh enemy trail");
        require(heat.head(1).equals(new Cell(1, -1)), "Orange looks east to turn east");

        heat = new HotlineRound(rng);
        heat.step();
        heat.input(0, RIGHT, false);
        heat.step();
        heat.input(0, DOWN, false);
        heat.step();
        heat.input(0, LEFT, false);
        require(heat.step() == ORANGE, "Self trail is fatal");

        heat = new HotlineRound(rng);
        heat.input(0, RIGHT, false);
        heat.input(1, LEFT, false);
        heat.step();
        heat.input(0, UP, false);
        heat.step();
        heat.input(1, DOWN, false);
        for (int i = 0; i < 20; i++) require(heat.step() == RUNNING, "Open central corridor");
        require(heat.step() == ORANGE, "First rider to run out of room loses");
        require(
                stepTicks(199) > stepTicks(200) && stepTicks(399) > stepTicks(400),
                "Speed ramps twice");
    }

    private static void checkCamera() {
        require(
                Direction.fromYaw(-90) == RIGHT && Direction.fromYaw(90) == LEFT,
                "East and west match Minecraft yaw");
        require(
                Direction.fromYaw(0) == DOWN && Direction.fromYaw(180) == UP,
                "South and north match Minecraft yaw");
        require(
                Direction.fromYaw(-450) == RIGHT
                        && Direction.fromYaw(810) == LEFT
                        && Direction.fromYaw(-180) == UP
                        && Direction.fromYaw(360) == DOWN,
                "Wrapping by full turns preserves heading");
        require(
                Direction.fromYaw(44.9f) == DOWN
                        && Direction.fromYaw(45.1f) == LEFT
                        && Direction.fromYaw(-134.9f) == RIGHT
                        && Direction.fromYaw(-135.1f) == UP,
                "The closest cardinal direction wins");
        var rng = new Random(903);
        var heat = new HotlineRound(rng, true);
        for (int rider = 0; rider < 4; rider++) {
            heat.aim(rider, 90, 0);
            heat.aim(rider, rider % 2 == 0 ? 0 : 180, 0);
        }
        heat.step();
        require(
                heat.head(0).equals(new Cell(-2, 8)) && heat.head(1).equals(new Cell(2, -8)),
                "Looking back discards the pending turn for both teams");
        for (int rider = 0; rider < 4; rider++) heat.aim(rider, -90, 0);
        heat.step();
        for (int rider = 0; rider < 4; rider++)
            require(
                    heat.head(rider).x() == (rider == 0 || rider == 3 ? -1 : 3),
                    "Facing east steers every rider east");

        heat = new HotlineRound(rng);
        require(!heat.aim(0, 180, 64.9f) && heat.aim(0, 180, 65), "Nod at exactly 65 degrees");
        require(!heat.aim(0, 180, 90), "One acknowledgement per nod");
        heat.step();
        require(heat.fuel(0) == 1 && heat.head(0).z() == 7, "Nod advances two cells");
        require(
                !heat.aim(0, 180, 80) && !heat.aim(0, 180, 40.1f) && !heat.aim(0, 180, 65),
                "Holding down or only partly lifting cannot trigger a second dash");
        heat.step();
        require(heat.fuel(0) == 1 && heat.head(0).z() == 6, "A held nod advances one cell");
        require(!heat.aim(0, 180, 40) && heat.aim(0, -90, 65), "Rearm at 40 and dash into a turn");
        heat.step();
        require(
                heat.fuel(0) == 0 && heat.head(0).equals(new Cell(2, 6)),
                "Turn applied to both dash cells");
        require(!heat.aim(0, -90, 0) && !heat.aim(0, -90, 70), "No charge acknowledged when empty");

        heat = new HotlineRound(rng);
        require(
                heat.aim(1, 0, 70) && !heat.aim(1, 0, 0) && !heat.aim(1, 0, 70),
                "Nodding twice within a step cannot stack charges");
        heat.step();
        require(!heat.aim(1, 0, 70), "An unaccepted nod cannot fire on a later step");
        require(heat.aim(0, 180, 65), "Each rider has an independent latch");
    }

    private static void checkTeams() {
        var rng = new Random(141);
        for (int n = 0; n < 100; n++) {
            var heat = new HotlineRound(rng, true);
            for (int i = 0; i < 8; i++) {
                require(
                        heat.head(0).mirror().equals(heat.head(1))
                                && heat.head(2).mirror().equals(heat.head(3)),
                        "Each team has two mirrored riders");
                require(heat.step() == RUNNING, "Four clear opening lanes");
            }
            require(heat.step() == DRAW, "Simultaneous loss of both teams draws");
        }

        var heat = new HotlineRound(rng, true);
        heat.input(0, RIGHT, false);
        heat.input(2, LEFT, false);
        require(
                heat.step() == RUNNING && heat.step() == ORANGE,
                "Teammates crashing together lose to orange");

        heat = new HotlineRound(rng, true);
        heat.aim(1, 90, 65);
        heat.aim(3, -90, 65);
        require(heat.step() == CYAN, "Orange teammates collide during the second dash cell");
        require(!heat.aim(0, 180, 70), "No more dashes after the heat ends");

        heat = new HotlineRound(rng, true);
        heat.input(2, LEFT, true);
        heat.step();
        require(
                heat.fuel(2) == 1 && heat.fuel(0) == 2 && heat.head(2).equals(new Cell(0, 9)),
                "Independent steering and dash reserves");
        heat.step();
        require(
                heat.step() == RUNNING && heat.out(2) && !heat.out(0),
                "Teammate trail knocks out only the rider crossing it");
        var parked = heat.head(2);
        require(!heat.aim(2, 180, 70), "A crashed rider cannot queue a dash");
        for (int i = 0; i < 5; i++) require(heat.step() == RUNNING, "Remaining teammate continues");
        require(
                heat.head(2).equals(parked) && heat.fuel(2) == 1 && heat.blocked(parked),
                "Eliminated riders cannot steer and their trail stays solid");
        require(
                heat.step() == ORANGE && heat.out(0) && heat.out(3) && !heat.out(1),
                "Last surviving team wins");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
