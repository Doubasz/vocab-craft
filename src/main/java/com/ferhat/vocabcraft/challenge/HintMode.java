package com.ferhat.vocabcraft.challenge;

/** When hints are shown. A right answer after a hint keeps the streak but doesn't move the word up a box. */
public enum HintMode {
	/** No hints. */
	OFF,
	/** Only when the player types "?" in chat. */
	ASK,
	/** Automatically at half time, or earlier with "?". */
	AUTO
}
