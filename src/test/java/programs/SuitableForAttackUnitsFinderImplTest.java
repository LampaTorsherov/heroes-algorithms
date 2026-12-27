package programs;

import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static programs.TestUnits.at;

final class SuitableForAttackUnitsFinderImplTest {
    private final SuitableForAttackUnitsFinderImpl finder =
            new SuitableForAttackUnitsFinderImpl();

    private static void assertTargets(List<Unit> actual, Unit... expected) {
        assertEquals(expected.length, actual.size(), "No missing or duplicate targets");
        assertEquals(new HashSet<>(Arrays.asList(expected)), new HashSet<>(actual));
    }

    @Test
    void selectsMaximumXOnEachHorizontalLineOfLeftArmy() {
        var back = at("back", 0, 5);
        var middle = at("middle", 1, 5);
        var front = at("front", 2, 5);
        var alone = at("alone", 0, 8);
        var anotherFront = at("another-front", 1, 12);
        var anotherBack = at("another-back", 0, 12);

        // The outer list follows no assumed x ordering.
        var rows = List.of(
                List.of(middle, anotherFront),
                List.of(back, alone, anotherBack),
                List.of(front)
        );

        assertTargets(finder.getSuitableUnits(rows, true), front, alone, anotherFront);
    }

    @Test
    void selectsMinimumXOnEachHorizontalLineOfRightArmy() {
        var back = at("back", 26, 7);
        var front = at("front", 24, 7);
        var middle = at("middle", 25, 7);
        var alone = at("alone", 26, 10);
        var secondFront = at("second-front", 24, 15);
        var secondBack = at("second-back", 25, 15);

        var rows = List.of(
                List.of(back, alone),
                List.of(middle, secondBack),
                List.of(front, secondFront)
        );

        assertTargets(finder.getSuitableUnits(rows, false), front, alone, secondFront);
    }

    @Test
    void deadFrontUnitDoesNotCoverLivingUnit() {
        var alive = at("alive", 0, 6);
        var dead = at("dead", 2, 6);
        dead.setAlive(false);

        assertTargets(finder.getSuitableUnits(
                List.of(List.of(alive), List.of(), List.of(dead)), true
        ), alive);
    }

    @Test
    void deadFrontUnitDoesNotCoverLivingUnitOfRightArmy() {
        var dead = at("dead", 24, 6);
        dead.setAlive(false);
        var alive = at("alive", 26, 6);

        assertTargets(finder.getSuitableUnits(
                List.of(List.of(dead), List.of(), List.of(alive)), false
        ), alive);
    }

    @Test
    void gapBetweenUnitsDoesNotMakeBackUnitAccessible() {
        var back = at("back", 0, 9);
        var front = at("front", 2, 9);

        assertTargets(finder.getSuitableUnits(
                List.of(List.of(back), List.of(), List.of(front)), true
        ), front);
    }

    @Test
    void includesUnitsAtBothVerticalBoundaries() {
        var bottom = at("bottom", 0, 0);
        var top = at("top", 1, 20);

        assertTargets(finder.getSuitableUnits(
                List.of(List.of(bottom), List.of(top), List.of()), true
        ), bottom, top);
    }

    @Test
    void returnsEmptyListForEmptyArmy() {
        assertTrue(finder.getSuitableUnits(List.of(), true).isEmpty());
        assertTrue(finder.getSuitableUnits(
                List.of(List.of(), List.of(), List.of()), false
        ).isEmpty());
    }

    @Test
    void returnsEmptyListWhenAllUnitsAreDead() {
        var deadA = at("dead-a", 0, 3);
        var deadB = at("dead-b", 1, 4);
        deadA.setAlive(false);
        deadB.setAlive(false);

        assertTrue(finder.getSuitableUnits(
                List.of(List.of(deadA), List.of(deadB), List.of()), true
        ).isEmpty());
    }
}
