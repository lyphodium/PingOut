package com.lyphodium.pingout;

import com.lyphodium.pingout.integration.PingOutYaclScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(PingOut.MOD_ID)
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

	public PingOut() {
		if (FMLEnvironment.dist != Dist.CLIENT) {
			return;
		}
		config = PingOutConfig.load();
		WindowsNotifier.prepareAsync();
		if (PingOutPlatform.isModLoaded(YACL_MOD_ID)) {
			ModLoadingContext.get().registerExtensionPoint(
					ConfigScreenHandler.ConfigScreenFactory.class,
					() -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> PingOutYaclScreen.create(parent))
			);
		}
		LOGGER.info("{} initialized by {} ({})", MOD_NAME, AUTHOR, TEAM);
	}

	public static PingOutConfig config() {
		return config;
	}
}
