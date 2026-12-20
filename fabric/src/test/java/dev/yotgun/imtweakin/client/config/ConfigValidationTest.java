package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfigValidationTest {
	@Test
	void colorParseHexRejectsSignsAndNonHexCharacters() {
		assertEquals(0x80112233, ColorSetting.parseHex("#112233", 0x80));
		assertEquals(0x80112233, ColorSetting.parseHex("112233", 0x80));
		assertEquals(0xAA112233, ColorSetting.parseHex("#AA112233", 0xFF));
		assertEquals(0xAA112233, ColorSetting.parseHex("aa112233", 0xFF));

		assertNull(ColorSetting.parseHex("+12345", 0xFF));
		assertNull(ColorSetting.parseHex("-12345", 0xFF));
		assertNull(ColorSetting.parseHex("#+12345", 0xFF));
		assertNull(ColorSetting.parseHex("#-12345", 0xFF));
		assertNull(ColorSetting.parseHex("+1234567", 0xFF));
		assertNull(ColorSetting.parseHex("-1234567", 0xFF));
		assertNull(ColorSetting.parseHex("#12345", 0xFF));
		assertNull(ColorSetting.parseHex("#1234567", 0xFF));
		assertNull(ColorSetting.parseHex("#12345G", 0xFF));
		assertNull(ColorSetting.parseHex("", 0xFF));
	}

	@Test
	void hudPositionTracksDefaultStateAcrossAnchorOffsetAndScale() {
		HudPosition pos = new HudPosition(null, HudPosition.Anchor.TOP_LEFT, 4, 8, 1.0);
		assertTrue(pos.isDefault());

		pos.setAnchor(HudPosition.Anchor.TOP_RIGHT, 4, 8);
		assertFalse(pos.isDefault());
		pos.reset();
		assertTrue(pos.isDefault());

		pos.setAnchor(HudPosition.Anchor.TOP_LEFT, 10, 8);
		assertFalse(pos.isDefault());
		pos.reset();
		assertTrue(pos.isDefault());

		pos.setScale(1.5);
		assertFalse(pos.isDefault());
		pos.reset();
		assertTrue(pos.isDefault());

		JsonObject serialized = pos.toJson().getAsJsonObject();
		serialized.add("anchor", new JsonPrimitive("BOTTOM_RIGHT"));
		pos.fromJson(serialized);
		assertEquals(HudPosition.Anchor.BOTTOM_RIGHT, pos.anchor());
		assertFalse(pos.isDefault());
	}
}
