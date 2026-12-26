package de.bushnaq.abdalla.economy.people;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Remembers what happened and why, and raises an alarm when something starts to go wrong. It only watches: a run with the same
 * seed gives the same history, no matter who reads the journal.
 */
public final class Journal {
    enum Alarm {HUNGER, STARVATION, UNEMPLOYMENT, FOOD_PRICE, WEALTH, BANK_FAILURE, FEW_BUSINESSES, SHRINKING, STANDSTILL}

    /** @param alarm true if this is a warning and not something that somebody did */
    public record Event(int month, boolean alarm, String text) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "year %3d month %2d %s %s", month / 12, month % 12 + 1, alarm ? "!!" : "  ", text);
        }
    }

    /** month in which an alarm was last true, it is only reported again after two quiet years */
    private final Map<Alarm, Integer> active = new EnumMap<>(Alarm.class);
    private final List<Event>         events = new ArrayList<>();
    private final List<PeopleStats>   last   = new ArrayList<>();
    private int                       month;

    void add(String format, Object... values) {
        events.add(new Event(month, false, String.format(Locale.ROOT, format, values)));
    }

    private void alarm(Alarm alarm, boolean on, String format, Object... values) {
        if (!on)
            return;
        Integer before = active.put(alarm, month);
        if (before == null || month - before > 24)
            events.add(new Event(month, true, alarm + ": " + String.format(Locale.ROOT, format, values)));
    }

    void endMonth(PeopleStats s) {
        last.add(s);
        if (last.size() > 121)
            last.removeFirst();
        PeopleStats year   = last.get(Math.max(0, last.size() - 13));
        PeopleStats decade = last.getFirst();
        alarm(Alarm.HUNGER, s.hungry() > 0, "%d of %d people missed food", s.hungry(), s.people());
        alarm(Alarm.STARVATION, s.starved() > 0, "%d people starved", s.starved());
        alarm(Alarm.UNEMPLOYMENT, month > 24 && s.unemployment() > 0.25, "%.0f%% have no job", 100 * s.unemployment());
        alarm(Alarm.FOOD_PRICE, s.foodPrice() > 2 * year.foodPrice(), "food price went from %.3f to %.3f within a year", year.foodPrice(), s.foodPrice());
        alarm(Alarm.WEALTH, s.richest() > 0.4, "the richest 1%% own %.0f%%", 100 * s.richest());
        alarm(Alarm.BANK_FAILURE, s.bankFailures() > 0, "bank customers lost money");
        alarm(Alarm.FEW_BUSINESSES, s.businesses() < 0.6 * decade.businesses(), "businesses fell from %d to %d within ten years", decade.businesses(), s.businesses());
        alarm(Alarm.SHRINKING, s.people() < 0.8 * decade.people(), "population fell from %d to %d within ten years", decade.people(), s.people());
        double trade = (double) s.purchases() / Math.max(1, s.people()), usual = last.stream().mapToDouble(o -> (double) o.purchases() / Math.max(1, o.people())).average().orElse(0);
        alarm(Alarm.STANDSTILL, trade < 0.6 * usual, "only %.2f purchases per person this month, %.2f are usual", trade, usual);
        month++;
    }

    public List<Event> events() {
        return List.copyOf(events);
    }

    /** what happened in the months before */
    List<Event> before(Event e, int months) {
        return events.stream().filter(o -> !o.alarm && o.month <= e.month && o.month > e.month - months).toList();
    }

    int month() {
        return month;
    }

    String latest(int count) {
        StringBuilder b = new StringBuilder();
        for (Event e : events.subList(Math.max(0, events.size() - count), events.size()))
            b.append("\n  ").append(e);
        return b.toString();
    }
}
