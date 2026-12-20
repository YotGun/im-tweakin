package dev.yotgun.imtweakin.client.hud;

import java.util.ArrayList;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudLayoutTest {
	@Test
	void nearestFreePointAndOverflow() {
		var layout = new HudLayout(320, 180, 6);
		layout.reserve(60, 130, 200, 50);
		assertEquals(new HudLayout.Rect(6, 6, 54, 16), layout.place(6, 6, 54, 16));
		assertEquals(new HudLayout.Rect(6, 24, 54, 16), layout.place(6, 6, 54, 16));
		assertNull(layout.place(6, 6, 400, 16));
	}

	@Test
	void generatedCardsRespectReservationsAndEdges() {
		Random random = new Random(42);
		for (int run = 0; run < 500; run++) {
			int w = random.nextInt(320, 1921), h = random.nextInt(180, 1081);
			var layout = new HudLayout(w, h, 6);
			var cards = new ArrayList<HudLayout.Rect>();
			cards.add(new HudLayout.Rect(w / 2 - 91, h - 48, 182, 48));
			layout.reserve(w / 2 - 91, h - 48, 182, 48);
			for (int i = 0; i < 18; i++) {
				var placed = layout.place(6, 6, random.nextInt(20, 74), random.nextInt(12, 21));
				assertNotNull(placed);
				assertTrue(placed.x() >= 6 && placed.y() >= 6 && placed.x() + placed.w() <= w - 6 && placed.y() + placed.h() <= h - 6);
				for (var other : cards) {
					assertFalse(other.intersects(placed.x(), placed.y(), placed.w(), placed.h()));
				}
				cards.add(placed);
			}
		}
	}
}
