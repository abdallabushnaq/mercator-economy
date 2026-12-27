package de.bushnaq.abdalla.economy.people;

import java.util.Arrays;

/**
 * Who holds how many shares of one business, without its owner. A small table instead of a map, because a family has dozens of shareholdings
 * and all of them are read several times a month. Rows stay in the order in which the families bought their first share.
 */
final class Shareholders {
    private long[]   amounts  = new long[4];
    private Family[] families = new Family[4];
    private int      size;
    /** {@link Family#place} of every row, so that sums per family do not have to touch the family */
    private int[]    places   = new int[4];
    private long     total;

    /** @return true if the family had none before */
    boolean add(Family f, long n) {
        total += n;
        int row = row(f);
        if (row >= 0) {
            amounts[row] += n;
            return false;
        }
        if (size == amounts.length) {
            amounts  = Arrays.copyOf(amounts, 2 * size);
            families = Arrays.copyOf(families, 2 * size);
            places   = Arrays.copyOf(places, 2 * size);
        }
        amounts[size]  = n;
        families[size] = f;
        places[size++] = f.place;
        return true;
    }

    long amount(int row) {
        return amounts[row];
    }

    void clear() {
        Arrays.fill(families, 0, size, null);
        size  = 0;
        total = 0;
    }

    Family family(int row) {
        return families[row];
    }

    boolean isEmpty() {
        return size == 0;
    }

    long of(Family f) {
        int row = row(f);
        return row < 0 ? 0 : amounts[row];
    }

    int place(int row) {
        return places[row];
    }

    /** @return false if the family had none */
    boolean remove(Family f) {
        int row = row(f);
        if (row < 0)
            return false;
        total -= amounts[row];
        size--;
        System.arraycopy(amounts, row + 1, amounts, row, size - row);
        System.arraycopy(families, row + 1, families, row, size - row);
        System.arraycopy(places, row + 1, places, row, size - row);
        families[size] = null;
        return true;
    }

    private int row(Family f) {
        for (int i = 0; i < size; i++)
            if (places[i] == f.place)
                return i;
        return -1;
    }

    int size() {
        return size;
    }

    /** the shares of all rows together */
    long total() {
        return total;
    }
}
