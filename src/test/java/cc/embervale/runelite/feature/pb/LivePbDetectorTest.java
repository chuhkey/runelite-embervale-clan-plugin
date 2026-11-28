package cc.embervale.runelite.feature.pb;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LivePbDetectorTest
{
	@Test
	public void recognisesNewPbMessages()
	{
		// Real chat formats handled by the Chat Commands plugin.
		assertTrue(LivePbDetector.isNewPbMessage("Fight duration: 1:23.40 (new personal best)"));
		assertTrue(LivePbDetector.isNewPbMessage(
			"Congratulations - your raid is complete! Team size: 3 players Duration: 20:15 (new personal best)"));
		assertTrue(LivePbDetector.isNewPbMessage("Challenge complete: The Wardens. Duration: 1:45.00 (new personal best)"));
		assertTrue(LivePbDetector.isNewPbMessage("Lap duration: 1:02.40 (new personal best)"));
	}

	@Test
	public void ignoresOrdinaryKillMessages()
	{
		assertFalse(LivePbDetector.isNewPbMessage("Fight duration: 1:25.20. Personal best: 1:23.40"));
		assertFalse(LivePbDetector.isNewPbMessage("Your Vorkath kill count is: 512."));
		assertFalse(LivePbDetector.isNewPbMessage(null));
	}

	@Test
	public void changeIsLiveWhenAnnouncedShortlyBefore()
	{
		LivePbDetector detector = new LivePbDetector();
		detector.onMessage("Fight duration: 1:23.40 (new personal best)", 100_000);
		assertTrue(detector.isLive(100_600));
		assertTrue(detector.isLive(100_000 + LivePbDetector.BEFORE_MS));
		assertFalse(detector.isLive(100_000 + LivePbDetector.BEFORE_MS + 1));
	}

	@Test
	public void changeIsLiveWhenAnnouncedJustAfter()
	{
		LivePbDetector detector = new LivePbDetector();
		detector.onMessage("Fight duration: 1:23.40 (new personal best)", 100_000);
		assertTrue(detector.isLive(100_000 - LivePbDetector.AFTER_MS));
		assertFalse(detector.isLive(100_000 - LivePbDetector.AFTER_MS - 1));
	}

	@Test
	public void adventureLogBackfillIsNotLive()
	{
		LivePbDetector detector = new LivePbDetector();
		assertFalse(detector.isLive(100_000));
		detector.onMessage("Your Vorkath kill count is: 512.", 99_000);
		assertFalse(detector.isLive(100_000));
	}

	@Test
	public void resetForgetsMessages()
	{
		LivePbDetector detector = new LivePbDetector();
		detector.onMessage("Fight duration: 1:23.40 (new personal best)", 100_000);
		detector.reset();
		assertFalse(detector.isLive(100_500));
	}
}
