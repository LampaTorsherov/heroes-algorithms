package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.GeneratePreset;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public final class GeneratePresetImpl implements GeneratePreset {
    private static final int MAX_UNITS_PER_TYPE = 11;
    private static final int ARMY_WIDTH = 3;
    private static final int HEIGHT = 21;
    private static final int CAPACITY = ARMY_WIDTH * HEIGHT;

    private static int compareEfficiency(Unit a, Unit b) {
        int result = Long.compare((long) b.getBaseAttack() * a.getCost(), (long) a.getBaseAttack() * b.getCost());
        if (result != 0) {
            return result;
        }
        return Long.compare((long) b.getHealth() * a.getCost(), (long) a.getHealth() * b.getCost());
    }

    private static boolean isRanged(Unit unit) {
        return "archer".equalsIgnoreCase(unit.getUnitType());
    }

    private static Position getPosition(int slot) {
        int x = ARMY_WIDTH - 1 - slot / HEIGHT;
        int offset = slot % HEIGHT;
        if (x == 0) {
            offset = HEIGHT - 1 - offset;
        }
        int y = HEIGHT / 2 + (offset % 2 == 0 ? -offset / 2 : (offset + 1) / 2);
        return new Position(x, y);
    }

    private static Unit createUnit(Unit template, int index, Position position) {
        var unit = new Unit(
                template.getUnitType() + " " + index,
                template.getUnitType(),
                template.getHealth(),
                template.getBaseAttack(),
                template.getCost(),
                template.getAttackType(),
                new HashMap<>(template.getAttackBonuses()),
                new HashMap<>(template.getDefenceBonuses()),
                position.x(),
                position.y()
        );
        unit.setAlive(true);
        return unit;
    }

    @Override
    public Army generate(List<Unit> unitList, int maxPoints) {
        var templates = new ArrayList<>(unitList);
        templates.sort(GeneratePresetImpl::compareEfficiency);
        var units = new ArrayList<Unit>();
        var remainingPoints = maxPoints;
        int front = 0;
        int rear = CAPACITY - 1;
        for (var template : templates) {
            var cost = template.getCost();
            var count = Math.min(MAX_UNITS_PER_TYPE, remainingPoints / cost);
            count = Math.min(count, rear - front + 1);
            for (int i = 0; i < count; i++) {
                int slot = isRanged(template) ? rear-- : front++;
                var position = getPosition(slot);
                units.add(createUnit(template, units.size() + 1, position));
            }
            remainingPoints -= count * cost;
        }
        var army = new Army(units);
        army.setPoints(maxPoints - remainingPoints);
        return army;
    }

    private record Position(int x, int y) {
    }
}
