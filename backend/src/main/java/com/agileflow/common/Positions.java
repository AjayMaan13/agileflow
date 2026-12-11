package com.agileflow.common;

import java.util.List;

/** Keeps sibling positions contiguous: 0, 1, 2, ... */
public final class Positions {

    private Positions() {
    }

    /** Inserts at the given index, or at the end if the index is past it. */
    public static <T extends Positioned> void insert(List<T> siblings, T item, int index) {
        siblings.add(Math.min(index, siblings.size()), item);
        renumber(siblings);
    }

    public static <T extends Positioned> void renumber(List<T> siblings) {
        for (int i = 0; i < siblings.size(); i++) {
            siblings.get(i).setPosition(i);
        }
    }
}
