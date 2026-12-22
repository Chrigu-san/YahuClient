package net.yahuclient.mod.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Only the lyrics in the sky, quick to run while working on it: -PyahuTest=lyrics. */
public class YahuLyricsGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!System.getProperty("yahu.test", "all").equals("lyrics")) {
			return;
		}
	}
}
