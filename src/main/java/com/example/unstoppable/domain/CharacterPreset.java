package com.example.unstoppable.domain;

import java.util.List;

/**
 * The six premade crawlers from the character card pack. Selecting one fills
 * the free-form crawler name and the three Character Card deck slots, which
 * stay editable afterwards.
 */
public enum CharacterPreset {

    CARL("Carl", List.of(
            "Protective Shell", "Smush", "Goddamnit, Donut!")),
    DONUT("Donut", List.of(
            "Mongo", "Loyal Family", "Magic Missile")),
    ARCHIE("Archie", List.of(
            "Summon Swarm", "Drink About It", "Grapple")),
    IMANI("Imani", List.of(
            "Meadow Lark United", "Volanda Martinez", "Chris Andrews")),
    KATIA("Katia", List.of(
            "Reshape", "Absorb Mass", "Rush")),
    PREPOTENTE("Prepotente", List.of(
            "Stacking Debuff", "Stacking Debuff", "Bianca"));

    private final String label;
    private final List<String> startingCards;

    CharacterPreset(String label, List<String> startingCards) {
        this.label = label;
        this.startingCards = startingCards;
    }

    public String label() {
        return label;
    }

    /**
     * The three Character Card A/B/C names, in slot order.
     */
    public List<String> startingCards() {
        return startingCards;
    }
}
