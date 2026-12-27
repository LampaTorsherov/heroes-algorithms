package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.SimulateBattle;

import java.util.*;
import java.util.stream.Collectors;

public final class SimulateBattleImpl implements SimulateBattle {
    // reflection controlled field
    // TODO: Why no setter?! Just WHY?!
    private PrintBattleLog printBattleLog;

    private void move(Unit unit, Set<Unit> allies, Set<Unit> enemies) throws InterruptedException {
        var target = unit.getProgram().attack();
        printBattleLog.printBattleLog(unit, target);
        if (!unit.isAlive()) {
            allies.remove(unit);
        }
        if (target != null && !target.isAlive()) {
            enemies.remove(target);
        }
    }

    private static Unit take(Deque<Unit> queue) {
        Unit ret;
        while ((ret = queue.pollFirst()) != null) {
            if (ret.isAlive()) {
                return ret;
            }
        }
        return null;
    }

    private static Deque<Unit> makeQueue(List<Unit> units) {
        var ret = new ArrayDeque<Unit>();
        for (var unit : units) {
            if (unit.isAlive()) {
                ret.addLast(unit);
            }
        }
        return ret;
    }

    private void doRound(Deque<Unit> pc, Deque<Unit> npc, Set<Unit> pcAlive, Set<Unit> npcAlive) throws InterruptedException {
        while ((!pc.isEmpty() || !npc.isEmpty()) && !pcAlive.isEmpty() && !npcAlive.isEmpty()) {
            var playerUnit = take(pc);
            if (playerUnit != null) {
                move(playerUnit, pcAlive, npcAlive);
            }
            if (pcAlive.isEmpty() || npcAlive.isEmpty()) {
                break;
            }
            var computerUnit = take(npc);
            if (computerUnit != null) {
                move(computerUnit, npcAlive, pcAlive);
            }
        }
    }

    @Override
    public void simulate(Army playerArmy, Army computerArmy) throws InterruptedException {
        // Prepare sorted unit lists
        var sortCmp = Comparator.comparingInt(Unit::getBaseAttack).reversed();
        var pc = playerArmy.getUnits()
                .stream()
                .sorted(sortCmp)
                .collect(Collectors.toList());
        var npc = computerArmy.getUnits()
                .stream()
                .sorted(sortCmp)
                .collect(Collectors.toList());
        // Alive sets
        var pcAlive = pc.stream()
                .filter(Unit::isAlive)
                .collect(Collectors.toCollection(HashSet::new));
        var npcAlive = npc.stream()
                .filter(Unit::isAlive)
                .collect(Collectors.toCollection(HashSet::new));
        // Simulate
        while (!pcAlive.isEmpty() && !npcAlive.isEmpty()) {
            var pcQueue = makeQueue(pc);
            var npcQueue = makeQueue(npc);
            doRound(pcQueue, npcQueue, pcAlive, npcAlive);
            // TODO: Protect from endless battle loop?
        }
    }
}
