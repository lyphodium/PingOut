package com.lyphodium.pingout.integration;

import com.lyphodium.pingout.PingOut;
import com.lyphodium.pingout.PingOutConfig;
import com.lyphodium.pingout.PingOutConfig.SoundPreset;
import com.lyphodium.pingout.PingOutController;
import com.lyphodium.pingout.PingOutLang;
import com.lyphodium.pingout.PingOutSound;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionEventListener;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.ColorControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.util.Locale;

/**
 * Clean two-tab YACL settings screen with real-capture previews, sound picker,
 * custom audio folder support, mention highlighting, and instant/delayed test buttons.
 */
public final class PingOutYaclScreen {
	private PingOutYaclScreen() {
	}

	private static OptionDescription previewDesc(String tooltipKey, String previewName) {
		return OptionDescription.createBuilder()
				.text(PingOutLang.text(tooltipKey))
				.webpImage(ResourceLocation.fromNamespaceAndPath(PingOut.MOD_ID, "textures/gui/previews/" + previewName + ".webp"))
				.build();
	}

	private static OptionDescription textDesc(String tooltipKey) {
		return OptionDescription.createBuilder()
				.text(PingOutLang.text(tooltipKey))
				.build();
	}

	public static Screen create(Screen parent) {
		PingOutConfig cfg = PingOut.config();

		// Tab 1: General
		Option<Boolean> unfocusedOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.only_when_unfocused"))
				.description(previewDesc("option.pingout.only_when_unfocused.tooltip", "only_when_unfocused"))
				.binding(true, () -> cfg.onlyWhenUnfocused, val -> cfg.onlyWhenUnfocused = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<Boolean> flashOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.flash_taskbar"))
				.description(textDesc("option.pingout.flash_taskbar.tooltip"))
				.binding(true, () -> cfg.flashTaskbar, val -> cfg.flashTaskbar = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<Integer> cooldownOpt = Option.<Integer>createBuilder()
				.name(PingOutLang.text("option.pingout.cooldown_seconds"))
				.description(textDesc("option.pingout.cooldown_seconds.tooltip"))
				.binding(5, () -> cfg.cooldownSeconds, val -> cfg.cooldownSeconds = val)
				.available(cfg.enabled)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt)
						.range(0, 30)
						.step(1)
						.formatValue(v -> v == 0
								? PingOutLang.text("option.pingout.cooldown_off")
								: PingOutLang.text("option.pingout.cooldown_value", v)))
				.build();

		Option<Boolean> mentionsOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.notify_mentions"))
				.description(previewDesc("option.pingout.notify_mentions.tooltip", "notify_mentions"))
				.binding(true, () -> cfg.notifyMentions, val -> cfg.notifyMentions = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<Boolean> dmOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.notify_direct_messages"))
				.description(previewDesc("option.pingout.notify_direct_messages.tooltip", "notify_direct_messages"))
				.binding(true, () -> cfg.notifyDirectMessages, val -> cfg.notifyDirectMessages = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<Boolean> damageOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.notify_damage"))
				.description(previewDesc("option.pingout.notify_damage.tooltip", "notify_damage"))
				.binding(true, () -> cfg.notifyDamage, val -> cfg.notifyDamage = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<Boolean> disconnectOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.notify_disconnect"))
				.description(previewDesc("option.pingout.notify_disconnect.tooltip", "notify_disconnect"))
				.binding(true, () -> cfg.notifyDisconnect, val -> cfg.notifyDisconnect = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<Boolean> previewOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.include_message_preview"))
				.description(previewDesc("option.pingout.include_message_preview.tooltip", "include_message_preview"))
				.binding(true, () -> cfg.includeMessagePreview, val -> cfg.includeMessagePreview = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<Boolean> selfOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.trigger_on_self"))
				.description(textDesc("option.pingout.trigger_on_self.tooltip"))
				.binding(false, () -> cfg.triggerOnSelf, val -> cfg.triggerOnSelf = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		// Tab 2: Sound & Chat
		Option<String> customFileOpt = Option.<String>createBuilder()
				.name(PingOutLang.text("option.pingout.custom_sound_file"))
				.description(textDesc("option.pingout.custom_sound_file.tooltip"))
				.binding("", () -> cfg.customSoundFile, val -> cfg.customSoundFile = val)
				.available(cfg.enabled && cfg.soundPreset == SoundPreset.CUSTOM)
				.controller(StringControllerBuilder::create)
				.build();

		Option<Integer> volumeOpt = Option.<Integer>createBuilder()
				.name(PingOutLang.text("option.pingout.sound_volume"))
				.description(textDesc("option.pingout.sound_volume.tooltip"))
				.binding(80, () -> cfg.soundVolume, val -> cfg.soundVolume = val)
				.available(cfg.enabled && cfg.soundPreset != SoundPreset.NONE && cfg.soundPreset != SoundPreset.WINDOWS_DEFAULT)
				.controller(opt -> IntegerSliderControllerBuilder.create(opt)
						.range(10, 100)
						.step(5)
						.formatValue(v -> PingOutLang.text("option.pingout.volume_value", v)))
				.build();

		Option<Boolean> inGameSoundOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.in_game_sound"))
				.description(textDesc("option.pingout.in_game_sound.tooltip"))
				.binding(true, () -> cfg.inGameSound, val -> cfg.inGameSound = val)
				.available(cfg.enabled && cfg.soundPreset != SoundPreset.NONE)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<SoundPreset> soundPresetOpt = Option.<SoundPreset>createBuilder()
				.name(PingOutLang.text("option.pingout.sound_preset"))
				.description(textDesc("option.pingout.sound_preset.tooltip"))
				.binding(SoundPreset.NOTE_PLING, () -> cfg.soundPreset, val -> cfg.soundPreset = val)
				.available(cfg.enabled)
				.controller(opt -> EnumControllerBuilder.create(opt)
						.enumClass(SoundPreset.class)
						.formatValue(p -> PingOutLang.text("option.pingout.sound." + p.name().toLowerCase(Locale.ROOT))))
				.build();

		Option<Color> highlightColorOpt = Option.<Color>createBuilder()
				.name(PingOutLang.text("option.pingout.highlight_color"))
				.description(previewDesc("option.pingout.highlight_color.tooltip", "highlight_mentions"))
				.binding(
						new Color(PingOutConfig.DEFAULT_HIGHLIGHT_COLOR),
						() -> new Color(cfg.highlightColor & 0x00FFFFFF),
						val -> cfg.highlightColor = val.getRGB() & 0x00FFFFFF
				)
				.available(cfg.enabled && cfg.highlightMentions)
				.controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(false))
				.build();

		Option<Boolean> highlightOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.highlight_mentions"))
				.description(previewDesc("option.pingout.highlight_mentions.tooltip", "highlight_mentions"))
				.binding(true, () -> cfg.highlightMentions, val -> cfg.highlightMentions = val)
				.available(cfg.enabled)
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		Option<String> keywordsOpt = Option.<String>createBuilder()
				.name(PingOutLang.text("option.pingout.custom_keywords"))
				.description(textDesc("option.pingout.custom_keywords.tooltip"))
				.binding("", () -> cfg.customKeywords, val -> cfg.customKeywords = val)
				.available(cfg.enabled && (cfg.notifyMentions || cfg.highlightMentions))
				.controller(StringControllerBuilder::create)
				.build();

		Option<Boolean> enabledOpt = Option.<Boolean>createBuilder()
				.name(PingOutLang.text("option.pingout.enabled"))
				.description(previewDesc("option.pingout.enabled.tooltip", "enabled"))
				.binding(true, () -> cfg.enabled, val -> cfg.enabled = val)
				.addListener((opt, event) -> {
					if (event == OptionEventListener.Event.INITIAL || event == OptionEventListener.Event.STATE_CHANGE) {
						boolean active = opt.pendingValue();
						unfocusedOpt.setAvailable(active);
						flashOpt.setAvailable(active);
						cooldownOpt.setAvailable(active);
						mentionsOpt.setAvailable(active);
						dmOpt.setAvailable(active);
						damageOpt.setAvailable(active);
						disconnectOpt.setAvailable(active);
						previewOpt.setAvailable(active);
						selfOpt.setAvailable(active);
						soundPresetOpt.setAvailable(active);
						SoundPreset p = soundPresetOpt.pendingValue();
						customFileOpt.setAvailable(active && p == SoundPreset.CUSTOM);
						volumeOpt.setAvailable(active && p != SoundPreset.NONE && p != SoundPreset.WINDOWS_DEFAULT);
						inGameSoundOpt.setAvailable(active && p != SoundPreset.NONE);
						highlightOpt.setAvailable(active);
						highlightColorOpt.setAvailable(active && highlightOpt.pendingValue());
						keywordsOpt.setAvailable(active && (mentionsOpt.pendingValue() || highlightOpt.pendingValue()));
					}
				})
				.controller(opt -> BooleanControllerBuilder.create(opt).coloured(true).onOffFormatter())
				.build();

		mentionsOpt.addEventListener((opt, event) -> {
			if (event == OptionEventListener.Event.INITIAL || event == OptionEventListener.Event.STATE_CHANGE) {
				keywordsOpt.setAvailable(enabledOpt.pendingValue() && (opt.pendingValue() || highlightOpt.pendingValue()));
			}
		});
		highlightOpt.addEventListener((opt, event) -> {
			if (event == OptionEventListener.Event.INITIAL || event == OptionEventListener.Event.STATE_CHANGE) {
				highlightColorOpt.setAvailable(enabledOpt.pendingValue() && opt.pendingValue());
				keywordsOpt.setAvailable(enabledOpt.pendingValue() && (mentionsOpt.pendingValue() || opt.pendingValue()));
			}
		});
		soundPresetOpt.addEventListener((opt, event) -> {
			if (event == OptionEventListener.Event.INITIAL || event == OptionEventListener.Event.STATE_CHANGE) {
				boolean active = enabledOpt.pendingValue();
				SoundPreset p = opt.pendingValue();
				customFileOpt.setAvailable(active && p == SoundPreset.CUSTOM);
				volumeOpt.setAvailable(active && p != SoundPreset.NONE && p != SoundPreset.WINDOWS_DEFAULT);
				inGameSoundOpt.setAvailable(active && p != SoundPreset.NONE);
			}
		});

		ButtonOption testBtn = ButtonOption.createBuilder()
				.name(PingOutLang.text("option.pingout.test_notification"))
				.text(PingOutLang.text("option.pingout.test_notification.button"))
				.description(textDesc("option.pingout.test_notification.tooltip"))
				.action((screen, opt) -> {
					screen.finishOrSave();
					PingOutController.sendTestNotification();
				})
				.build();

		ButtonOption testDelayedBtn = ButtonOption.createBuilder()
				.name(PingOutLang.text("option.pingout.test_delayed"))
				.text(PingOutLang.text("option.pingout.test_delayed.button"))
				.description(textDesc("option.pingout.test_delayed.tooltip"))
				.action((screen, opt) -> {
					screen.finishOrSave();
					PingOutController.scheduleDelayedTest("mention", 3);
				})
				.build();

		ButtonOption previewSoundBtn = ButtonOption.createBuilder()
				.name(PingOutLang.text("option.pingout.preview_sound"))
				.text(PingOutLang.text("option.pingout.preview_sound.button"))
				.description(textDesc("option.pingout.preview_sound.tooltip"))
				.action((screen, opt) -> {
					PingOutConfig temp = new PingOutConfig();
					temp.soundPreset = soundPresetOpt.pendingValue();
					temp.soundVolume = volumeOpt.pendingValue();
					temp.customSoundFile = customFileOpt.pendingValue();
					PingOutSound.preview(temp);
				})
				.build();

		ButtonOption openSoundsBtn = ButtonOption.createBuilder()
				.name(PingOutLang.text("option.pingout.open_sounds_folder"))
				.text(PingOutLang.text("option.pingout.open_sounds_folder.button"))
				.description(textDesc("option.pingout.open_sounds_folder.tooltip"))
				.action((screen, opt) -> PingOutSound.openSoundsFolder())
				.build();

		return YetAnotherConfigLib.createBuilder()
				.title(PingOutLang.text("screen.pingout.title"))
				.category(ConfigCategory.createBuilder()
						.name(PingOutLang.text("screen.pingout.category.general"))
						.group(OptionGroup.createBuilder()
								.name(PingOutLang.text("section.pingout.general"))
								.option(enabledOpt)
								.option(unfocusedOpt)
								.option(flashOpt)
								.option(cooldownOpt)
								.option(testBtn)
								.option(testDelayedBtn)
								.build())
						.group(OptionGroup.createBuilder()
								.name(PingOutLang.text("section.pingout.events"))
								.option(mentionsOpt)
								.option(dmOpt)
								.option(damageOpt)
								.option(disconnectOpt)
								.build())
						.group(OptionGroup.createBuilder()
								.name(PingOutLang.text("section.pingout.filters"))
								.option(previewOpt)
								.option(selfOpt)
								.build())
						.build())
				.category(ConfigCategory.createBuilder()
						.name(PingOutLang.text("screen.pingout.category.sound_chat"))
						.group(OptionGroup.createBuilder()
								.name(PingOutLang.text("section.pingout.sound"))
								.option(soundPresetOpt)
								.option(inGameSoundOpt)
								.option(volumeOpt)
								.option(customFileOpt)
								.option(previewSoundBtn)
								.option(openSoundsBtn)
								.build())
						.group(OptionGroup.createBuilder()
								.name(PingOutLang.text("section.pingout.chat"))
								.option(highlightOpt)
								.option(highlightColorOpt)
								.option(keywordsOpt)
								.build())
						.build())
				.save(cfg::save)
				.build()
				.generateScreen(parent);
	}
}
