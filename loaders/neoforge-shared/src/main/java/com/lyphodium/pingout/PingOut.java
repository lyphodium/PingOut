package com.lyphodium.pingout;

import com.lyphodium.pingout.integration.PingOutYaclScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(value = PingOut.MOD_ID, dist = Dist.CLIENT)
public final class PingOut {
	public static final String MOD_ID = "pingout";
	public static final String MOD_NAME = "PingOut";
	public static final String AUTHOR = "lyphodium";
	public static final String TEAM = "Ambar-Bochka Team";
	public static final String GITHUB_URL = "https://github.com/lyphodium";
	public static final String REPO_URL = "https://github.com/lyphodium/PingOut";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

	private static final String YACL_MOD_ID = "yet_another_config_lib_v3";
	private static PingOutConfig config = new PingOutConfig();

	public PingOut(ModContainer container) {
		config = PingOutConfig.load();
		WindowsNotifier.prepareAsync();
		if (PingOutPlatform.isModLoaded(YACL_MOD_ID)) {
			container.registerExtensionPoint(
					IConfigScreenFactory.class,
					(minecraft, parent) -> PingOutYaclScreen.create(parent)
			);
		}
		LOGGER.info("{} initialized by {} ({})", MOD_NAME, AUTHOR, TEAM);
	}

	public static PingOutConfig config() {
		return config;
	}
}
