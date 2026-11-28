package cc.embervale.runelite;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/**
 * Runs a RuneLite client with this plugin loaded, as in runelite/example-plugin. Run this class's
 * main method from an IDE. (In the Embervale monorepo, `./gradlew :dev-client:run` does the same.)
 */
public class EmbervalePluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(EmbervalePlugin.class);
		RuneLite.main(args);
	}
}
