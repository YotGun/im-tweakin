package dev.yotgun.imtweakin.client.gui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class MapCoordinatesTest {
	@ParameterizedTest
	@ValueSource(strings = {"", "NaN Infinity", "0 NaN 1", "1 x 4", "1e400 1", "1 2 3 4", "1,,2", "1 2,", "-29999985 1", "1 29999985"})
	void rejectsInvalidTravel(String input) {
		assertNull(MapCoordinates.parse(input));
	}

	@Test
	void acceptsCoordinatesAndClampsRestoredValues() {
		assertArrayEquals(new double[]{-125, 27.5}, MapCoordinates.parse(" -125,  64, 27.5 "));
		assertArrayEquals(new double[]{-29999984, 29999984}, MapCoordinates.parse("-29999984 29999984"));
		assertEquals(0, MapCoordinates.clamp(Double.NaN));
		assertEquals(29999984, MapCoordinates.clamp(30000000));
	}
}
