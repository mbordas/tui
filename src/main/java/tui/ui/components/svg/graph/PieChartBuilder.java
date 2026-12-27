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
import tui.ui.components.svg.SVGCircle;
import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGGroup;
import tui.ui.components.svg.SVGPath;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.SVGText;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Builds an {@link SVG} that displays a pie chart with its legend. The slices are sorted by decreasing value and drawn clockwise from the
 * top; the legend follows the same order. When the mouse is over a slice, or its legend, both are highlighted.
 */
public class PieChartBuilder {

	/**
	 * With these ends, and {@link #computeColors(int)}, neighbour slices can be told apart up to 8 slices, including by colorblind people.
	 */
	private static final ColorHSL DEFAULT_PALETTE_START = new ColorHSL(225, 60, 42);
	private static final ColorHSL DEFAULT_PALETTE_END = new ColorHSL(15, 60, 42);
	private static final int LIGHTER_SLICES_percent = 45;

	private static final Color SEPARATOR_COLOR = Color.WHITE;
	private static final Color EMPTY_PIE_COLOR = new Color(230, 230, 230);
	private static final Color TEXT_COLOR = new Color(50, 50, 50);
	private static final Color SECONDARY_TEXT_COLOR = new Color(110, 110, 110);

	private static final int MARGIN_px = 10;
	private static final int HIGHLIGHT_GROWTH_px = 5;
	private static final int PIE_LEGEND_SPACE_px = 24;
	private static final int LEGEND_ROW_HEIGHT_px = 28;
	private static final int LEGEND_PADDING_px = 8;
	private static final int LEGEND_COLUMN_SPACE_px = 16;
	private static final int LEGEND_MARK_SIZE_px = 12;
	private static final float LEGEND_FONT_SIZE_em = 0.9f;
	private static final int DEFAULT_FONT_SIZE_px = 16;
	private static final double AVERAGE_CHARACTER_WIDTH_em = 0.56;

	/** Above this fraction, both ends of the arc would be at the same place: the slice is drawn as a full disc. */
	private static final double FULL_DISC_FRACTION = 0.9999;

	/**
	 * @param start    Where the slice starts, as a fraction of the whole pie: 0.0 is the top, 0.25 is the right.
	 * @param fraction Size of the slice: 1.0 is the whole pie.
	 */
	private record Slice(String label, double value, double start, double fraction, ColorHSL color) {
	}

	private record Pie(double centerX_px, double centerY_px, double radius_px) {
	}

	private final Map<String, Double> m_values;
	private ColorHSL m_paletteStart = DEFAULT_PALETTE_START;
	private ColorHSL m_paletteEnd = DEFAULT_PALETTE_END;
	private Map<String, ColorHSL> m_colors = Map.of();
	private Function<Double, String> m_valueFormatter = PieChartBuilder::formatValue;

	/**
	 * @param values The value of each slice, by label. Values must be positive or zero.
	 */
	public PieChartBuilder(@NotNull Map<String, Double> values) {
		for(Map.Entry<String, Double> entry : values.entrySet()) {
			final Double value = entry.getValue();
			if(entry.getKey() == null || value == null || !Double.isFinite(value) || value < 0.0) {
				throw new UIConfigurationException("Bad value for a pie chart: '%s' = %s", entry.getKey(), value);
			}
		}
		m_values = Map.copyOf(values);
	}

	/**
	 * The colors of the slices are interpolated between the given ones, then one slice out of two is made lighter in order to be easily
	 * distinguished from its neighbours.
	 */
	public PieChartBuilder withPalette(@NotNull ColorHSL start, @NotNull ColorHSL end) {
		m_paletteStart = start;
		m_paletteEnd = end;
		return this;
	}

	/**
	 * Sets the color of each value, by label. The given colors are used as is. Values without any color keep the one of the palette, and
	 * the labels that are not in the chart are ignored: the same colors can be shared by many charts.
	 */
	public PieChartBuilder withColors(@NotNull Map<String, ColorHSL> colors) {
		m_colors = Map.copyOf(colors);
		return this;
	}

	/**
	 * Sets how the values are written in the legend, for example to add a unit.
	 */
	public PieChartBuilder withValueFormatter(@NotNull Function<Double, String> formatter) {
		m_valueFormatter = formatter;
		return this;
	}

	/**
	 * The pie takes at most the left half of the SVG, the legend is on its right. Labels that are too long for the given width are
	 * shortened, the full text is still displayed when hovering.
	 */
	public SVG toSVG(int width_px, int height_px) {
		final double radius_px = Math.min(height_px, width_px / 2) / 2.0 - MARGIN_px;
		if(radius_px <= 0) {
			throw new UIConfigurationException("%dx%d pixels is too small for a pie chart", width_px, height_px);
		}

		final SVG result = new SVG(width_px, height_px);
		final Pie pie = new Pie(MARGIN_px + radius_px, height_px / 2.0, radius_px);
		final List<Slice> slices = computeSlices();

		if(slices.stream().allMatch(slice -> slice.fraction == 0.0)) {
			result.add(new SVGCircle(Math.round(pie.centerX_px), Math.round(pie.centerY_px), Math.round(radius_px)))
					.withStrokeColor(null)
					.withFillColor(EMPTY_PIE_COLOR);
		}
		for(Slice slice : slices) {
			if(slice.fraction > 0.0) {
				result.add(drawSlice(slice, pie, 0));
			}
		}

		final int legendX_px = (int) (2 * MARGIN_px + 2 * radius_px + PIE_LEGEND_SPACE_px);
		drawLegend(result, slices, pie, legendX_px, width_px - MARGIN_px - legendX_px, height_px);
		return result;
	}

	private List<Slice> computeSlices() {
		final List<Map.Entry<String, Double>> entries = new ArrayList<>(m_values.entrySet());
		// Labels are compared too, so that the result doesn't depend on the order of the Map.
		entries.sort(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()));

		final double total = entries.stream().mapToDouble(Map.Entry::getValue).sum();
		final List<ColorHSL> colors = computeColors(entries.size());
		final List<Slice> result = new ArrayList<>();
		double start = 0.0;
		for(int i = 0; i < entries.size(); i++) {
			final double value = entries.get(i).getValue();
			final double fraction = total > 0.0 ? value / total : 0.0;
			final String label = entries.get(i).getKey();
			result.add(new Slice(label, value, start, fraction, m_colors.getOrDefault(label, colors.get(i))));
			start += fraction;
		}
		return result;
	}

	List<ColorHSL> computeColors(int size) {
		if(size < 2) {
			return List.of(m_paletteStart);
		}
		final List<ColorHSL> result = new ArrayList<>();
		for(ColorHSL color : TUIColors.palette(m_paletteStart, m_paletteEnd, size)) {
			result.add(result.size() % 2 == 0 ? color : color.lighter(LIGHTER_SLICES_percent));
		}
		return result;
	}

	private static SVGComponent drawSlice(Slice slice, Pie pie, int growth_px) {
		final double radius_px = pie.radius_px + growth_px;
		final SVGComponent result;
		if(slice.fraction > FULL_DISC_FRACTION) {
			result = new SVGCircle(Math.round(pie.centerX_px), Math.round(pie.centerY_px), Math.round(radius_px));
		} else {
			final double startAngle_rad = 2 * Math.PI * slice.start;
			final double endAngle_rad = 2 * Math.PI * (slice.start + slice.fraction);
			result = new SVGPath(pie.centerX_px, pie.centerY_px)
					.lineAbsolute(pie.centerX_px + radius_px * Math.sin(startAngle_rad), pie.centerY_px - radius_px * Math.cos(startAngle_rad))
					.arcAbsolute(radius_px, slice.fraction > 0.5, true,
							pie.centerX_px + radius_px * Math.sin(endAngle_rad), pie.centerY_px - radius_px * Math.cos(endAngle_rad))
					.close();
		}
		return result.withFillColor(slice.color)
				.withStrokeColor(SEPARATOR_COLOR)
				.withStrokeWidth(2);
	}

	private void drawLegend(SVG svg, List<Slice> slices, Pie pie, int x_px, int availableWidth_px, int height_px) {
		if(slices.isEmpty()) {
			return;
		}

		final int rowHeight_px = Math.max(1, Math.min(LEGEND_ROW_HEIGHT_px, (height_px - 2 * MARGIN_px) / slices.size()));
		final float fontSize_em = Math.min(LEGEND_FONT_SIZE_em, rowHeight_px / 20f);
		final int maxValueWidth_px = slices.stream()
				.mapToInt(slice -> estimateWidth_px(m_valueFormatter.apply(slice.value), fontSize_em)).max().orElse(0);
		final int maxLabelWidth_px = slices.stream()
				.mapToInt(slice -> estimateWidth_px(slice.label, fontSize_em)).max().orElse(0);
		final int percentWidth_px = slices.stream()
				.mapToInt(slice -> estimateWidth_px(formatPercent(slice), fontSize_em)).max().orElse(0);

		final int labelOffset_px = LEGEND_PADDING_px + LEGEND_MARK_SIZE_px + LEGEND_PADDING_px;
		final int widthWithoutLabel_px = labelOffset_px + LEGEND_COLUMN_SPACE_px + maxValueWidth_px + LEGEND_COLUMN_SPACE_px
				+ percentWidth_px + LEGEND_PADDING_px;
		final int labelWidth_px = Math.min(maxLabelWidth_px, availableWidth_px - widthWithoutLabel_px);
		final int rowWidth_px = widthWithoutLabel_px + Math.max(0, labelWidth_px);

		int y_px = (height_px - rowHeight_px * slices.size()) / 2;
		for(Slice slice : slices) {
			final String value = m_valueFormatter.apply(slice.value);
			final String percent = formatPercent(slice);
			final int middleY_px = y_px + rowHeight_px / 2;
			final int markSize_px = Math.min(LEGEND_MARK_SIZE_px, rowHeight_px);
			final int percentX_px = x_px + rowWidth_px - LEGEND_PADDING_px;

			svg.add(new SVGRectangle(x_px + LEGEND_PADDING_px, middleY_px - markSize_px / 2, markSize_px, markSize_px).withCornerRadius(3, 3))
					.withStrokeColor(null)
					.withFillColor(slice.color);
			addText(svg, x_px + labelOffset_px, middleY_px, shorten(slice.label, labelWidth_px, fontSize_em), SVGText.Anchor.START,
					fontSize_em, TEXT_COLOR);
			addText(svg, percentX_px - percentWidth_px - LEGEND_COLUMN_SPACE_px, middleY_px, value, SVGText.Anchor.END, fontSize_em,
					TEXT_COLOR);
			addText(svg, percentX_px, middleY_px, percent, SVGText.Anchor.END, fontSize_em, SECONDARY_TEXT_COLOR);

			final SVGRectangle row = new SVGRectangle(x_px, y_px, rowWidth_px, rowHeight_px).withCornerRadius(4, 4);
			addHighlight(svg, slice, pie, row, String.format("%s: %s (%s)", slice.label, value, percent));
			y_px += rowHeight_px;
		}
	}

	private static void addHighlight(SVG svg, Slice slice, Pie pie, SVGRectangle legendRow, String title) {
		final SVGGroup area = new SVGGroup();
		final SVGGroup highlight = new SVGGroup();
		if(slice.fraction > 0.0) {
			area.add(drawSlice(slice, pie, 0).setTransparent());
			highlight.add(drawSlice(slice, pie, HIGHLIGHT_GROWTH_px));
		}
		area.add(new SVGRectangle(legendRow).setTransparent());
		area.withTitle(title);
		highlight.add(new SVGRectangle(legendRow).withStrokeColor(null).withFillColor(Color.BLACK).withFillOpacity(0.06));
		svg.addHoveringZone(area, highlight);
	}

	private static void addText(SVG svg, int x_px, int y_px, String text, SVGText.Anchor anchor, float fontSize_em, Color color) {
		svg.add(new SVGText(x_px, y_px, text, anchor, SVGText.DominantBaseline.MIDDLE).withFontSize_em(fontSize_em))
				.withStrokeColor(null)
				.withFillColor(color);
	}

	/** The real width is only known by the browser. */
	private static int estimateWidth_px(String text, float fontSize_em) {
		return (int) Math.ceil(text.length() * AVERAGE_CHARACTER_WIDTH_em * fontSize_em * DEFAULT_FONT_SIZE_px);
	}

	private static String shorten(String label, int maxWidth_px, float fontSize_em) {
		if(estimateWidth_px(label, fontSize_em) <= maxWidth_px) {
			return label;
		}
		final int maxLength = (int) (maxWidth_px / (AVERAGE_CHARACTER_WIDTH_em * fontSize_em * DEFAULT_FONT_SIZE_px));
		return label.substring(0, Math.min(label.length(), Math.max(0, maxLength - 1))).stripTrailing() + "\u2026";
	}

	private static String formatPercent(Slice slice) {
		return String.format(Locale.US, "%.1f%%", 100.0 * slice.fraction);
	}

	private static String formatValue(double value) {
		return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
	}
}
