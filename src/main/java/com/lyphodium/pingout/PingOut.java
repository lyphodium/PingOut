package com.lyphodium.pingout;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PingOut implements ClientModInitializer {
	public static final String MOD_ID = "pingout";
	public static final String MOD_NAME = "PingOut";
	public static final String AUTHOR = "lyphodium";
	public static final String TEAM = "Ambar-Bochka Team";
	public static final String GITHUB_URL = "https://github.com/lyphodium";
	public static final String REPO_URL = "https://github.com/lyphodium/PingOut";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

	private static PingOutConfig config = new PingOutConfig();

	@Override
	public void onInitializeClient() {
		config = PingOutConfig.load();
		WindowsNotifier.prepareAsync();
		LOGGER.info("{} initialized by {} ({})", MOD_NAME, AUTHOR, TEAM);
	}

	public static PingOutConfig config() {
		return config;
	}
}
