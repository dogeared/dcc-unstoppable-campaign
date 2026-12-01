package com.example.unstoppable.domain;

/**
 * How many crawlers the campaign seats at creation time.
 */
public enum PlayerMode {

    SOLO("Solo", 1),
    COOP("2-player co-op", 2);

    private final String label;
    private final int seats;

    PlayerMode(String label, int seats) {
        this.label = label;
        this.seats = seats;
    }

    public String label() {
        return label;
    }

    public int seats() {
        return seats;
    }
}
