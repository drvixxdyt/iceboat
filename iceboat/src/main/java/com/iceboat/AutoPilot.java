package com.iceboat;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Prowadzi łódkę środkiem lodu.
 *
 * Co tick:
 *  1. Wybiera punkt P przed łódką (wyprzedzenie, zależne od prędkości).
 *  2. Od P skanuje w lewo i w prawo do krawędzi lodu -> środek toru.
 *  3. Celuje w środek (z kompensacją poślizgu) i steruje obrotem łódki
 *     tak, żeby prędkość obrotu zbliżała się do żądanej.
 *  4. Gaz włączony, dopóki prędkość < ustawiona.
 *
 * Autopilot działa tylko, gdy łódka stoi na lodzie. Poza lodem steruje gracz.
 */
public final class AutoPilot {
	/** Jak mocno "przestrzelić" kierunek dziobu, żeby skorygować poślizg (1.0 = 100% błędu). */
	private static final double DRIFT_GAIN = 1.0;
	/** Maksymalna żądana prędkość obrotu (stopnie na tick). */
	private static final double MAX_YAW_RATE = 6.0;

	private static boolean haveLastYaw = false;
	private static float lastYaw;

	private AutoPilot() {}

	public static boolean isRidingBoat(MinecraftClient mc) {
		return mc.player != null && mc.player.getVehicle() instanceof AbstractBoatEntity;
	}

	public static void tick(MinecraftClient mc) {
		IceBoatConfig cfg = IceBoatConfig.get();
		ClientPlayerEntity player = mc.player;
		ClientWorld world = mc.world;

		if (player == null || world == null || !(player.getVehicle() instanceof AbstractBoatEntity boat)) {
			cfg.enabled = false; // po zejściu z łódki autopilot gaśnie
			haveLastYaw = false;
			return;
		}
		if (!cfg.enabled || boat.getControllingPassenger() != player) {
			haveLastYaw = false;
			return;
		}

		Vec3d pos = boat.getPos();
		Vec3d vel = boat.getVelocity();
		double hv = Math.hypot(vel.x, vel.z);
		double speed = hv * 20.0; // bloki na sekundę
		int y = MathHelper.floor(pos.y + 0.05);

		// Poza lodem oddajemy stery graczowi.
		if (!isTrack(world, pos.x, pos.z, y)) {
			haveLastYaw = false;
			return;
		}

		// Kierunek jazdy (z prędkości; gdy stoimy - z kierunku dziobu) i wektor "w prawo".
		double dx, dz;
		if (speed > 2.0) {
			dx = vel.x / hv;
			dz = vel.z / hv;
		} else {
			double r = Math.toRadians(boat.getYaw());
			dx = -Math.sin(r);
			dz = Math.cos(r);
		}
		double rx = -dz;
		double rz = dx;

		// Punkt wyprzedzenia - jeśli leży poza lodem (zakręt), skracamy dystans.
		double look = cfg.lookahead + speed * 0.1;
		double px = pos.x + dx * look;
		double pz = pos.z + dz * look;
		for (double l = look; l >= 2.0; l -= 1.0) {
			px = pos.x + dx * l;
			pz = pos.z + dz * l;
			if (isTrack(world, px, pz, y)) {
				break;
			}
		}

		// Środek lodu w poprzek toru.
		double left = scan(world, px, pz, -rx, -rz, y, cfg.maxScan);
		double right = scan(world, px, pz, rx, rz, y, cfg.maxScan);
		double offset = (right - left) / 2.0 + cfg.laneOffset;
		double tx = px + rx * offset;
		double tz = pz + rz * offset;

		// Kierunek do celu (konwencja yaw w Minecraft: przód = (-sin, cos)).
		double bearing = Math.toDegrees(Math.atan2(-(tx - pos.x), tz - pos.z));
		double desired = bearing;
		if (speed > 2.0) {
			double velBearing = Math.toDegrees(Math.atan2(-vel.x, vel.z));
			double e = MathHelper.wrapDegrees(bearing - velBearing);
			desired = bearing + MathHelper.clamp(DRIFT_GAIN * e, -45.0, 45.0);
		}

		float yaw = boat.getYaw();
		double err = MathHelper.wrapDegrees(desired - yaw);

		// Aktualna prędkość obrotu łódki (stopnie/tick).
		double yawRate = haveLastYaw ? MathHelper.wrapDegrees(yaw - lastYaw) : 0.0;
		lastYaw = yaw;
		haveLastYaw = true;

		// Na lodzie obrót wygasa bardzo wolno (tłumienie = poślizg bloku pod łódką).
		BlockPos below = BlockPos.ofFloored(pos.x, pos.y - 0.5, pos.z);
		double decay = world.getBlockState(below).getBlock().getSlipperiness();

		// Każde wciśnięcie A/D zmienia prędkość obrotu o 1 stopień/tick.
		double wantedRate = MathHelper.clamp(err * cfg.sensitivity, -MAX_YAW_RATE, MAX_YAW_RATE);
		double delta = wantedRate - yawRate * decay;
		boolean pressLeft = delta < -0.5;
		boolean pressRight = delta > 0.5;
		boolean forward = speed < cfg.speed;

		boat.setInputs(pressLeft, pressRight, forward, false);
	}

	private static boolean isTrack(ClientWorld world, double x, double z, int y) {
		int bx = MathHelper.floor(x);
		int bz = MathHelper.floor(z);
		return isIce(world, bx, y - 1, bz) || isIce(world, bx, y - 2, bz);
	}

	private static boolean isIce(ClientWorld world, int x, int y, int z) {
		Block b = world.getBlockState(new BlockPos(x, y, z)).getBlock();
		return b == Blocks.ICE || b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE || b == Blocks.FROSTED_ICE;
	}

	/** Odległość od (px,pz) w kierunku (sx,sz) do pierwszego bloku, który nie jest lodem. */
	private static double scan(ClientWorld world, double px, double pz, double sx, double sz, int y, double max) {
		for (double d = 0.5; d <= max; d += 0.5) {
			if (!isTrack(world, px + sx * d, pz + sz * d, y)) {
				return d - 0.5;
			}
		}
		return max;
	}
}
