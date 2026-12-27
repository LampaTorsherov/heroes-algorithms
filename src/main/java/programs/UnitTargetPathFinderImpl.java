package programs;

import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.Edge;
import com.battle.heroes.army.programs.UnitTargetPathFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class UnitTargetPathFinderImpl implements UnitTargetPathFinder {
    private static final int WIDTH = 27;
    private static final int HEIGHT = 21;
    private static final int SIZE = WIDTH * HEIGHT;

    // flat matrix to 1d list
    /*
       Transforms:
       int id = y * WIDTH + x;
       int x = id % WIDTH;
       int y = id / WIDTH;
     */

    private static int getId(int x, int y) {
        return y * WIDTH + x;
    }

    private static int getId(Unit unit) {
        return getId(unit.getxCoordinate(), unit.getyCoordinate());
    }

    private static int getX(int id) {
        return id % WIDTH;
    }

    private static int getY(int id) {
        return id / WIDTH;
    }

    private static Edge getEdge(int id) {
        return new Edge(getX(id), getY(id));
    }

    private static boolean[] buildBlocked(List<Unit> list) {
        var ret = new boolean[SIZE];
        for (var unit : list) {
            if (!unit.isAlive()) {
                continue;
            }
            ret[getId(unit)] = true;
        }
        return ret;
    }

    private static boolean bfs(int start, int end, boolean[] blocked, int[] parent) {
        Arrays.fill(parent, -1);
        var queue = new int[SIZE];
        var head = 0;
        var tail = 0;
        queue[tail++] = start;
        parent[start] = start;
        while (head < tail) {
            var node = queue[head++];
            if (node == end) {
                return true;
            }
            var x = getX(node);
            var y = getY(node);
            for (var dx = -1; dx <= 1; ++dx) {
                for (var dy = -1; dy <= 1; ++dy) {
                    if (dx == 0 && dy == 0) {
                        continue;
                    }
                    var nx = x + dx;
                    var ny = y + dy;
                    if (nx < 0 || nx >= WIDTH || ny < 0 || ny >= HEIGHT) {
                        continue;
                    }
                    var next = getId(nx, ny);
                    if (blocked[next] || parent[next] != -1) {
                        continue;
                    }
                    parent[next] = node;
                    queue[tail++] = next;
                }
            }
        }
        return false;
    }

    @Override
    public List<Edge> getTargetPath(Unit attackUnit, Unit targetUnit, List<Unit> existingUnitList) {
        var blocked = buildBlocked(existingUnitList);
        var start = getId(attackUnit);
        var end = getId(targetUnit);
        blocked[start] = false;
        blocked[end] = false;
        var parent = new int[SIZE];
        if (!bfs(start, end, blocked, parent)) {
            return Collections.emptyList();
        }
        var path = new ArrayList<Edge>();
        for (var node = end; node != start; node = parent[node]) {
            path.add(getEdge(node));
        }
        path.add(getEdge(start));
        Collections.reverse(path);
        return path;
    }
}
