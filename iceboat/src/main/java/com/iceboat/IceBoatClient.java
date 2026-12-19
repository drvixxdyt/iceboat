package com.iceboat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class IceBoatClient implements ClientModInitializer {
	/** Domyślnie klawisz "=" - otwiera GUI z ustawieniami. */
	public static KeyBinding OPEN_GUI;
	/** Szybkie włączanie/wyłączanie autopilota (domyślnie nieprzypisany). */
	public static KeyBinding TOGGLE;

	@Override
	public void onInitializeClient() {
		IceBoatConfig.load();

		OPEN_GUI = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.iceboat.open_gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_EQUAL, "category.iceboat"));
		TOGGLE = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.iceboat.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.iceboat"));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN_GUI.wasPressed()) {
				if (client.currentScreen == null) {
					client.setScreen(new IceBoatScreen());
				}
			}
			while (TOGGLE.wasPressed()) {
				setEnabled(client, !IceBoatConfig.get().enabled);
			}
			AutoPilot.tick(client);
		});
	}

	public static void setEnabled(MinecraftClient client, boolean on) {
		IceBoatConfig cfg = IceBoatConfig.get();
		if (on && !AutoPilot.isRidingBoat(client)) {
			cfg.enabled = false;
			if (client.player != null) {
				client.player.sendMessage(Text.literal("§cNajpierw wsiądź do łódki"), true);
			}
			return;
		}
		cfg.enabled = on;
		if (client.player != null) {
			client.player.sendMessage(Text.literal(on ? "§aAutopilot: WŁĄCZONY" : "§cAutopilot: WYŁĄCZONY"), true);
		}
	}
}
