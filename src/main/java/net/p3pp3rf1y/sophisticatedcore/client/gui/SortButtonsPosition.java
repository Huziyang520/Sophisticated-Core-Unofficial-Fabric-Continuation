package net.p3pp3rf1y.sophisticatedcore.client.gui;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

import java.util.Locale;

public enum SortButtonsPosition implements TranslatableEnum {
	TITLE_LINE_RIGHT,
	BELOW_UPGRADES,
	BELOW_UPGRADE_TABS,
	HIDDEN;

	@Override
	public Component getTranslatedName() {
		return Component.translatable("sophisticatedcore.configuration.sortButtonsPosition." + name().toLowerCase(Locale.ENGLISH));
	}
}
