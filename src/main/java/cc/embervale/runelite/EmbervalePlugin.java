package cc.embervale.runelite;

import cc.embervale.runelite.feature.ClanFeature;
import cc.embervale.runelite.feature.pb.PersonalBestFeature;
import com.google.inject.Provides;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@Slf4j
@PluginDescriptor(
	name = "Embervale",
	description = "Embervale clan tools",
	tags = {"clan", "embervale", "pb", "personal best", "party"}
)
public class EmbervalePlugin extends Plugin
{
	@Inject
	private EmbervaleConfig config;

	@Inject
	private EventBus eventBus;

	@Inject
	private PersonalBestFeature personalBestFeature;

	/** Features that are currently running, in start order. */
	private final Set<ClanFeature> running = new LinkedHashSet<>();

	private List<ClanFeature> features()
	{
		// Add new features here.
		return List.of(personalBestFeature);
	}

	@Override
	protected void startUp()
	{
		syncFeatures();
	}

	@Override
	protected void shutDown()
	{
		for (ClanFeature feature : List.copyOf(running))
		{
			stop(feature);
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (EmbervaleConfig.GROUP.equals(event.getGroup()))
		{
			syncFeatures();
		}
	}

	/** Starts features that were just enabled and stops ones that were just disabled. */
	private void syncFeatures()
	{
		for (ClanFeature feature : features())
		{
			boolean wanted = feature.isEnabled(config);
			boolean active = running.contains(feature);
			if (wanted && !active)
			{
				start(feature);
			}
			else if (!wanted && active)
			{
				stop(feature);
			}
		}
	}

	private void start(ClanFeature feature)
	{
		log.debug("Starting {}", feature.getClass().getSimpleName());
		eventBus.register(feature);
		feature.startUp();
		running.add(feature);
	}

	private void stop(ClanFeature feature)
	{
		log.debug("Stopping {}", feature.getClass().getSimpleName());
		running.remove(feature);
		eventBus.unregister(feature);
		feature.shutDown();
	}

	@Provides
	EmbervaleConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(EmbervaleConfig.class);
	}
}
