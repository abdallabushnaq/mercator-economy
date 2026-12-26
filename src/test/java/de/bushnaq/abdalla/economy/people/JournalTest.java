package de.bushnaq.abdalla.economy.people;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** the tools that explain what happened */
class JournalTest {
    private static PeopleMain.Experiment experiment(String name) {
        return PeopleMain.EXPERIMENTS.stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void aDisasterIsInTheJournalAndRaisesAnAlarm() {
        PeopleEconomy       e      = PeopleMain.watch(experiment("half harvest, 1 year"), 1, 103, (o, s) -> {});
        List<Journal.Event> events = e.journal().events();
        assertTrue(events.stream().anyMatch(v -> v.month() == 1200 && v.text().startsWith("harvest is now 50%")));
        Journal.Event alarm = events.stream().filter(v -> v.alarm() && v.month() >= 1200).findFirst().orElseThrow();
        assertTrue(alarm.month() < 1224, alarm.toString());
        assertTrue(e.journal().before(alarm, 24).stream().anyMatch(v -> v.text().startsWith("harvest")));
    }

    @Test
    void auditingEveryStepDoesNotChangeTheHistory() {
        PeopleParams strict = new PeopleParams();
        strict.auditEveryStep = true;
        PeopleEconomy a = new PeopleEconomy(new PeopleParams(), 5);
        PeopleEconomy b = new PeopleEconomy(strict, 5);
        for (int m = 0; m < 240; m++)
            assertEquals(a.advanceMonth(), b.advanceMonth());
    }

    @Test
    void anErrorSaysWhereItHappened() {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 42);
        for (int m = 0; m < 30; m++)
            e.advanceMonth();
        e.businesses.getFirst().owner = null;
        String message = assertThrows(IllegalStateException.class, () -> {
            for (int m = 0; m < 12; m++)
                e.advanceMonth();
        }).getMessage();
        assertTrue(message.startsWith("seed 42, month 3"), message);
        assertTrue(message.contains("step '"), message);
    }

    /** nobody has money: the economy does nothing, and that must not count as stable */
    @Test
    void aStandstillRaisesAnAlarm() {
        Journal     j    = new Journal();
        PeopleStats busy = new PeopleEconomy(new PeopleParams(), 1).advanceMonth();
        for (int m = 0; m < 24; m++)
            j.endMonth(busy);
        assertTrue(j.events().stream().noneMatch(v -> v.text().startsWith("STANDSTILL")));
        PeopleParams broke = new PeopleParams();
        broke.moneyPerPerson = 0;
        broke.cashMonths     = 0;
        broke.bankFunds      = 0;
        j.endMonth(new PeopleEconomy(broke, 1).advanceMonth());
        assertTrue(j.events().stream().anyMatch(v -> v.text().startsWith("STANDSTILL")));
    }

    @Test
    void everyBusinessCanExplainItself() {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 1);
        e.advanceMonth();
        assertTrue(e.describe(0).startsWith("farm 0"));
        assertNull(e.describe(100_000));
    }

    @Test
    void writesAReport(@TempDir Path folder) throws IOException {
        PeopleMain.debug(experiment("normal"), 1, 20, folder);
        String page = Files.readString(folder.resolve("normal-seed-1.html"));
        assertTrue(page.contains("Wealth of the richest 1%"));
        assertFalse(page.contains("@MARKS@"));
    }
}
