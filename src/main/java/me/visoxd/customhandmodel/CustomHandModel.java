package me.visoxd.customhandmodel;

import me.visoxd.customhandmodel.config.ConfigManager;
import me.visoxd.customhandmodel.gui.HandModelConfigScreen;
import me.visoxd.customhandmodel.updater.AutoUpdater;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CustomHandModel implements ClientModInitializer {
    public static final String MOD_ID = "customhandmodel";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        ConfigManager.load();

        // Register dedicated KeyMapping to open configuration screen
        net.minecraft.client.KeyMapping openMenuKey = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
                new net.minecraft.client.KeyMapping(
                        "key.customhandmodel.open_menu",
                        com.mojang.blaze3d.platform.InputConstants.KEY_H,
                        net.minecraft.client.KeyMapping.Category.MISC
                )
        );

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.consumeClick()) {
                client.gui.setScreen(HandModelConfigScreen.create(null));
            }
        });

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> AutoUpdater.checkInBackground());

        LOGGER.info("Custom Hand Model initialized with menu keybind (default: H)!");
    }
}
