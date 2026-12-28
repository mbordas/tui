/* Copyright (c) 2026, Mathieu Bordas
All rights reserved.

Redistribution and use in source and binary forms, with or without modification, are permitted provided that the following conditions are met:

1- Redistributions of source code must retain the above copyright notice, this list of conditions and the following disclaimer.
2- Redistributions in binary form must reproduce the above copyright notice, this list of conditions and the following disclaimer in the documentation and/or other materials provided with the distribution.
3- Neither the name of the copyright holder nor the names of its contributors may be used to endorse or promote products derived from this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
*/

package tui.ui.components.svg.graph;

import org.jetbrains.annotations.NotNull;
import tui.ui.UIConfigurationException;
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGGroup;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.SVGText;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds an {@link SVG} filled with tiles whose area is proportional to their value. Tiles can be put together into groups, that have a
 * title and share the same color. The tiles are sorted by decreasing value, from the top left corner.
 * <p>
 * Use {@link #withDrawing(BiConsumer)} to complete the map with any SVG component.
 */
public class TreeMapBuilder {

	private static final int LIGHTER_TILES_percent = 45;

	private static final int MIN_SIZE_px = 40;
	/** On each side of a tile. */
	private static final int TILE_MARGIN_px = 1;
	private static final int GROUP_MARGIN_px = 1;
	private static final int GROUP_TITLE_HEIGHT_px = 20;
	private static final int GROUP_MIN_SIZE_px = 50;

	private static final float FONT_SIZE_em = 0.8f;
	private static final int TEXT_PADDING_px = 6;
	private static final int TEXT_ROW_HEIGHT_px = 16;
	private static final int MIN_LABEL_WIDTH_px = 24;

	/**
	 * @param children Empty if it is not a group.
	 */
	private record Item(String label, double value, List<Item> children) {
		boolean isGroup() {
			return !children.isEmpty();
		}
	}

	private record Area(double x_px, double y_px, double width_px, double height_px) {
		Area shrink(double margin_px) {
			return new Area(x_px + margin_px, y_px + margin_px, Math.max(0.0, width_px - 2 * margin_px),
					Math.max(0.0, height_px - 2 * margin_px));
		}

		/** The bounds are rounded, not the size: this way the space between tiles is constant. */
		SVGRectangle toRectangle(int margin_px) {
			final long left_px = Math.round(x_px) + margin_px;
			final long top_px = Math.round(y_px) + margin_px;
			return new SVGRectangle(left_px, top_px, Math.max(1, Math.round(x_px + width_px) - margin_px - left_px),
					Math.max(1, Math.round(y_px + height_px) - margin_px - top_px));
		}
	}

	private record PlacedItem(Item item, Area area) {
	}

	/**
	 * Gives the rectangles of the displayed tiles. Values that are equal to zero are not displayed: their rectangle is null.
	 */
	public static class Tiles {
		private final Map<String, SVGRectangle> m_rectangles = new LinkedHashMap<>();
		private final Map<String, Map<String, SVGRectangle>> m_rectanglesByGroup = new LinkedHashMap<>();

		private Tiles() {
		}

		/**
		 * @param label The label of a group, or of a value that is not in a group.
		 */
		public SVGRectangle get(String label) {
			return m_rectangles.get(label);
		}

		public SVGRectangle get(String group, String label) {
			return m_rectanglesByGroup.getOrDefault(group, Map.of()).get(label);
		}
	}

	private final Map<String, Item> m_items = new LinkedHashMap<>();
	private final List<BiConsumer<SVG, Tiles>> m_drawings = new ArrayList<>();
	private Function<Double, String> m_valueFormatter = XYChartBuilder::formatNumber;
	private boolean m_hovering = true;
	private ColorHSL m_paletteStart = ChartStyle.DEFAULT_PALETTE_START;
	private ColorHSL m_paletteEnd = ChartStyle.DEFAULT_PALETTE_END;
	private Map<String, ColorHSL> m_colors = Map.of();

	/**
	 * Adds one tile by value, out of any group.
	 *
	 * @param values The values by label, they must be positive. A value is not displayed when it is zero.
	 */
	public TreeMapBuilder addValues(@NotNull Map<String, Double> values) {
		createItems(values).forEach(this::addItem);
		return this;
	}

	/**
	 * Adds a group of tiles.
	 *
	 * @param values The values by label, they must be positive. A value is not displayed when it is zero.
	 */
	public TreeMapBuilder addGroup(@NotNull String label, @NotNull Map<String, Double> values) {
		final List<Item> children = createItems(values);
		addItem(new Item(label, children.stream().mapToDouble(Item::value).sum(), children));
		return this;
	}

	private void addItem(Item item) {
		if(m_items.putIfAbsent(item.label, item) != null) {
			throw new UIConfigurationException("Label already used in this tree map: '%s'", item.label);
		}
	}

	private static List<Item> createItems(Map<String, Double> values) {
		final List<Item> result = new ArrayList<>();
		for(Map.Entry<String, Double> entry : values.entrySet()) {
			final Double value = entry.getValue();
			if(entry.getKey() == null || value == null || !Double.isFinite(value) || value < 0.0) {
				throw new UIConfigurationException("Bad value for a tree map: '%s' = %s", entry.getKey(), value);
			}
			result.add(new Item(entry.getKey(), value, List.of()));
		}
		return result;
	}

	/**
	 * Sets how the values are written, for example to add a unit.
	 */
	public TreeMapBuilder withValueFormatter(@NotNull Function<Double, String> formatter) {
		m_valueFormatter = formatter;
		return this;
	}

	/**
	 * The colors are interpolated between the given ones, then one out of two is made lighter. All the tiles of a group have the same color.
	 */
	public TreeMapBuilder withPalette(@NotNull ColorHSL start, @NotNull ColorHSL end) {
		m_paletteStart = start;
		m_paletteEnd = end;
		return this;
	}

	/**
	 * Sets the color by label, either for a group or for one tile. The others keep the color of their group or of the palette, and unknown
	 * labels are ignored.
	 */
	public TreeMapBuilder withColors(@NotNull Map<String, ColorHSL> colors) {
		m_colors = Map.copyOf(colors);
		return this;
	}

	/**
	 * By default, the value of a tile and its part of the total are displayed when the mouse is over it. Disable it when your own drawings
	 * have to react to the mouse (title or clickable zone).
	 */
	public TreeMapBuilder withHovering(boolean enabled) {
		m_hovering = enabled;
		return this;
	}

	/**
	 * Completes the map with any SVG component. The drawer is called by {@link #toSVG(int, int)} with the resulting SVG and the rectangles of
	 * the tiles. It is not called when there is nothing to display.
	 */
	public TreeMapBuilder withDrawing(@NotNull BiConsumer<SVG, Tiles> drawer) {
		m_drawings.add(drawer);
		return this;
	}

	public SVG toSVG(int width_px, int height_px) {
		if(width_px < MIN_SIZE_px || height_px < MIN_SIZE_px) {
			throw new UIConfigurationException("%dx%d pixels is too small for a tree map", width_px, height_px);
		}

		final SVG result = new SVG(width_px, height_px);
		final List<PlacedItem> placedItems = place(m_items.values().stream().toList(), new Area(0, 0, width_px, height_px));
		if(placedItems.isEmpty()) {
			return result;
		}

		final double total = placedItems.stream().mapToDouble(placed -> placed.item.value).sum();
		final List<ColorHSL> palette = ChartStyle.computeColors(m_paletteStart, m_paletteEnd, placedItems.size(), LIGHTER_TILES_percent);
		final Tiles tiles = new Tiles();
		for(int i = 0; i < placedItems.size(); i++) {
			final PlacedItem placed = placedItems.get(i);
			final ColorHSL color = m_colors.getOrDefault(placed.item.label, palette.get(i));
			if(placed.item.isGroup()) {
				drawGroup(result, placed, color, total, tiles, width_px);
			} else {
				final SVGRectangle rectangle = placed.area.toRectangle(TILE_MARGIN_px);
				drawTile(result, placed.item, rectangle, color, placed.item.label, total, width_px);
				tiles.m_rectangles.put(placed.item.label, rectangle);
			}
		}
		m_drawings.forEach(drawer -> drawer.accept(result, tiles));
		return result;
	}

	// LAYOUT

	/**
	 * Splits the area between the items with the 'squarified' algorithm: tiles are as close as possible to squares, which makes them easier
	 * to compare and to label.
	 */
	private static List<PlacedItem> place(List<Item> items, Area area) {
		final List<Item> sorted = items.stream().filter(item -> item.value > 0.0)
				.sorted(Comparator.comparingDouble(Item::value).reversed().thenComparing(Item::label)).toList();
		final List<PlacedItem> result = new ArrayList<>();
		double remainingValue = sorted.stream().mapToDouble(Item::value).sum();
		Area remaining = area;
		int start = 0;
		while(start < sorted.size()) {
			final double shortSide_px = Math.min(remaining.width_px, remaining.height_px);
			final double areaByUnit = remaining.width_px * remaining.height_px / remainingValue;

			// Adding tiles along the shortest side as long as it makes them closer to squares
			int end = start + 1;
			double rowValue = sorted.get(start).value;
			double ratio = computeWorstRatio(sorted.get(start).value, sorted.get(start).value, rowValue, shortSide_px, areaByUnit);
			while(end < sorted.size()) {
				final double value = sorted.get(end).value;
				final double newRatio = computeWorstRatio(sorted.get(start).value, value, rowValue + value, shortSide_px, areaByUnit);
				if(newRatio > ratio) {
					break;
				}
				ratio = newRatio;
				rowValue += value;
				end++;
			}

			final boolean isVertical = remaining.width_px >= remaining.height_px;
			final double fraction = end == sorted.size() ? 1.0 : rowValue / remainingValue;
			double position = 0.0; // Fraction of the shortest side
			for(Item item : sorted.subList(start, end)) {
				final double size = item.value / rowValue;
				result.add(new PlacedItem(item, isVertical
						? new Area(remaining.x_px, remaining.y_px + position * remaining.height_px,
						fraction * remaining.width_px, size * remaining.height_px)
						: new Area(remaining.x_px + position * remaining.width_px, remaining.y_px,
						size * remaining.width_px, fraction * remaining.height_px)));
				position += size;
			}
			remaining = isVertical
					? new Area(remaining.x_px + fraction * remaining.width_px, remaining.y_px,
					(1.0 - fraction) * remaining.width_px, remaining.height_px)
					: new Area(remaining.x_px, remaining.y_px + fraction * remaining.height_px,
					remaining.width_px, (1.0 - fraction) * remaining.height_px);
			remainingValue -= rowValue;
			start = end;
		}
		return result;
	}

	/**
	 * @return The largest ratio between the sides of the tiles of one row: 1.0 is a square.
	 */
	private static double computeWorstRatio(double maxValue, double minValue, double rowValue, double side_px, double areaByUnit) {
		final double rowArea = rowValue * areaByUnit;
		final double squaredSide = side_px * side_px;
		return Math.max(squaredSide * maxValue * areaByUnit / (rowArea * rowArea), rowArea * rowArea / (squaredSide * minValue * areaByUnit));
	}

	// DRAWING

	private void drawGroup(SVG svg, PlacedItem group, ColorHSL color, double total, Tiles tiles, int width_px) {
		final Area area = group.area.shrink(GROUP_MARGIN_px);
		final boolean withTitle = area.width_px >= GROUP_MIN_SIZE_px && area.height_px >= GROUP_MIN_SIZE_px;
		final SVGRectangle groupRectangle = area.toRectangle(TILE_MARGIN_px);
		if(withTitle) {
			final SVGRectangle titleArea = new SVGRectangle(groupRectangle.getTopLeftCorner(), groupRectangle.getWidth(),
					GROUP_TITLE_HEIGHT_px);
			svg.add(ChartStyle.createText(titleArea.getTopLeftCorner().x() + 2, titleArea.getCenter().y(),
					ChartStyle.shorten(group.item.label, (int) titleArea.getWidth() - 4, FONT_SIZE_em), SVGText.Anchor.START, FONT_SIZE_em,
					ChartStyle.TEXT_COLOR));
			addHovering(svg, titleArea, groupRectangle, group.item.label, group.item.value, total, width_px);
		}

		final Area childrenArea = withTitle ? new Area(area.x_px, area.y_px + GROUP_TITLE_HEIGHT_px, area.width_px,
				area.height_px - GROUP_TITLE_HEIGHT_px) : area;
		final Map<String, SVGRectangle> rectangles = new LinkedHashMap<>();
		for(PlacedItem child : place(group.item.children, childrenArea)) {
			final SVGRectangle rectangle = child.area.toRectangle(TILE_MARGIN_px);
			drawTile(svg, child.item, rectangle, m_colors.getOrDefault(child.item.label, color),
					group.item.label + " \u203a " + child.item.label, total, width_px);
			rectangles.put(child.item.label, rectangle);
		}
		tiles.m_rectangles.put(group.item.label, groupRectangle);
		tiles.m_rectanglesByGroup.put(group.item.label, rectangles);
	}

	private void drawTile(SVG svg, Item item, SVGRectangle rectangle, ColorHSL color, String title, double total, int width_px) {
		rectangle.withCornerRadius(2, 2).withStrokeColor(null).withFillColor(color);
		svg.add(rectangle);

		// The label if there is enough space, then the value
		final int textWidth_px = (int) rectangle.getWidth() - 2 * TEXT_PADDING_px;
		if(textWidth_px >= MIN_LABEL_WIDTH_px && rectangle.getHeight() >= TEXT_ROW_HEIGHT_px + TEXT_PADDING_px) {
			final Color textColor = TUIColors.computeContrastColor(color);
			final long x_px = rectangle.getTopLeftCorner().x() + TEXT_PADDING_px;
			final long y_px = rectangle.getTopLeftCorner().y() + TEXT_PADDING_px / 2 + TEXT_ROW_HEIGHT_px / 2;
			svg.add(ChartStyle.createText(x_px, y_px, ChartStyle.shorten(item.label, textWidth_px, FONT_SIZE_em), SVGText.Anchor.START,
					FONT_SIZE_em, textColor));

			final String value = m_valueFormatter.apply(item.value);
			if(rectangle.getHeight() >= 2 * TEXT_ROW_HEIGHT_px + TEXT_PADDING_px
					&& ChartStyle.estimateWidth_px(value, FONT_SIZE_em) <= textWidth_px) {
				svg.add(ChartStyle.createText(x_px, y_px + TEXT_ROW_HEIGHT_px, value, SVGText.Anchor.START, FONT_SIZE_em, textColor));
			}
		}
		addHovering(svg, rectangle, rectangle, title, item.value, total, width_px);
	}

	/**
	 * @param highlighted What is surrounded when the mouse is over the area.
	 */
	private void addHovering(SVG svg, SVGRectangle area, SVGRectangle highlighted, String title, double value, double total, int width_px) {
		if(m_hovering) {
			final SVGGroup highlight = new SVGGroup();
			highlight.add(new SVGRectangle(highlighted)).withNoFillColor().withStrokeColor(ChartStyle.TEXT_COLOR).withStrokeWidth(2);
			// Inside the tile and under its texts if there is enough space, otherwise above the tile
			final int textsHeight_px = (area == highlighted ? 0 : GROUP_TITLE_HEIGHT_px) + 2 * TEXT_ROW_HEIGHT_px + TEXT_PADDING_px;
			final int insideOffset_px = textsHeight_px + ChartStyle.TOOLTIP_TOTAL_HEIGHT_px;
			final long tooltipY_px = highlighted.getTopLeftCorner().y() + (highlighted.getHeight() >= insideOffset_px ? insideOffset_px : 0);
			ChartStyle.addTooltip(highlight, highlighted.getCenter().x(), tooltipY_px, title,
					String.format(Locale.US, "%s (%.1f%%)", m_valueFormatter.apply(value), 100.0 * value / total), width_px);
			svg.addHoveringZone(new SVGRectangle(area).setTransparent(), highlight);
		}
	}
}
