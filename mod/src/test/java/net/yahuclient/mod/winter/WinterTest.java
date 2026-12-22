package net.yahuclient.mod.winter;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import net.yahuclient.mod.config.Season;

class WinterTest {
	@Test
	void autoFollowsTheCalendar() {
		assertTrue(Winter.active(Season.AUTO, LocalDate.of(2026, 12, 1)));
		assertTrue(Winter.active(Season.AUTO, LocalDate.of(2028, 2, 29)));
		assertFalse(Winter.active(Season.AUTO, LocalDate.of(2026, 11, 30)));
		assertFalse(Winter.active(Season.AUTO, LocalDate.of(2027, 3, 1)));
		assertTrue(Winter.active(Season.ON, LocalDate.of(2027, 7, 1)));
		assertFalse(Winter.active(Season.OFF, LocalDate.of(2026, 12, 24)));
	}

	@Test
	void theLightsComeDownAfterEpiphany() {
		assertTrue(Winter.lit(Season.AUTO, LocalDate.of(2026, 12, 1)));
		assertTrue(Winter.lit(Season.AUTO, LocalDate.of(2027, 1, 6)));
		assertFalse(Winter.lit(Season.AUTO, LocalDate.of(2027, 1, 7)));
		assertFalse(Winter.lit(Season.AUTO, LocalDate.of(2026, 11, 30)));
		assertTrue(Winter.lit(Season.ON, LocalDate.of(2027, 7, 1)));
		assertFalse(Winter.lit(Season.OFF, LocalDate.of(2026, 12, 24)));
	}

	@Test
	void aSnowShapeIsAlwaysTheSame() {
		assertArrayEquals(new SnowShape(300, 15, 3, 3.6f, 2.4f, 42).paint().argb, new SnowShape(300, 15, 3, 3.6f, 2.4f, 42).paint().argb);
	}

	@Test
	void snowLeavesTheCutCornerFree() {
		SnowShape shape = new SnowShape(300, 18, 3, 3.6f, 2.4f, 1);
		Pixels p = shape.paint();
		// nothing in the air left of the slope, above its lower end
		assertEquals(0, p.argb[(shape.strip.top - 6) * p.w + shape.strip.left] >>> 24);
		// and snow all along the level part of the edge
		for (int x = 30; x < 290; x++) {
			assertTrue(p.argb[shape.strip.top * p.w + shape.strip.left + x] >>> 24 > 200, "bare edge at " + x);
		}
	}

	@Test
	void theWindIsTheSlopeOfWhereItCarries() {
		for (double t = 0; t < 60; t += 3.7) {
			assertEquals((Wind.carried(t + .001) - Wind.carried(t - .001)) / .002, Wind.speed(t), .01);
		}
	}

	@Test
	void flakesStayInReachAndNeverJump() {
		Sprites sprites = new Sprites(3);
		sprites.placed(0, 0, 256, 256);
		Snowfall snow = new Snowfall(640, 360);
		assertTrue(snow.count >= 150 && snow.count <= 300, "flakes: " + snow.count);
		Mesh a = new Mesh(8), b = new Mesh(8);
		snow.fill(a, sprites, 5000, 1);
		snow.fill(b, sprites, 5000.001, 1);
		int moved = 0;
		for (int i = 0; i < Math.min(a.n, b.n); i++) {
			moved += Math.abs(a.at[i * 8] - b.at[i * 8]) > .2f ? 1 : 0;
		}
		assertTrue(moved <= 1, "a thousandth of a second moves nothing far: " + moved);
	}

	@Test
	void shakenSnowFallsAndGathersAgain() {
		Bank bank = new Bank(3);
		for (int i = 0; i < 200; i++) {
			bank.step(.016f, 0, 0, 0, 200, 2);
		}
		assertTrue(bank.still());
		bank.step(.016f, 1, 0, 0, 200, 2);
		assertTrue(bank.crumbling());
		for (int i = 0; i < 2000; i++) {
			bank.step(.016f, 0, 0, 0, 200, 2);
		}
		assertTrue(bank.still());
	}

	@Test
	void everySpriteHasRoom() {
		for (float unit = 1; unit <= 6; unit++) {
			Sprites s = new Sprites(unit);
			assertTrue(s.wire.y + s.wire.h <= s.pixels.h, "GUI scale " + unit);
		}
	}

	@Test
	void picturesNeverLieOnEachOther() {
		Shelves shelves = new Shelves(512, 256);
		boolean[] taken = new boolean[512 * 256];
		int[] at;
		for (int i = 0; (at = shelves.place(40 + i * 37 % 160, 20 + i * 11 % 25)) != null; i++) {
			for (int y = at[1]; y < at[1] + 20 + i * 11 % 25; y++) {
				for (int x = at[0]; x < at[0] + 40 + i * 37 % 160; x++) {
					assertFalse(taken[y * 512 + x]);
					taken[y * 512 + x] = true;
				}
			}
		}
		shelves.clear();
		assertArrayEquals(new int[] {0, 0}, shelves.place(512, 256));
	}
}
