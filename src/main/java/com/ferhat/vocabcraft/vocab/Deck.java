package com.ferhat.vocabcraft.vocab;

import java.util.List;

/**
 * A list of words, e.g. "jlpt_n5".
 *
 * @param id    deck id, used in the config and commands
 * @param title   display name, e.g. "JLPT N5"
 * @param ordered the words are listed from easiest to hardest ("order": "easiest-first" in the JSON): new words
 *                are introduced in that order. Otherwise new words come in random order.
 */
public record Deck(String id, String title, List<VocabEntry> words, boolean ordered) {
	public Deck {
		words = List.copyOf(words);
	}

	public Deck(String id, String title, List<VocabEntry> words) {
		this(id, title, words, false);
	}
}
