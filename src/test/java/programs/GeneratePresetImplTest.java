package programs;

import com.battle.heroes.army.Unit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static programs.TestUnits.template;

final class GeneratePresetImplTest {
    private final GeneratePresetImpl generator = new GeneratePresetImpl();

    private static List<Unit> defaultTemplates() {
        return List.of(
                template("archer", 35, 15, 50),
                template("knight", 100, 40, 150),
                template("swordsman", 70, 20, 75),
                template("pikeman", 50, 10, 40)
        );
    }

    @Test
    void neverExceedsBudgetAndReportsActualCost() {
        var templates = defaultTemplates();

        for (int budget : new int[]{1, 39, 40, 49, 50, 150, 1499, 1500, 2500}) {
            var army = generator.generate(templates, budget);
            int actualCost = army.getUnits().stream().mapToInt(Unit::getCost).sum();

            assertTrue(actualCost <= budget, "Budget: " + budget);
            assertEquals(actualCost, army.getPoints());
            for (var template : templates) {
                long count = army.getUnits().stream()
                        .filter(unit -> unit.getUnitType().equals(template.getUnitType()))
                        .count();
                assertTrue(count <= 11, "Exceeds limit for " + template.getUnitType());
            }
        }
    }

    @Test
    void buysAtMostElevenOfEachTypeEvenWithHugeBudget() {
        var templates = defaultTemplates();
        var army = generator.generate(templates, 100_000);

        assertEquals(44, army.getUnits().size());
        assertEquals(templates.stream().mapToInt(Unit::getCost).sum() * 11, army.getPoints());

        for (var template : templates) {
            long count = army.getUnits().stream()
                    .filter(unit -> unit.getUnitType().equals(template.getUnitType()))
                    .count();
            assertEquals(11L, count);
        }
    }

    @Test
    void prioritizesAttackPerPointOverRawAttack() {
        var efficient = template("archer", 30, 15, 50);
        var strongerButCostlier = template("knight", 100, 40, 150);

        var army = generator.generate(List.of(strongerButCostlier, efficient), 150);

        assertEquals(3, army.getUnits().size());
        assertTrue(army.getUnits().stream().allMatch(u -> u.getUnitType().equals("archer")));
        assertEquals(150, army.getPoints());
    }

    @Test
    void comparesFractionalRatiosWithoutIntegerTruncation() {
        var bestRatio = template("archer", 10, 3, 7);
        var worseRatio = template("pikeman", 100, 2, 5);

        var army = generator.generate(List.of(worseRatio, bestRatio), 7);

        assertEquals(1, army.getUnits().size());
        assertEquals("archer", army.getUnits().get(0).getUnitType());
        assertEquals(7, army.getPoints());
    }

    @Test
    void usesHealthPerPointToBreakAttackRatioTies() {
        var healthier = template("swordsman", 60, 10, 20);
        var lessHealthy = template("knight", 100, 20, 40);

        var army = generator.generate(List.of(lessHealthy, healthier), 40);

        assertEquals(2, army.getUnits().size());
        assertTrue(army.getUnits().stream().allMatch(u -> u.getUnitType().equals("swordsman")));
    }

    @Test
    void spendsRemainingPointsOnAffordableLowerPriorityTypes() {
        var preferred = template("archer", 30, 10, 10);
        var alternative = template("pikeman", 20, 2, 7);

        var army = generator.generate(List.of(alternative, preferred), 17);

        assertEquals(2, army.getUnits().size());
        assertEquals(List.of("archer", "pikeman"),
                army.getUnits().stream().map(Unit::getUnitType).toList());
        assertEquals(17, army.getPoints());
    }

    @Test
    void skipsUnaffordableTypeAndBuysCheaperOne() {
        var expensive = template("knight", 100, 100, 100);
        var affordable = template("pikeman", 25, 5, 20);

        var army = generator.generate(List.of(expensive, affordable), 40);

        assertEquals(2, army.getUnits().size());
        assertTrue(army.getUnits().stream().allMatch(u -> u.getUnitType().equals("pikeman")));
        assertEquals(40, army.getPoints());
    }

    @Test
    void zeroBudgetAndInsufficientBudgetProduceEmptyArmies() {
        for (int budget : new int[]{0, 39}) {
            var army = generator.generate(defaultTemplates(), budget);

            assertTrue(army.getUnits().isEmpty());
            assertEquals(0, army.getPoints());
        }
    }

    @Test
    void emptyTemplateListProducesEmptyArmy() {
        var army = generator.generate(List.of(), 1500);

        assertTrue(army.getUnits().isEmpty());
        assertEquals(0, army.getPoints());
    }

    @Test
    void createsIndependentUnitsAndCopiesTemplateCharacteristics() {
        var template = template("archer", 75, 20, 50);
        var army = generator.generate(List.of(template), 100);
        var first = army.getUnits().get(0);
        var second = army.getUnits().get(1);

        assertNotSame(template, first);
        assertNotSame(template, second);
        assertNotSame(first, second);
        assertEquals(template.getUnitType(), first.getUnitType());
        assertEquals(template.getHealth(), first.getHealth());
        assertEquals(template.getBaseAttack(), first.getBaseAttack());
        assertEquals(template.getCost(), first.getCost());
        assertEquals(template.getAttackType(), first.getAttackType());
        assertTrue(first.isAlive());
        assertTrue(second.isAlive());

        assertEquals(template.getAttackBonuses(), first.getAttackBonuses());
        assertEquals(template.getDefenceBonuses(), first.getDefenceBonuses());
        assertNotSame(template.getAttackBonuses(), first.getAttackBonuses());
        assertNotSame(template.getDefenceBonuses(), first.getDefenceBonuses());
        assertNotSame(first.getAttackBonuses(), second.getAttackBonuses());
        assertNotSame(first.getDefenceBonuses(), second.getDefenceBonuses());

        first.setHealth(1);
        first.getAttackBonuses().clear();
        first.getDefenceBonuses().clear();

        assertEquals(75, template.getHealth());
        assertEquals(75, second.getHealth());
        assertEquals(template.getAttackBonuses(), second.getAttackBonuses());
        assertEquals(template.getDefenceBonuses(), second.getDefenceBonuses());
        assertFalse(template.getAttackBonuses().isEmpty());
        assertFalse(template.getDefenceBonuses().isEmpty());
    }

    @Test
    void assignsUniqueNamesAndCoordinatesInComputerDeploymentZone() {
        var army = generator.generate(defaultTemplates(), 100_000);
        var names = new HashSet<String>();
        var positions = new HashSet<Position>();

        for (var unit : army.getUnits()) {
            int x = unit.getxCoordinate();
            int y = unit.getyCoordinate();

            assertTrue(x >= 0 && x <= 2, "Invalid x: " + x);
            assertTrue(y >= 0 && y <= 20, "Invalid y: " + y);
            assertTrue(unit.isAlive());
            assertTrue(names.add(unit.getName()), "Duplicate name");
            assertTrue(positions.add(new Position(x, y)), "Duplicate position");
        }
        assertEquals(44, positions.size());
    }

    @Test
    void placesArchersBehindMeleeAndDoesNotReorderInput() {
        var melee = template("swordsman", 60, 10, 50);
        var archer = template("archer", 30, 20, 50);
        var input = new ArrayList<>(List.of(melee, archer));

        // A sufficient budget produces eleven of both types.
        var army = generator.generate(input, 1100);

        assertEquals(List.of(melee, archer), input);
        assertEquals(22, army.getUnits().size());
        for (var unit : army.getUnits()) {
            assertEquals(unit.getUnitType().equals("archer") ? 0 : 2,
                    unit.getxCoordinate());
        }
    }

    private record Position(int x, int y) {
    }
}
