package com.iceboat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Ustawienia moda, zapisywane w config/iceboat.json */
public class IceBoatConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("iceboat.json");
	private static IceBoatConfig instance = new IceBoatConfig();

	/** Tylko w trakcie gry - nie jest zapisywane. Wyłącza się po wyjściu z łódki. */
	public transient boolean enabled = false;

	/** Docelowa prędkość w blokach na sekundę. */
	public double speed = 60;
	/** Bazowy dystans wyprzedzenia (bloki). Dochodzi do tego 10% prędkości. */
	public double lookahead = 8;
	/** Jak mocno autopilot skręca (stopnie/tick na stopień błędu). */
	public double sensitivity = 0.12;
	/** Jak daleko na boki szukać krawędzi lodu (bloki). */
	public double maxScan = 16;
	/** Przesunięcie od środka lodu: minus = w lewo, plus = w prawo (bloki). */
	public double laneOffset = 0;

	public static IceBoatConfig get() {
		return instance;
	}

	public static void load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE)) {
				IceBoatConfig loaded = GSON.fromJson(reader, IceBoatConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (Exception e) {
				System.err.println("[iceboat] Nie udało się wczytać configu: " + e);
			}
		}
		instance.clamp();
		save();
	}

	public static void save() {
		instance.clamp();
		try (Writer writer = Files.newBufferedWriter(FILE)) {
			GSON.toJson(instance, writer);
		} catch (IOException e) {
			System.err.println("[iceboat] Nie udało się zapisać configu: " + e);
		}
	}

	private void clamp() {
		speed = MathHelper.clamp(speed, 5, 100);
		lookahead = MathHelper.clamp(lookahead, 2, 40);
		sensitivity = MathHelper.clamp(sensitivity, 0.02, 0.4);
		maxScan = MathHelper.clamp(maxScan, 4, 40);
		laneOffset = MathHelper.clamp(laneOffset, -8, 8);
	}
}
