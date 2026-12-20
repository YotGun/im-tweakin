package dev.yotgun.imtweakin.client.gui;

/** Horizontal bounds of vanilla's playable world. Y is optional and never used to move the map. */
final class MapCoordinates {
	static final int LIMIT = 29_999_984;

	private MapCoordinates() {}

	static double clamp(double value) {
		return Double.isFinite(value) ? Math.clamp(value, -LIMIT, LIMIT) : 0;
	}

	static double[] parse(String input) {
		String[] parts = input.strip().split("\\s*[,;]\\s*|\\s+", -1);
		if (parts.length != 2 && parts.length != 3) {
			return null;
		}
		try {
			double[] values = new double[parts.length];
			for (int i = 0; i < parts.length; i++) {
				values[i] = Double.parseDouble(parts[i]);
				if (!Double.isFinite(values[i]) || Math.abs(values[i]) > LIMIT) {
					return null;
				}
			}
			return new double[] {values[0], values[values.length - 1]};
		} catch (NumberFormatException invalid) {
			return null;
		}
	}
}
