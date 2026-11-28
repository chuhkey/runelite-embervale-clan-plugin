package cc.embervale.runelite.feature;

import cc.embervale.runelite.EmbervaleConfig;

/**
 * One clan feature inside the Embervale plugin (personal bests, coffer, broadcasts, parties...).
 *
 * <p>Features are created by Guice, so they can {@code @Inject} anything a plugin can. While a
 * feature is enabled it is registered on the RuneLite event bus, so its {@code @Subscribe}
 * methods receive events exactly as a plugin's would.
 */
public interface ClanFeature
{
	/** Whether this feature should be running for the current config. */
	boolean isEnabled(EmbervaleConfig config);

	default void startUp()
	{
	}

	default void shutDown()
	{
	}
}
