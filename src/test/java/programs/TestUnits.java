package programs;

import com.battle.heroes.army.Unit;

import java.util.HashMap;
import java.util.Map;

final class TestUnits {
    private TestUnits() {
    }

    static Unit at(String name, int x, int y) {
        return unit(name, "swordsman", 100, 10, 50, x, y);
    }

    static Unit template(String type, int health, int attack, int cost) {
        return unit(type, type, health, attack, cost, 0, 0);
    }

    private static Unit unit(
            String name, String type, int health, int attack, int cost, int x, int y
    ) {
        var unit = new Unit(
                name, type, health, attack, cost,
                "archer".equals(type) ? "Ranged combat" : "Close combat",
                new HashMap<>(Map.of("knight", 1.25)),
                new HashMap<>(Map.of("archer", 0.75)),
                x, y
        );
        unit.setAlive(true);
        return unit;
    }
}
