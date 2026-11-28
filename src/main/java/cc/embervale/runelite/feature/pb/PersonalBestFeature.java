package cc.embervale.runelite.feature.pb;

import cc.embervale.runelite.EmbervaleConfig;
import cc.embervale.runelite.feature.ClanFeature;
import cc.embervale.runelite.feature.pb.PersonalBestSubmitter.Source;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.util.Text;

/**
 * Reads the personal bests that the core Chat Commands plugin stores in config group
 * {@code personalbest} (one key per lowercase boss name, value in seconds, per RS profile) and
 * sends them to the clan API: everything once after login (as "sync"), then each change as it
 * happens. A change is sent as "live" when the game had just announced a new personal best, and as
 * "sync" otherwise (for example when the Adventure Log backfills old PBs).
 *
 * <p>Only STANDARD worlds are sent, so league, beta and deadman times stay off the leaderboard.
 */
@Slf4j
@Singleton
public class PersonalBestFeature implements ClanFeature
{
	static final String PB_GROUP = "personalbest";

	/**
	 * One raid writes several keys and the Adventure Log writes dozens; send them together. Also
	 * longer than {@link LivePbDetector#AFTER_MS}, so a chat message that lands just after the config
	 * write is still seen before the batch is classified.
	 */
	private static final long BATCH_DELAY_MS = 3_500;

	private final Client client;
	private final ConfigManager configManager;
	private final ScheduledExecutorService executor;
	private final PersonalBestSubmitter submitter;
	private final LivePbDetector liveDetector = new LivePbDetector();

	/** Set on login; the full read runs on a later tick once the RS profile is known. */
	private boolean syncPending;

	/** Who is logged in, captured on the client thread for use by batched sends. */
	private volatile String player;
	private volatile String profile;
	private volatile RuneScapeProfileType accountType;

	/** Changed PBs waiting to be sent: boss key → time, and when each was written. */
	private final Map<String, Double> pending = new HashMap<>();
	private final Map<String, Long> pendingChangedAt = new HashMap<>();
	private ScheduledFuture<?> flush;

	@Inject
	PersonalBestFeature(Client client, ConfigManager configManager, ScheduledExecutorService executor,
		PersonalBestSubmitter submitter)
	{
		this.client = client;
		this.configManager = configManager;
		this.executor = executor;
		this.submitter = submitter;
	}

	@Override
	public boolean isEnabled(EmbervaleConfig config)
	{
		return config.personalBests();
	}

	@Override
	public void startUp()
	{
		syncPending = client.getGameState() == GameState.LOGGED_IN;
	}

	@Override
	public void shutDown()
	{
		syncPending = false;
		synchronized (pending)
		{
			pending.clear();
			pendingChangedAt.clear();
			if (flush != null)
			{
				flush.cancel(false);
				flush = null;
			}
		}
		liveDetector.reset();
		player = null;
		profile = null;
		accountType = null;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			syncPending = true;
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			player = null;
			profile = null;
			accountType = null;
			liveDetector.reset();
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		ChatMessageType type = event.getType();
		if (type == ChatMessageType.GAMEMESSAGE || type == ChatMessageType.SPAM
			|| type == ChatMessageType.FRIENDSCHATNOTIFICATION)
		{
			liveDetector.onMessage(Text.removeTags(event.getMessage()), System.currentTimeMillis());
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (!syncPending)
		{
			return;
		}

		Player local = client.getLocalPlayer();
		String rsProfile = configManager.getRSProfileKey();
		if (local == null || local.getName() == null || rsProfile == null)
		{
			return;
		}

		syncPending = false;
		player = local.getName().replace(' ', ' ');
		profile = rsProfile;
		accountType = RuneScapeProfileType.getCurrent(client);

		Map<String, Double> pbs = readAll(rsProfile);
		log.info("Embervale: {} personal bests for {} ({})", pbs.size(), player, accountType);

		if (!shouldSend())
		{
			return;
		}
		submitter.submit(player, accountType.name(), pbs, Source.SYNC);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (EmbervaleConfig.GROUP.equals(event.getGroup())
			&& ("apiToken".equals(event.getKey()) || "apiBaseUrl".equals(event.getKey())))
		{
			// New token or URL: send everything again on the next tick.
			syncPending = client.getGameState() == GameState.LOGGED_IN;
			return;
		}

		if (!PB_GROUP.equals(event.getGroup()) || event.getNewValue() == null)
		{
			return;
		}

		String current = profile;
		if (current == null || !current.equals(event.getProfile()))
		{
			return;
		}

		double seconds;
		try
		{
			seconds = Double.parseDouble(event.getNewValue());
		}
		catch (NumberFormatException e)
		{
			return;
		}
		if (seconds <= 0)
		{
			return;
		}

		log.info("Embervale: personal best updated: {} = {}s", event.getKey(), seconds);
		if (!shouldSend())
		{
			return;
		}

		synchronized (pending)
		{
			pending.merge(event.getKey(), seconds, Math::min);
			pendingChangedAt.put(event.getKey(), System.currentTimeMillis());
			if (flush != null)
			{
				flush.cancel(false);
			}
			flush = executor.schedule(this::flushPending, BATCH_DELAY_MS, TimeUnit.MILLISECONDS);
		}
	}

	/** Sends waiting changes, split into live PBs and backfilled ones. */
	private void flushPending()
	{
		Map<String, Double> live = new HashMap<>();
		Map<String, Double> sync = new HashMap<>();
		synchronized (pending)
		{
			pending.forEach((boss, seconds) ->
			{
				Long changedAt = pendingChangedAt.get(boss);
				boolean isLive = changedAt != null && liveDetector.isLive(changedAt);
				(isLive ? live : sync).put(boss, seconds);
			});
			pending.clear();
			pendingChangedAt.clear();
			flush = null;
		}

		String name = player;
		RuneScapeProfileType type = accountType;
		if (name == null || type == null)
		{
			return;
		}
		if (!live.isEmpty())
		{
			submitter.submit(name, type.name(), live, Source.LIVE);
		}
		if (!sync.isEmpty())
		{
			submitter.submit(name, type.name(), sync, Source.SYNC);
		}
	}

	private boolean shouldSend()
	{
		return accountType == RuneScapeProfileType.STANDARD && submitter.isConfigured();
	}

	/** Every PB stored for the given RS profile, keyed by lowercase boss name. */
	Map<String, Double> readAll(String rsProfile)
	{
		List<String> keys = configManager.getRSProfileConfigurationKeys(PB_GROUP, rsProfile, "");
		if (keys == null || keys.isEmpty())
		{
			return Collections.emptyMap();
		}

		Map<String, Double> out = new TreeMap<>();
		for (String boss : keys)
		{
			Double seconds = configManager.getConfiguration(PB_GROUP, rsProfile, boss, Double.class);
			if (seconds != null && seconds > 0)
			{
				out.put(boss, seconds);
			}
		}
		return out;
	}
}
