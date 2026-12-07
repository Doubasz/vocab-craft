package com.ferhat.vocabcraft.vocab;

/** A word and the deck it was drawn from. */
public record DeckWord(String deckId, VocabEntry entry) {
}
