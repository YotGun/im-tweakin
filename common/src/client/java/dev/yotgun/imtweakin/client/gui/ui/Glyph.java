package dev.yotgun.imtweakin.client.gui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Tiny one-colour pixel icons, drawn with plain fills so they can take any colour and stay as crisp as the
 * game's font at every GUI scale. They are about as tall as a capital letter so they sit well next to text.
 */
public enum Glyph {
	SEARCH(
		"..###...",
		".#...#..",
		"#.....#.",
		"#.....#.",
		"#.....#.",
		".#...#..",
		"..###.#.",
		".......#"
	),
	BACK(
		"...#",
		"..#.",
		".#..",
		"#...",
		".#..",
		"..#.",
		"...#"
	),
	CHEVRON(
		"#...",
		".#..",
		"..#.",
		"...#",
		"..#.",
		".#..",
		"#..."
	),
	DOWN(
		"#.....#",
		".#...#.",
		"..#.#..",
		"...#..."
	),
	CLOSE(
		"#.....#",
		".#...#.",
		"..#.#..",
		"...#...",
		"..#.#..",
		".#...#.",
		"#.....#"
	),
	RESET(
		"###.##..",
		"##....#.",
		"#......#",
		".......#",
		"#......#",
		".#....#.",
		"..####.."
	),
	PLUS(
		"...#...",
		"...#...",
		"...#...",
		"#######",
		"...#...",
		"...#...",
		"...#..."
	),
	TRASH(
		"..###..",
		"#######",
		".#...#.",
		".#.#.#.",
		".#.#.#.",
		".#...#.",
		".#####."
	),
	EYE(
		"..#####..",
		".#.....#.",
		"#...#...#",
		"#..###..#",
		"#...#...#",
		".#.....#.",
		"..#####.."
	),
	EYE_OFF(
		"#.#####..",
		".##....#.",
		"#..#....#",
		"#...#...#",
		"#....#..#",
		".#....##.",
		"..#####.#"
	),
	MOVE(
		"....#....",
		"...###...",
		"....#....",
		".#..#..#.",
		"#########",
		".#..#..#.",
		"....#....",
		"...###...",
		"....#...."
	),
	CHECK(
		"......#",
		".....#.",
		"#...#..",
		".#.#...",
		"..#...."
	),
	TARGET(
		"..###..",
		".#...#.",
		"#.....#",
		"#..#..#",
		"#.....#",
		".#...#.",
		"..###.."
	),
	MINUS(
		".......",
		".......",
		".......",
		"#######",
		".......",
		".......",
		"......."
	),
	HOUSE(
		"...#...",
		"..###..",
		".#####.",
		"#######",
		".#...#.",
		".#.#.#.",
		".#.#.#."
	),
	COPY(
		"#####...",
		"#...#...",
		"#..#####",
		"#..#...#",
		"####...#",
		"...#...#",
		"...#####"
	),
	PIN(
		"..###..",
		".#...#.",
		"#..#..#",
		"#.....#",
		".#...#.",
		"..#.#..",
		"...#..."
	),
	/** The player on the seed map, pointing up (north); rotated to where the player faces. */
	ARROW(
		"...#...",
		"...#...",
		"..###..",
		"..###..",
		".#####.",
		".#####.",
		"###.###",
		"##...##"
	);

	private final int width;
	private final int height;
	/** Horizontal runs of pixels as {x, y, length}, so each run is a single fill. */
	private final int[][] runs;

	Glyph(final String... rows) {
		this.height = rows.length;
		this.width = rows[0].length();
		java.util.List<int[]> list = new java.util.ArrayList<>();
		for (int y = 0; y < rows.length; y++) {
			String row = rows[y];
			int x = 0;
			while (x < row.length()) {
				if (row.charAt(x) == '#') {
					int start = x;
					while (x < row.length() && row.charAt(x) == '#') {
						x++;
					}

					list.add(new int[] {start, y, x - start});
				} else {
					x++;
				}
			}
		}

		this.runs = list.toArray(new int[0][]);
	}

	public int width() {
		return this.width;
	}

	public int height() {
		return this.height;
	}

	public void draw(final GuiGraphicsExtractor graphics, final int x, final int y, final int color) {
		for (int[] run : this.runs) {
			graphics.fill(x + run[0], y + run[1], x + run[0] + run[2], y + run[1] + 1, color);
		}
	}

	/** Draws the glyph centred in the given box. */
	public void drawCentered(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final int color) {
		this.draw(graphics, x + (w - this.width) / 2, y + (h - this.height) / 2, color);
	}

	/** The I'm Tweakin mark: three slider tracks with knobs, the same picture as the title screen button. */
	public static void logo(final GuiGraphicsExtractor graphics, final int x, final int y, final int trackColor, final int knobColor) {
		int[] knobs = {7, 1, 4};
		for (int i = 0; i < 3; i++) {
			int ty = y + 1 + i * 4;
			graphics.fill(x, ty, x + 11, ty + 1, trackColor);
			graphics.fill(x + knobs[i], ty - 1, x + knobs[i] + 3, ty + 2, knobColor);
		}
	}
}
