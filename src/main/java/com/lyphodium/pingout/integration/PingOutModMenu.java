package com.lyphodium.pingout.integration;

import com.lyphodium.pingout.PingOutPlatform;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public final class PingOutModMenu implements ModMenuApi {
	private static final String YACL_MOD_ID = "yet_another_config_lib_v3";

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		if (!PingOutPlatform.isModLoaded(YACL_MOD_ID)) {
			return null;
		}
		return parent -> PingOutYaclScreen.create(parent);
	}
}
