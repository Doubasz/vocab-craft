package com.ferhat.vocabcraft.client.hud;

import com.ferhat.vocabcraft.net.ChallengeCancelPayload;
import com.ferhat.vocabcraft.net.ChallengeResultPayload;
import com.ferhat.vocabcraft.net.ChallengeStartPayload;

/**
 * What the quiz panel shows on this client. Only touched on the client thread.
 * The countdown is visual only: the server decides when time is up.
 */
public final class ClientChallengeState {
	/** How long the result stays on screen. */
	private static final int RESULT_TICKS = 60;
	/** Hide the panel if the server result never arrives (e.g. server without the cancel packet). */
	private static final int MISSING_RESULT_TICKS = 60;

	private static ChallengeStartPayload challenge;
	private static ChallengeResultPayload result;
	private static ChallengeCancelPayload cancelled;
	private static String hint;
	private static int remainingTicks;
	private static int resultTicks;

	private ClientChallengeState() {
	}

	public static void start(ChallengeStartPayload payload) {
		challenge = payload;
		result = null;
		cancelled = null;
		hint = null;
		remainingTicks = payload.timeLimitTicks();
	}

	public static void resolve(ChallengeResultPayload payload) {
		if (challenge == null) {
			return;
		}
		result = payload;
		resultTicks = RESULT_TICKS;
	}

	/** Skipped or cancelled by death: show the answer briefly, with no result. */
	public static void cancel(ChallengeCancelPayload payload) {
		if (challenge == null || result != null) {
			return;
		}
		cancelled = payload;
		resultTicks = RESULT_TICKS;
	}

	public static void showHint(String text) {
		if (challenge != null && !isResolved()) {
			hint = text;
		}
	}

	public static void clear() {
		challenge = null;
		result = null;
		cancelled = null;
		hint = null;
	}

	/** The hint for the current challenge, or null. */
	public static String hint() {
		return hint;
	}

	/** Called every client tick while the game is not paused. */
	public static void tick() {
		if (challenge == null) {
			return;
		}
		if (isResolved()) {
			if (--resultTicks <= 0) {
				clear();
			}
		} else if (--remainingTicks < -MISSING_RESULT_TICKS) {
			clear();
		}
	}

	public static ChallengeStartPayload challenge() {
		return challenge;
	}

	public static ChallengeResultPayload result() {
		return result;
	}

	public static ChallengeCancelPayload cancelled() {
		return cancelled;
	}

	/** True once the challenge ended, with a result or cancelled. */
	public static boolean isResolved() {
		return result != null || cancelled != null;
	}

	public static int remainingTicks() {
		return Math.max(0, remainingTicks);
	}
}
