package com.ferhat.vocabcraft.challenge;

public enum Direction {
	/** Shown the word in the player's language, answer in the language they learn ("cat" → 猫 / neko). */
	TO_TARGET,
	/** Shown the word in the language they learn, answer in their own language (猫 → "cat"). */
	FROM_TARGET
}
