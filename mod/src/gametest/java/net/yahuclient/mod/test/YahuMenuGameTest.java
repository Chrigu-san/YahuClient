package net.yahuclient.mod.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Only the Yahu menu, quick to run while working on it: -PyahuTest=menu. */
public class YahuMenuGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!System.getProperty("yahu.test", "all").equals("menu")) {
			return;
		}
	}
}
