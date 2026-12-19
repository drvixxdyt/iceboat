package com.iceboat;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;
import java.util.function.DoubleConsumer;

/** GUI z ustawieniami autopilota. Gra nie jest pauzowana, więc widać efekt na żywo. */
public class IceBoatScreen extends Screen {
	private ButtonWidget toggleButton;

	public IceBoatScreen() {
		super(Text.literal("Ice Boat Autopilot"));
	}

	@Override
	protected void init() {
		IceBoatConfig cfg = IceBoatConfig.get();

		int w = 220;
		int h = 20;
		int step = 22;
		int x = this.width / 2 - w / 2;
		int y = Math.max(30, (this.height - 7 * step) / 2 + 8);

		toggleButton = ButtonWidget.builder(toggleText(), b -> {
			IceBoatClient.setEnabled(this.client, !cfg.enabled);
			b.setMessage(toggleText());
		}).dimensions(x, y, w, h).build();
		addDrawableChild(toggleButton);
		y += step;

		addDrawableChild(new ConfigSlider(x, y, w, h, "Prędkość", " bl/s", 5, 100, 1, 0,
				cfg.speed, v -> cfg.speed = v));
		y += step;
		addDrawableChild(new ConfigSlider(x, y, w, h, "Wyprzedzenie", " bl", 2, 40, 1, 0,
				cfg.lookahead, v -> cfg.lookahead = v));
		y += step;
		addDrawableChild(new ConfigSlider(x, y, w, h, "Czułość skrętu", "", 0.02, 0.4, 0.01, 2,
				cfg.sensitivity, v -> cfg.sensitivity = v));
		y += step;
		addDrawableChild(new ConfigSlider(x, y, w, h, "Zasięg skanu", " bl", 4, 40, 1, 0,
				cfg.maxScan, v -> cfg.maxScan = v));
		y += step;
		addDrawableChild(new ConfigSlider(x, y, w, h, "Przesunięcie od środka", " bl", -8, 8, 0.5, 1,
				cfg.laneOffset, v -> cfg.laneOffset = v));
		y += step;

		addDrawableChild(ButtonWidget.builder(Text.literal("Gotowe"), b -> close())
				.dimensions(x, y, w, h).build());
	}

	private Text toggleText() {
		boolean on = IceBoatConfig.get().enabled;
		return Text.literal("Autopilot: ").append(
				Text.literal(on ? "WŁĄCZONY" : "WYŁĄCZONY").formatted(on ? Formatting.GREEN : Formatting.RED));
	}

	@Override
	public void tick() {
		// Autopilot sam się wyłącza po zejściu z łódki - odśwież napis.
		if (toggleButton != null) {
			toggleButton.setMessage(toggleText());
		}
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		// Lekkie przyciemnienie zamiast rozmycia, żeby widać było tor.
		context.fill(0, 0, this.width, this.height, 0x55000000);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFF);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (IceBoatClient.OPEN_GUI.matchesKey(keyCode, scanCode)) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void removed() {
		IceBoatConfig.save();
	}

	/** Suwak z zakresem min..max, krokiem i etykietą. */
	private static class ConfigSlider extends SliderWidget {
		private final String label;
		private final String unit;
		private final double min;
		private final double max;
		private final double step;
		private final int decimals;
		private final DoubleConsumer setter;

		ConfigSlider(int x, int y, int w, int h, String label, String unit,
					 double min, double max, double step, int decimals,
					 double current, DoubleConsumer setter) {
			super(x, y, w, h, Text.empty(), MathHelper.clamp((current - min) / (max - min), 0.0, 1.0));
			this.label = label;
			this.unit = unit;
			this.min = min;
			this.max = max;
			this.step = step;
			this.decimals = decimals;
			this.setter = setter;
			updateMessage();
		}

		private double real() {
			double v = min + (max - min) * this.value;
			v = Math.round(v / step) * step;
			return MathHelper.clamp(v, min, max);
		}

		@Override
		protected void updateMessage() {
			setMessage(Text.literal(label + ": " + String.format(Locale.ROOT, "%." + decimals + "f", real()) + unit));
		}

		@Override
		protected void applyValue() {
			setter.accept(real());
		}
	}
}
