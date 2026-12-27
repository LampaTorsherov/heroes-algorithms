package programs;

import com.battle.heroes.army.Army;
import com.battle.heroes.army.Unit;
import com.battle.heroes.army.programs.PrintBattleLog;
import com.battle.heroes.army.programs.Program;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static programs.TestUnits.at;

final class SimulateBattleImplTest {
    private static final int MAX_ATTACKS = 10_000;
    private final SimulateBattleImpl simulator = new SimulateBattleImpl();
    private final List<Turn> attacks = new ArrayList<>();
    private final List<Turn> logs = new ArrayList<>();

    private record Turn(Unit attacker, Unit target) {
    }

    @FunctionalInterface
    private interface Attack {
        Unit run() throws InterruptedException;
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // The game injects this dependency through reflection.
        var field = SimulateBattleImpl.class.getDeclaredField("printBattleLog");
        field.setAccessible(true);
        field.set(simulator, (PrintBattleLog) (attacker, target) -> {
            assertTrue(logs.size() < attacks.size(), "Log without a completed attack");
            var expected = attacks.get(logs.size());
            assertSame(expected.attacker(), attacker);
            assertSame(expected.target(), target);
            logs.add(new Turn(attacker, target));
        });
    }

    @Test
    void sortsBothArmiesAndAlternatesTurnsWithoutReorderingOriginalLists() {
        var pStrong = unit("pStrong", 30);
        var pWeak = unit("pWeak", 10);
        var cStrong = unit("cStrong", 40);
        var cWeak = unit("cWeak", 20);

        // Player starts each round; the attack value sorts each side separately.
        script(pStrong, () -> hit(cStrong.isAlive() ? cStrong : cWeak, 50));
        script(cStrong, () -> hit(pStrong, 1));
        script(pWeak, () -> hit(cStrong, 50));
        script(cWeak, () -> hit(pStrong, 1));
        // cWeak has 50 HP, so pStrong kills it on the next round.
        cWeak.setHealth(50);

        var player = army(pWeak, pStrong);
        var computer = army(cWeak, cStrong);
        runBattle(player, computer);

        assertTurns(pStrong, cStrong, pWeak, cWeak, pStrong);
        assertEquals(List.of(pWeak, pStrong), player.getUnits());
        assertEquals(List.of(cWeak, cStrong), computer.getUnits());
        assertFalse(cStrong.isAlive());
        assertFalse(cWeak.isAlive());
    }

    @Test
    void playerFinishesRemainingTurnsWhenComputerQueueIsExhausted() {
        var p1 = unit("p1", 30);
        var p2 = unit("p2", 20);
        var p3 = unit("p3", 10);
        var c = unit("c", 10);

        script(p1, () -> hit(c, 10));
        script(c, () -> hit(p1, 10));
        script(p2, () -> hit(c, 10));
        script(p3, () -> kill(c));

        runBattle(army(p3, p1, p2), army(c));

        assertTurns(p1, c, p2, p3);
        assertFalse(c.isAlive());
    }

    @Test
    void computerFinishesRemainingTurnsWhenPlayerQueueIsExhausted() {
        var p = unit("p", 10);
        var c1 = unit("c1", 30);
        var c2 = unit("c2", 20);
        var c3 = unit("c3", 10);

        script(p, () -> hit(c1, 10));
        script(c1, () -> hit(p, 10));
        script(c2, () -> hit(p, 10));
        script(c3, () -> kill(p));

        runBattle(army(p), army(c3, c1, c2));

        assertTurns(p, c1, c2, c3);
        assertFalse(p.isAlive());
    }

    @Test
    void skipsUnitsKilledBeforeTheirTurnOnEitherSide() {
        var p1 = unit("p1", 30);
        var p2 = unit("p2", 20);
        var p3 = unit("p3", 10);
        var c1 = unit("c1", 30);
        var c2 = unit("c2", 10);

        script(p1, () -> kill(c1));
        script(c2, () -> kill(p2));
        script(p3, () -> kill(c2));
        forbidAttack(p2);
        forbidAttack(c1);

        runBattle(army(p2, p3, p1), army(c2, c1));

        assertTurns(p1, c2, p3);
        assertFalse(p2.isAlive());
        assertFalse(c1.isAlive());
        assertFalse(c2.isAlive());
    }

    @Test
    void ignoresUnitsAlreadyDeadAtStart() {
        var deadPlayer = unit("deadPlayer", 100);
        var deadComputer = unit("deadComputer", 100);
        kill(deadPlayer);
        kill(deadComputer);
        forbidAttack(deadPlayer);
        forbidAttack(deadComputer);

        var p = unit("p", 10);
        var c = unit("c", 10);
        script(p, () -> kill(c));
        forbidAttack(c);

        runBattle(army(deadPlayer, p), army(deadComputer, c));

        assertTurns(p);
    }

    @Test
    void doesNotAttackIfAnArmyIsEmptyOrAlreadyDefeated() {
        var p = unit("p", 10);
        var c = unit("c", 10);
        var dead = unit("dead", 10);
        kill(dead);
        forbidAttack(p);
        forbidAttack(c);
        forbidAttack(dead);

        runBattle(army(), army());
        runBattle(army(p), army());
        runBattle(army(), army(c));
        runBattle(army(p), army(dead));
        runBattle(army(dead), army(c));

        assertTrue(attacks.isEmpty());
        assertTrue(logs.isEmpty());
    }

    @Test
    void repeatsRoundsEvenWhenNeitherArmyLosesUnitsInFirstRound() {
        var p = unit("p", 20);
        var c = unit("c", 10);
        c.setHealth(60);

        script(p, () -> hit(c, 20));
        script(c, () -> hit(p, 10));

        runBattle(army(p), army(c));

        assertTurns(p, c, p, c, p);
        assertEquals(80, p.getHealth());
        assertEquals(0, c.getHealth());
        assertFalse(c.isAlive());
    }

    @Test
    void logsNullTargetAndContinuesAfterAUnitCannotFindATarget() {
        var p = unit("p", 10);
        var c = unit("c", 10);
        var firstAttack = new boolean[]{true};

        script(p, () -> {
            if (firstAttack[0]) {
                firstAttack[0] = false;
                return null;
            }
            return kill(c);
        });
        script(c, () -> hit(p, 10));

        runBattle(army(p), army(c));

        assertTurns(p, c, p);
        assertNull(logs.get(0).target());
        assertSame(p, logs.get(1).target());
        assertSame(c, logs.get(2).target());
        assertEquals(90, p.getHealth());
    }

    @Test
    void stopsImmediatelyAfterLastOpponentDies() {
        var p1 = unit("p1", 20);
        var p2 = unit("p2", 10);
        var c = unit("c", 10);

        script(p1, () -> kill(c));
        forbidAttack(p2);
        forbidAttack(c);

        runBattle(army(p2, p1), army(c));

        assertTurns(p1);
        assertTrue(p2.isAlive());
    }

    @Test
    void stopsImmediatelyAfterLastPlayerDies() {
        var p = unit("p", 10);
        var c1 = unit("c1", 20);
        var c2 = unit("c2", 10);

        script(p, () -> hit(c1, 1));
        script(c1, () -> kill(p));
        forbidAttack(c2);

        runBattle(army(p), army(c2, c1));

        assertTurns(p, c1);
        assertTrue(c2.isAlive());
    }

    @Test
    void handlesSimultaneousDeathOfAttackerAndTargetWithSurvivors() {
        var p1 = unit("p1", 20);
        var p2 = unit("p2", 10);
        var c1 = unit("c1", 20);
        var c2 = unit("c2", 10);

        script(p1, () -> {
            kill(p1);
            return kill(c1);
        });
        forbidAttack(c1);
        script(c2, () -> hit(p2, 10));
        script(p2, () -> kill(c2));

        runBattle(army(p1, p2), army(c1, c2));

        assertTurns(p1, c2, p2);
        assertFalse(p1.isAlive());
        assertFalse(c1.isAlive());
        assertFalse(c2.isAlive());
        assertTrue(p2.isAlive());
    }

    @Test
    void stopsWhenLastAttackerDiesEvenIfOpponentsRemain() {
        var p = unit("p", 10);
        var c1 = unit("c1", 20);
        var c2 = unit("c2", 10);

        script(p, () -> {
            kill(p);
            return kill(c1);
        });
        forbidAttack(c1);
        forbidAttack(c2);

        runBattle(army(p), army(c1, c2));

        assertTurns(p);
        assertFalse(p.isAlive());
        assertFalse(c1.isAlive());
        assertTrue(c2.isAlive());
    }

    @Test
    void endsBattleWhenBothLastUnitsDieInTheSameAttack() {
        var p = unit("p", 10);
        var c = unit("c", 10);

        script(p, () -> {
            kill(p);
            return kill(c);
        });
        forbidAttack(c);

        runBattle(army(p), army(c));

        assertTurns(p);
        assertFalse(p.isAlive());
        assertFalse(c.isAlive());
    }

    @Test
    void propagatesInterruptedExceptionWithoutExecutingFurtherTurns() throws Exception {
        var p = unit("p", 10);
        var c = unit("c", 10);
        var interruption = new InterruptedException("test interruption");

        script(p, () -> {
            throw interruption;
        });
        forbidAttack(c);

        var thrown = assertThrows(InterruptedException.class,
                () -> simulator.simulate(army(p), army(c)));

        assertSame(interruption, thrown);
        assertTrue(logs.isEmpty());
    }

    @Test
    void processesLargeSyntheticArmiesWithoutExtraTurns() {
        // The simulator itself has no field-size restriction. Attacks are stubs,
        // so this tests scheduling, not the game AI or spatial mechanics.
        var count = 2_000;
        var players = new ArrayList<Unit>(count);
        var computers = new ArrayList<Unit>(count);
        for (int i = 0; i < count; i++) {
            players.add(unit("p" + i, count - i));
            computers.add(unit("c" + i, count - i));
        }

        for (int i = 0; i < count; i++) {
            var target = computers.get(i);
            script(players.get(i), () -> kill(target));
            script(computers.get(i), () -> null);
        }

        runBattle(army(players.toArray(Unit[]::new)), army(computers.toArray(Unit[]::new)));

        assertEquals(2 * count - 1, attacks.size());
        for (int i = 0; i < count; i++) {
            assertSame(players.get(i), attacks.get(2 * i).attacker());
            assertSame(computers.get(i), attacks.get(2 * i).target());
            if (i + 1 < count) {
                assertSame(computers.get(i + 1), attacks.get(2 * i + 1).attacker());
                assertNull(attacks.get(2 * i + 1).target());
            }
        }
        assertTrue(players.stream().allMatch(Unit::isAlive));
        assertTrue(computers.stream().noneMatch(Unit::isAlive));
    }

    private static Unit unit(String name, int attack) {
        var unit = at(name, 0, 0);
        unit.setBaseAttack(attack);
        return unit;
    }

    private static Army army(Unit... units) {
        var army = new Army();
        // A simulator may read this list, but must not sort it in place.
        army.setUnits(List.of(units));
        return army;
    }

    private static Unit hit(Unit target, int damage) {
        assertTrue(target.isAlive(), "Attack targeted a dead unit");
        target.setHealth(Math.max(0, target.getHealth() - damage));
        if (target.getHealth() == 0) {
            target.setAlive(false);
        }
        return target;
    }

    private static Unit kill(Unit target) {
        target.setHealth(0);
        target.setAlive(false);
        return target;
    }

    private void script(Unit attacker, Attack attack) {
        attacker.setProgram(new Program(attacker, null, null, null) {
            @Override
            public Unit attack() throws InterruptedException {
                assertTrue(attacker.isAlive(), "Dead unit got a turn");
                assertEquals(attacks.size(), logs.size(), "Previous attack was not logged");
                assertTrue(attacks.size() < MAX_ATTACKS, "Too many attacks; possible endless loop");
                var target = attack.run();
                attacks.add(new Turn(attacker, target));
                return target;
            }
        });
    }

    private void forbidAttack(Unit unit) {
        script(unit, () -> fail("Unexpected turn: " + unit.getName()));
    }

    private void runBattle(Army player, Army computer) {
        assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> simulator.simulate(player, computer));
        assertEquals(attacks, logs, "Every completed attack must be logged exactly once");
    }

    private void assertTurns(Unit... expected) {
        assertEquals(List.of(expected), attacks.stream().map(Turn::attacker).toList());
    }
}
