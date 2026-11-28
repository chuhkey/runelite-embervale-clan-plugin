package cc.embervale.runelite.feature.pb;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Tells a personal best that was just set apart from one that was only loaded.
 *
 * <p>Chat Commands writes a PB to config in two situations: when the game announces a new personal
 * best in chat, and when the POH Adventure Log is opened (a backfill of old PBs). Only the first is
 * a real-time record. So a PB change counts as live when a "new personal best" game message arrived
 * shortly before it, or just after it (the two events can arrive in either order).
 */
final class LivePbDetector
{
	/** Kill/raid messages that announce a fresh PB, e.g. "Fight duration: 1:23.40 (new personal best)". */
	private static final Pattern NEW_PB = Pattern.compile("\\(new personal best\\)|new personal best:");

	static final long BEFORE_MS = 15_000;
	static final long AFTER_MS = 3_000;

	private volatile long lastNewPbMessageAt = Long.MIN_VALUE;

	static boolean isNewPbMessage(String message)
	{
		return message != null && NEW_PB.matcher(message.toLowerCase(Locale.ROOT)).find();
	}

	void onMessage(String message, long nowMs)
	{
		if (isNewPbMessage(message))
		{
			lastNewPbMessageAt = nowMs;
		}
	}

	/** Whether a PB written to config at {@code changedAtMs} was announced as new in chat. */
	boolean isLive(long changedAtMs)
	{
		long at = lastNewPbMessageAt;
		return at != Long.MIN_VALUE && at >= changedAtMs - BEFORE_MS && at <= changedAtMs + AFTER_MS;
	}

	void reset()
	{
		lastNewPbMessageAt = Long.MIN_VALUE;
	}
}
