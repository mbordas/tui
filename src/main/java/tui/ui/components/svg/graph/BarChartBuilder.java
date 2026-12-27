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
import tui.ui.components.svg.CoordinateTransformation;
import tui.ui.components.svg.CoordinateTransformation.Range;
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGLine;
import tui.ui.components.svg.SVGPath;
import tui.ui.components.svg.graph.LineChartBuilder.Scale;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds an {@link SVG} that displays vertical bars with their axes and legend. The x-axis contains categories. When there are many series,
 * their bars are side by side in each category, or stacked with {@link #withStacking()}.
 * <p>
 * The y-axis always contains 0, because the length of a bar has to be proportional to its value.
 * <p>
 * Use {@link #withDrawing(BiConsumer)} to complete the chart with any SVG component. In the {@link CoordinateTransformation}, x is the index
 * of the category: the first one is centered on 0 and goes from -0.5 to 0.5, the second one is centered on 1, etc.
 */
public class BarChartBuilder extends XYChartBuilder<BarChartBuilder> {

	/** Same as the slices of the {@link PieChartBuilder}: neighbours have to be told apart. */
	private static final int LIGHTER_BARS_percent = 45;
	private static final double BARS_WIDTH_RATIO = 0.7;
	private static final double MAX_BAR_WIDTH_px = 48.0;
	private static final double BARS_SPACE_px = 2.0;
	private static final double CORNER_RADIUS_px = 3.0;

	private static final int MIN_LABEL_WIDTH_px = 50;
	private static final int LABELS_SPACE_px = 8;

	private final Map<String, Map<String, Double>> m_valuesBySerie = new LinkedHashMap<>();
	private List<String> m_firstCategories = List.of();
	private boolean m_stacked = false;
	private String m_totalLabel = "Total";

	/**
	 * @param x Index of the category.
	 */
	private record Bar(int serieIndex, double x, double startY, double endY) {
	}

	/**
	 * Adds the bars of one serie. The categories are displayed in the order of the Map. Use {@link #withCategories(String...)} if this order
	 * is not defined, like with {@link Map#of()}.
	 *
	 * @param values The values by category. There is no bar when the value is null or missing.
	 */
	public BarChartBuilder addSerie(@NotNull String label, @NotNull Map<String, Double> values) {
		if(m_valuesBySerie.containsKey(label)) {
			throw new UIConfigurationException("Label already used in this chart: '%s'", label);
		}
		for(Map.Entry<String, Double> entry : values.entrySet()) {
			final Double value = entry.getValue();
			if(entry.getKey() == null || (value != null && !Double.isFinite(value))) {
				throw new UIConfigurationException("Bad value for a bar chart: '%s' %s = %s", label, entry.getKey(), value);
			}
		}
		m_valuesBySerie.put(label, new LinkedHashMap<>(values));
		return this;
	}

	/**
	 * Sets the order of the categories. They are displayed even without any value. The categories that are not given here are put at the end.
	 */
	public BarChartBuilder withCategories(@NotNull String... categories) {
		m_firstCategories = List.of(categories);
		return this;
	}

	/**
	 * Stacks the bars of each category instead of putting them side by side. The first serie is the closest to 0. When there are many
	 * series, the sum of the values is displayed when hovering.
	 */
	public BarChartBuilder withStacking() {
		m_stacked = true;
		return this;
	}

	/**
	 * Sets the label of the sum, which is displayed when hovering stacked bars.
	 */
	public BarChartBuilder withTotalLabel(@NotNull String label) {
		m_totalLabel = label;
		return this;
	}

	/**
	 * Sets how the values are written, for example to add a unit.
	 */
	public BarChartBuilder withYFormatter(@NotNull Function<Double, String> formatter) {
		m_yFormatters.put(Scale.LEFT, formatter);
		return this;
	}

	@Override
	public SVG toSVG(int width_px, int height_px) {
		// The abscissas are only known now, because they depend on all the categories
		m_series.clear();
		final List<String> categories = getCategories();
		m_valuesBySerie.forEach((label, values) -> {
			final TreeMap<Double, Double> points = new TreeMap<>();
			for(int i = 0; i < categories.size(); i++) {
				points.put((double) i, values.get(categories.get(i)));
			}
			addSerie(new Serie(label, Scale.LEFT, points));
		});
		return super.toSVG(width_px, height_px);
	}

	private List<String> getCategories() {
		final Collection<String> result = new LinkedHashSet<>(m_firstCategories);
		m_valuesBySerie.values().forEach(values -> result.addAll(values.keySet()));
		return List.copyOf(result);
	}

	@Override
	BarChartBuilder self() {
		return this;
	}

	@Override
	int getLighter_percent() {
		return LIGHTER_BARS_percent;
	}

	@Override
	Collection<Double> getYValues(Scale scale) {
		final Collection<Double> result = new ArrayList<>();
		for(Bar bar : computeBars()) {
			result.add(bar.startY);
			result.add(bar.endY);
		}
		return result;
	}

	/**
	 * Computes where the bars start and end. When they are stacked, the positive values go up from 0 and the negative ones go down.
	 */
	private List<Bar> computeBars() {
		final List<Bar> result = new ArrayList<>();
		final Map<Double, Double> positiveEnds = new HashMap<>();
		final Map<Double, Double> negativeEnds = new HashMap<>();
		for(int i = 0; i < m_series.size(); i++) {
			for(Map.Entry<Double, Double> point : m_series.get(i).points().entrySet()) {
				final Double value = point.getValue();
				if(value != null) {
					final Map<Double, Double> ends = value < 0.0 ? negativeEnds : positiveEnds;
					final double startY = m_stacked ? ends.getOrDefault(point.getKey(), 0.0) : 0.0;
					ends.put(point.getKey(), startY + value);
					result.add(new Bar(i, point.getKey(), startY, startY + value));
				}
			}
		}
		return result;
	}

	@Override
	double getDrawnY(Serie serie, double x) {
		return serie.points().get(x);
	}

	/** When the bars are stacked: same order, from top to bottom. */
	@Override
	List<ColoredSerie> sortForTooltip(List<ColoredSerie> series) {
		final List<ColoredSerie> result = new ArrayList<>(series);
		if(m_stacked) {
			Collections.reverse(result);
		}
		return result;
	}

	@Override
	String getTotalLabel() {
		return m_stacked && m_series.size() > 1 ? m_totalLabel : null;
	}

	@Override
	double getBandWidth() {
		return 1.0;
	}

	@Override
	Range computeXRange() {
		return new Range(-0.5, Math.max(1, getCategories().size()) - 0.5);
	}

	/** Long labels are shortened. If there is still not enough space, some of them are skipped. */
	@Override
	Map<Integer, String> computeXLabels(Range xRange, int width_px) {
		final List<String> categories = getCategories();
		final Map<Integer, String> result = new TreeMap<>();
		if(!categories.isEmpty()) {
			final double band_px = (double) width_px / categories.size();
			final int maxWidth_px = Math.max(MIN_LABEL_WIDTH_px, (int) band_px - LABELS_SPACE_px);
			final int longest_px = categories.stream().mapToInt(label -> ChartStyle.estimateWidth_px(label, AXIS_FONT_SIZE_em)).max()
					.orElse(0);
			final int step = Math.max(1, (int) Math.ceil((Math.min(longest_px, maxWidth_px) + LABELS_SPACE_px) / band_px));
			for(int i = 0; i < categories.size(); i += step) {
				result.put((int) Math.round((i + 0.5) * band_px), ChartStyle.shorten(categories.get(i), maxWidth_px, AXIS_FONT_SIZE_em));
			}
		}
		return result;
	}

	@Override
	Function<Double, String> computeTooltipXFormatter(Collection<Double> allX) {
		final List<String> categories = getCategories();
		return x -> categories.get((int) Math.round(x));
	}

	@Override
	boolean areSeriesUnderAxes() {
		return true;
	}

	@Override
	void drawSeries(SVG svg, List<ColoredSerie> series) {
		if(series.isEmpty()) {
			return;
		}
		final CoordinateTransformation coordinates = series.get(0).coordinates();
		final double band_px = coordinates.getPreciseX_px(1.0) - coordinates.getPreciseX_px(0.0);
		final int nbSlots = m_stacked ? 1 : series.size();
		final double slot_px = Math.min(BARS_WIDTH_RATIO * band_px / nbSlots, MAX_BAR_WIDTH_px);
		final double space_px = !m_stacked && slot_px >= 4 * BARS_SPACE_px ? BARS_SPACE_px : 0.0;
		final List<Bar> bars = computeBars().stream().filter(bar -> bar.startY != bar.endY).toList();
		for(Bar bar : bars) {
			final int slot = m_stacked ? 0 : bar.serieIndex;
			final double left_px = coordinates.getPreciseX_px(bar.x) + (slot - nbSlots / 2.0) * slot_px + space_px / 2;
			final double start_px = coordinates.getPreciseY_px(bar.startY);
			final boolean isLast = bars.stream().noneMatch(other -> other.x == bar.x && other.startY == bar.endY);
			svg.add(createBar(left_px, slot_px - space_px, start_px, coordinates.getPreciseY_px(bar.endY), !m_stacked || isLast))
					.withFillColor(series.get(bar.serieIndex).color())
					.withStrokeColor(null);
		}
		for(Bar bar : bars) {
			if(bar.startY != 0.0) { // Separates the stacked bars
				final double left_px = coordinates.getPreciseX_px(bar.x) - slot_px / 2;
				final double start_px = coordinates.getPreciseY_px(bar.startY);
				svg.add(new SVGPath(left_px, start_px).lineAbsolute(left_px + slot_px, start_px)).withStrokeColor(Color.WHITE);
			}
		}

		final Range yRange = coordinates.getYRange();
		if(yRange.min() < 0.0) { // Otherwise, the x-axis is already on 0
			final long zero_px = Math.round(coordinates.getPreciseY_px(0.0));
			svg.add(new SVGLine(coordinates.getX_px(coordinates.getXRange().min()), zero_px,
					coordinates.getX_px(coordinates.getXRange().max()), zero_px)).withStrokeColor(ChartStyle.SECONDARY_TEXT_COLOR);
		}
	}

	/**
	 * Only the corners at the end of the bar may be rounded, not the ones at its start.
	 */
	private static SVGPath createBar(double left_px, double width_px, double start_px, double end_px, boolean rounded) {
		final boolean isUp = end_px < start_px;
		final double radius_px = rounded ? Math.min(CORNER_RADIUS_px, Math.min(width_px / 2, Math.abs(start_px - end_px))) : 0.0;
		final double beforeEnd_px = isUp ? end_px + radius_px : end_px - radius_px;
		final double right_px = left_px + width_px;
		return new SVGPath(left_px, start_px)
				.lineAbsolute(left_px, beforeEnd_px)
				.arcAbsolute(radius_px, false, isUp, left_px + radius_px, end_px)
				.lineAbsolute(right_px - radius_px, end_px)
				.arcAbsolute(radius_px, false, isUp, right_px, beforeEnd_px)
				.lineAbsolute(right_px, start_px)
				.close();
	}
}
