package cc.embervale.runelite;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(EmbervaleConfig.GROUP)
public interface EmbervaleConfig extends Config
{
	String GROUP = "embervale";

	@ConfigSection(
		name = "Clan site",
		description = "Connection to the Embervale website",
		position = 0
	)
	String SITE_SECTION = "site";

	@ConfigSection(
		name = "Features",
		description = "Turn individual clan features on or off",
		position = 1
	)
	String FEATURES_SECTION = "features";

	@ConfigItem(
		keyName = "apiBaseUrl",
		name = "Site URL",
		description = "Base URL of the Embervale clan API. For local testing: http://localhost:8091",
		section = SITE_SECTION,
		position = 0
	)
	default String apiBaseUrl()
	{
		return "https://admin.embervale.cc";
	}

	@ConfigItem(
		keyName = "apiToken",
		name = "Member token",
		description = "Your personal token from admin.embervale.cc → RuneLite. Nothing is sent until this is set.",
		warning = "With a token set, this plugin sends your RuneScape name and personal best times to the "
			+ "Embervale clan website, which is not controlled or verified by the RuneLite developers. Continue?",
		secret = true,
		section = SITE_SECTION,
		position = 1
	)
	default String apiToken()
	{
		return "";
	}

	@ConfigItem(
		keyName = "personalBests",
		name = "Personal bests",
		description = "Send the personal bests recorded by the Chat Commands plugin to the clan leaderboard (normal worlds only)",
		section = FEATURES_SECTION,
		position = 0
	)
	default boolean personalBests()
	{
		return true;
	}
}
