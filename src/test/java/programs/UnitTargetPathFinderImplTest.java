package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static programs.TestUnits.at;

final class UnitTargetPathFinderImplTest {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private final UnitTargetPathFinderImpl finder = new UnitTargetPathFinderImpl();

    @Test
    void findsHorizontalShortestPathOnEmptyField() {
        var start = at("start", 2, 5);
        var target = at("target", 8, 5);

        assertShortestPath(start, target, List.of(), 6);
    }

    @Test
    void findsVerticalShortestPathOnEmptyField() {
        var start = at("start", 4, 2);
        var target = at("target", 4, 12);

        assertShortestPath(start, target, List.of(), 10);
    }

    @Test
    void movesDiagonallyInOneStep() {
        var start = at("start", 1, 2);
        var target = at("target", 2, 3);

        assertShortestPath(start, target, List.of(start, target), 1);
    }

    @Test
    void findsShortestPathBetweenOppositeFieldCorners() {
        var start = at("start", 0, 0);
        var target = at("target", WIDTH - 1, HEIGHT - 1);
        var units = List.of(start, target);

        // In an unweighted eight-neighbor grid, open-field distance
        // equals Chebyshev distance: max(abs(dx), abs(dy)).
        assertShortestPath(start, target, units, 26);
        assertShortestPath(target, start, units, 26);
    }

    @Test
    void startEqualsTargetReturnsExactlyOneCell() {
        var start = at("start", 10, 8);

        assertShortestPath(start, start, List.of(start), 0);
    }

    @Test
    void includesBothOccupiedEndpointCells() {
        var start = at("start", 4, 4);
        var target = at("target", 5, 4);

        assertShortestPath(start, target, List.of(start, target), 1);
    }

    @Test
    void avoidsAWallAndFindsTheShortestDetour() {
        var start = at("start", 0, 0);
        var target = at("target", 4, 0);
        var units = new ArrayList<>(List.of(start, target));

        // A wall on x=2 through y=0..2 forces the path to reach y>=3.
        for (int y = 0; y <= 2; y++) {
            units.add(at("wall-" + y, 2, y));
        }

        assertShortestPath(start, target, units, 6);
    }

    @Test
    void returnsEmptyPathWhenACompleteWallSeparatesEndpoints() {
        var start = at("start", 2, 9);
        var target = at("target", 2, 11);
        var units = new ArrayList<>(List.of(start, target));

        for (int x = 0; x < WIDTH; x++) {
            units.add(at("wall-" + x, x, 10));
        }

        assertTrue(finder.getTargetPath(start, target, units).isEmpty());
    }

    @Test
    void returnsEmptyPathWhenTargetIsSurrounded() {
        var start = at("start", 0, 0);
        var target = at("target", 10, 10);
        var units = new ArrayList<>(List.of(start, target));

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    units.add(at("block-" + dx + "-" + dy, 10 + dx, 10 + dy));
                }
            }
        }

        assertTrue(finder.getTargetPath(start, target, units).isEmpty());
    }

    @Test
    void returnsEmptyPathWhenStartIsSurroundedAtBoundary() {
        var start = at("start", 0, 0);
        var target = at("target", 5, 5);

        var units = List.of(
                start, target,
                at("right", 1, 0),
                at("up", 0, 1),
                at("diagonal", 1, 1)
        );

        assertTrue(finder.getTargetPath(start, target, units).isEmpty());
    }

    @Test
    void deadUnitDoesNotBlockTheOnlyExit() {
        var start = at("start", 0, 0);
        var target = at("target", 2, 0);
        var dead = at("dead", 1, 0);
        dead.setAlive(false);

        var units = List.of(
                start, target, dead,
                at("upper", 0, 1),
                at("upper-right", 1, 1)
        );

        var path = assertShortestPath(start, target, units, 2);
        assertEquals(new Cell(1, 0), cell(path.get(1)));
    }

    @Test
    void allowsDiagonalMovementBetweenOrthogonalObstacles() {
        // The specification allows diagonals and gives no additional
        // corner-cutting restriction.
        var start = at("start", 0, 0);
        var target = at("target", 1, 1);
        var units = List.of(
                start, target,
                at("right", 1, 0),
                at("up", 0, 1)
        );

        assertShortestPath(start, target, units, 1);
    }

    @Test
    void matchesReferenceDistancesOnDeterministicRandomFields() {
        // Separate object-based reference BFS; no flat array, parent
        // reconstruction or coordinate conversion shared with production.
        var random = new Random(42);

        for (int scenario = 0; scenario < 40; scenario++) {
            var start = at("start", random.nextInt(WIDTH), random.nextInt(HEIGHT));
            var target = at("target", random.nextInt(WIDTH), random.nextInt(HEIGHT));
            var units = new ArrayList<>(List.of(start, target));
            var occupied = new HashSet<>(List.of(cell(start), cell(target)));
            double density = switch (scenario % 4) {
                case 0 -> 0.10;
                case 1 -> 0.30;
                case 2 -> 0.55;
                default -> 0.80;
            };

            for (int x = 0; x < WIDTH; x++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if (!occupied.contains(new Cell(x, y))
                            && random.nextDouble() < density) {
                        units.add(at("obstacle-" + x + "-" + y, x, y));
                    }
                }
            }

            int expected = referenceDistance(start, target, units);

            if (expected == -1) {
                assertTrue(finder.getTargetPath(start, target, units).isEmpty(),
                        "Scenario " + scenario + ": target is unreachable");
            } else {
                assertShortestPath(start, target, units, expected);
            }
        }
    }

    private List<Edge> assertShortestPath(
            Unit start, Unit target, List<Unit> units, int expectedSteps
    ) {
        var path = finder.getTargetPath(start, target, units);
        assertNotNull(path);
        assertFalse(path.isEmpty());
        assertEquals(expectedSteps + 1, path.size(), "Shortest path length in cells");

        var startCell = cell(start);
        var targetCell = cell(target);
        assertEquals(startCell, cell(path.get(0)), "Incorrect start");
        assertEquals(targetCell, cell(path.get(path.size() - 1)), "Incorrect target");

        var blocked = obstacles(units, startCell, targetCell);
        var visited = new HashSet<Cell>();
        Cell previous = null;

        for (var edge : path) {
            var current = cell(edge);
            assertTrue(inBounds(current), "Cell outside field: " + current);
            assertFalse(blocked.contains(current), "Path crosses an obstacle: " + current);
            assertTrue(visited.add(current), "Repeated cell: " + current);

            if (previous != null) {
                int dx = Math.abs(current.x() - previous.x());
                int dy = Math.abs(current.y() - previous.y());
                assertEquals(1, Math.max(dx, dy),
                        "Steps must connect adjacent cells");
            }
            previous = current;
        }

        return path;
    }

    private static int referenceDistance(Unit start, Unit target, List<Unit> units) {
        var source = cell(start);
        var destination = cell(target);
        var blocked = obstacles(units, source, destination);
        var distances = new HashMap<Cell, Integer>();
        var queue = new ArrayDeque<Cell>();

        queue.addLast(source);
        distances.put(source, 0);

        int[][] directions = {
                {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {1, 1}, {-1, -1}, {1, -1}, {-1, 1}
        };

        while (!queue.isEmpty()) {
            var current = queue.removeFirst();
            int distance = distances.get(current);

            if (current.equals(destination)) {
                return distance;
            }

            for (var direction : directions) {
                var next = new Cell(
                        current.x() + direction[0],
                        current.y() + direction[1]
                );

                if (!inBounds(next) || blocked.contains(next)
                        || distances.containsKey(next)) {
                    continue;
                }

                distances.put(next, distance + 1);
                queue.addLast(next);
            }
        }

        return -1;
    }

    private static Set<Cell> obstacles(List<Unit> units, Cell start, Cell target) {
        var result = new HashSet<Cell>();
        for (var unit : units) {
            if (unit.isAlive()) {
                result.add(cell(unit));
            }
        }
        result.remove(start);
        result.remove(target);
        return result;
    }

    private static boolean inBounds(Cell cell) {
        return cell.x() >= 0 && cell.x() < WIDTH
                && cell.y() >= 0 && cell.y() < HEIGHT;
    }

    private static Cell cell(Unit unit) {
        return new Cell(unit.getxCoordinate(), unit.getyCoordinate());
    }

    private static Cell cell(Edge edge) {
        return new Cell(edge.getX(), edge.getY());
    }

    private record Cell(int x, int y) {
    }
}
