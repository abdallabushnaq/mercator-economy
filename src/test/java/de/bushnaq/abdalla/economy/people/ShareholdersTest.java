package de.bushnaq.abdalla.economy.people;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShareholdersTest {
    /** the table must behave like a map that remembers the order, because the order decides who acts first */
    @Test
    void behavesLikeAnOrderedMap() {
        Random            r        = new Random(1);
        Shareholders      table    = new Shareholders();
        Map<Family, Long> map      = new LinkedHashMap<>();
        List<Family>      families = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            Family f = new Family(null);
            f.place = i;
            families.add(f);
        }
        for (int step = 0; step < 20_000; step++) {
            Family f = families.get(r.nextInt(families.size()));
            if (step % 5_000 == 4_999) {
                table.clear();
                map.clear();
            } else if (r.nextInt(5) < 3) {
                long n = 1 + r.nextInt(100);
                assertEquals(!map.containsKey(f), table.add(f, n));
                map.merge(f, n, Long::sum);
            } else
                assertEquals(map.remove(f) != null, table.remove(f));
            assertEquals(map.size(), table.size());
            assertEquals(map.values().stream().mapToLong(n -> n).sum(), table.total());
            assertEquals(map.getOrDefault(f, 0L), table.of(f));
            int row = 0;
            for (Map.Entry<Family, Long> e : map.entrySet()) {
                assertEquals(e.getKey(), table.family(row));
                assertEquals(e.getKey().place, table.place(row));
                assertEquals(e.getValue(), table.amount(row++));
            }
        }
    }
}
