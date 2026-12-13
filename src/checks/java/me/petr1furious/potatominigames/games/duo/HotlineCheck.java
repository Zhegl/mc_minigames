package me.petr1furious.potatominigames.games.duo;

import static me.petr1furious.potatominigames.games.duo.HotlineRound.*;
import static me.petr1furious.potatominigames.games.duo.HotlineRound.Direction.*;
import static me.petr1furious.potatominigames.games.duo.HotlineRound.Result.*;

import java.util.HashSet;
import java.util.Random;

public final class HotlineCheck {
    public static void main(String[] args) {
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
            heat.input(1, DOWN, false);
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
        heat.input(1, LEFT, false);
        heat.input(0, null, true);
        require(heat.step() == ORANGE, "Second dash cell hits fresh enemy trail");
        require(heat.head(1).equals(new Cell(1, -1)), "Orange uses mirrored screen controls");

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
        heat.input(1, RIGHT, false);
        heat.step();
        heat.input(0, UP, false);
        heat.step();
        heat.input(1, UP, false);
        for (int i = 0; i < 20; i++) require(heat.step() == RUNNING, "Open central corridor");
        require(heat.step() == ORANGE, "First rider to run out of room loses");
        require(
                stepTicks(199) > stepTicks(200) && stepTicks(399) > stepTicks(400),
                "Speed ramps twice");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
