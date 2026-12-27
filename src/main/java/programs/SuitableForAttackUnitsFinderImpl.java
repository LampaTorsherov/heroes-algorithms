package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.SuitableForAttackUnitsFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;

public final class SuitableForAttackUnitsFinderImpl implements SuitableForAttackUnitsFinder {
    private static final BiPredicate<Unit, Unit> LEFT_ARMY = (o1, o2) -> o1.getxCoordinate() > o2.getxCoordinate();
    private static final BiPredicate<Unit, Unit> RIGHT_ARMY = (o1, o2) -> o1.getxCoordinate() < o2.getxCoordinate();
    private static final int MAX_HEIGHT = 21;

    @Override
    public List<Unit> getSuitableUnits(List<List<Unit>> unitsByRow, boolean isLeftArmyTarget) {
        var predicate = isLeftArmyTarget ? LEFT_ARMY : RIGHT_ARMY;
        var units = new Unit[MAX_HEIGHT];
        for (var row : unitsByRow) {
            for (var unit : row) {
                if (!unit.isAlive()) {
                    continue;
                }
                var y = unit.getyCoordinate();
                var prev = units[y];
                if (prev == null || predicate.test(unit, prev)) {
                    units[y] = unit;
                }
            }
        }
        return Arrays.stream(units)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
