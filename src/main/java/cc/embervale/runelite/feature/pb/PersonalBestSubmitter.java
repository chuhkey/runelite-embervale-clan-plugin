package cc.embervale.runelite.feature.pb;

import cc.embervale.runelite.EmbervaleConfig;
import com.google.gson.Gson;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** Sends personal bests to the clan API ({@code POST /api/pbs/ingest}). Never blocks the caller. */
@Slf4j
@Singleton
public class PersonalBestSubmitter
{
	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

	private final OkHttpClient okHttpClient;
	private final Gson gson;
	private final EmbervaleConfig config;

	@Inject
	PersonalBestSubmitter(OkHttpClient okHttpClient, Gson gson, EmbervaleConfig config)
	{
		this.okHttpClient = okHttpClient;
		this.gson = gson;
		this.config = config;
	}

	/** Whether a member token is set. Nothing is sent without one. */
	boolean isConfigured()
	{
		return !config.apiToken().trim().isEmpty() && ingestUrl() != null;
	}

	/** How the PBs in a submission were found. Sent to the server as "live" or "sync". */
	enum Source
	{
		/** Seen being set just now; the server dates the record. */
		LIVE("live"),
		/** Login sync or Adventure Log backfill; when they were set is unknown. */
		SYNC("sync");

		final String wire;

		Source(String wire)
		{
			this.wire = wire;
		}
	}

	void submit(String player, String accountType, Map<String, Double> pbs, Source source)
	{
		if (pbs.isEmpty() || !isConfigured())
		{
			return;
		}

		HttpUrl url = ingestUrl();
		List<Entry> entries = new ArrayList<>(pbs.size());
		pbs.forEach((boss, seconds) -> entries.add(new Entry(boss, seconds)));
		// clientTime is informational only (UTC); the server uses its own clock for PB dates.
		String body = gson.toJson(new Payload(player, accountType, source.wire, entries, Instant.now().toString()));

		Request request = new Request.Builder()
			.url(url)
			.header("Authorization", "Bearer " + config.apiToken().trim())
			.post(RequestBody.create(JSON, body))
			.build();

		okHttpClient.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				log.warn("Embervale: could not send {} personal bests: {}", entries.size(), e.getMessage());
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (Response r = response)
				{
					String text = r.body() != null ? r.body().string() : "";
					if (text.length() > 300)
					{
						text = text.substring(0, 300) + "…";
					}
					if (r.isSuccessful())
					{
						log.info("Embervale: sent {} {} personal bests: {}", entries.size(), source.wire, text);
					}
					else
					{
						log.warn("Embervale: personal best upload rejected ({}): {}", r.code(), text);
					}
				}
				catch (IOException e)
				{
					log.warn("Embervale: error reading personal best response", e);
				}
			}
		});
	}

	private HttpUrl ingestUrl()
	{
		HttpUrl base = HttpUrl.parse(config.apiBaseUrl().trim());
		if (base == null)
		{
			return null;
		}
		return base.newBuilder().addPathSegments("api/pbs/ingest").build();
	}

	@AllArgsConstructor
	private static final class Payload
	{
		final String player;
		final String accountType;
		final String source;
		final List<Entry> pbs;
		final String clientTime;
	}

	@AllArgsConstructor
	private static final class Entry
	{
		final String boss;
		final double seconds;
	}
}
