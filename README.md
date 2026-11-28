# Embervale

A RuneLite plugin for members of the Embervale clan (World 575, clan chat "Embervale").

## Features

### Personal bests → clan leaderboard

Sends the personal best times that RuneLite's built-in **Chat Commands** plugin records to the
Embervale clan leaderboard.

- Nothing is sent until you paste your personal **Member token** into the plugin settings. Clan
  members get a token by signing in with Discord at https://admin.embervale.cc → RuneLite.
- Sent: your RuneScape name, account type, and your personal best times (boss name and seconds).
- When: everything once after you log in, then each new personal best shortly after you set it.
- Only normal worlds are sent; leagues, beta and deadman times are skipped.
- To include personal bests set before you installed the plugin, open your POH Adventure Log →
  Counters once.

You can turn the feature off in the plugin settings, and revoke or cycle your token at any time
on the clan site.

## Data and privacy

This plugin sends data to a third-party server (the Embervale clan website), which is not
controlled or verified by the RuneLite developers. It sends only the data listed above, only for
your own account, and only once you have set a token.

## Building

Requires JDK 11.

```bash
./gradlew build
```

To run a RuneLite client with the plugin loaded, run `cc.embervale.runelite.EmbervalePluginTest`
from your IDE.

## Source

This repository is published from the Embervale clan's private monorepo. Issues are welcome;
changes are made upstream and published here.

## License

BSD 2-Clause. See [LICENSE](LICENSE).
