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
import tui.ui.components.svg.SVGPath;
import tui.ui.components.svg.graph.LineChartBuilder.Scale;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Builds an {@link SVG} that displays how some values are distributed: they are counted by intervals of the same width, the bins. When there
 * are many series of values, their bars are stacked. Curves can be drawn over the bars, either on the scale of the counts
 * ({@link Scale#LEFT}, by default) or on a second one ({@link Scale#RIGHT}).
 * <p>
 * The start of a bin is included and its end is excluded. The width of the bins is chosen automatically, unless {@link #withBinWidth(double)}
 * or {@link #withNbBins(int)} is used.
 * <p>
 * The left y-axis always contains 0, because the length of a bar has to be proportional to its count.
 * <p>
 * Use {@link #withDrawing(BiConsumer)} to complete the chart with any SVG component.
 */
public class HistogramBuilder extends XYChartBuilder<HistogramBuilder> {

	/** The bars are lighter than the first curve, that has to be readable over them. */
	private static final int LIGHTER_BARS_percent = 45;
	private static final int LIGHTER_CURVES_percent = 35;
	private static final int CURVE_OUTLINE_WIDTH_px = 5;
	private static final double BARS_SPACE_px = 1.0;

	private static final int MAX_AUTOMATIC_BINS = 50;
	private static final int MAX_BINS = 10_000;

	/** All the bins have the same width. The indexes that are not between 0 and size - 1 are bins without any value. */
	private record Bins(double start, double width, int size) {
		double getBound(long index) {
			return start + index * width;
		}

		double getCenter(long index) {
			return start + (index + 0.5) * width;
		}
	}

	/** The series of bars, they are always before the curves in {@link #m_series}. */
	private final Map<String, List<Double>> m_valuesByLabel = new LinkedHashMap<>();
	private String m_totalLabel = "Total";
	/** The values of all the series, computed by {@link #toSVG(int, int)}. */
	private double[] m_sortedValues = {};
	private Double m_binWidth = null;
	private Integer m_nbBins = null;
	private Function<Double, String> m_xFormatter = null;
	private BiFunction<Double, Double, String> m_binFormatter = null;
	/** Null when there is no value. */
	private Bins m_bins = null;

	/**
	 * @param label  What is counted, for the legend.
	 * @param values The values to count, in any order.
	 * @see #addSerie(String, Collection)
	 */
	public HistogramBuilder(@NotNull String label, @NotNull Collection<Double> values) {
		addSerie(label, values);
	}

	/**
	 * Adds other values, that are counted with the same bins. Their bars are stacked over the ones of the previous series, and the sum is
	 * displayed when hovering.
	 *
	 * @param label  What is counted, for the legend.
	 * @param values The values to count, in any order.
	 */
	public HistogramBuilder addSerie(@NotNull String label, @NotNull Collection<Double> values) {
		for(Double value : values) {
			if(value == null || !Double.isFinite(value)) {
				throw new UIConfigurationException("Bad value for a histogram: '%s' = %s", label, value);
			}
		}
		addSerie(new Serie(label, Scale.LEFT, new TreeMap<>())); // The counts are only known in toSVG()
		m_series.add(m_valuesByLabel.size(), m_series.remove(m_series.size() - 1));
		m_valuesByLabel.put(label, List.copyOf(values));
		return this;
	}

	/**
	 * Sets the label of the sum, which is displayed when hovering stacked bars.
	 */
	public HistogramBuilder withTotalLabel(@NotNull String label) {
		m_totalLabel = label;
		return this;
	}

	/**
	 * Sets the width of the bins. They start on its multiples: with 10, the bins are 0 to 10, 10 to 20, etc.
	 */
	public HistogramBuilder withBinWidth(double width) {
		if(!(width > 0.0) || !Double.isFinite(width)) {
			throw new UIConfigurationException("Bad width for the bins of a histogram: %s", width);
		}
		m_binWidth = width;
		m_nbBins = null;
		return this;
	}

	/**
	 * Sets the number of bins, that are spread between the lowest and the highest values. The highest value is counted in the last bin.
	 */
	public HistogramBuilder withNbBins(int nbBins) {
		if(nbBins < 1 || nbBins > MAX_BINS) {
			throw new UIConfigurationException("Bad number of bins for a histogram: %d", nbBins);
		}
		m_nbBins = nbBins;
		m_binWidth = null;
		return this;
	}

	/**
	 * Draws a curve over the bars, on the same scale.
	 *
	 * @param points The y values by x. A null value interrupts the curve.
	 */
	public HistogramBuilder addCurve(@NotNull String label, @NotNull Map<Double, Double> points) {
		return addCurve(label, points, Scale.LEFT);
	}

	/**
	 * Draws a curve over the bars, on the given scale.
	 *
	 * @param points The y values by x. A null value interrupts the curve.
	 */
	public HistogramBuilder addCurve(@NotNull String label, @NotNull Map<Double, Double> points, @NotNull Scale scale) {
		return addSerie(new Serie(label, scale, new TreeMap<>(points)));
	}

	/**
	 * Same as {@link #withDrawing(BiConsumer)}, with the coordinates of the given scale.
	 */
	public HistogramBuilder withDrawing(@NotNull Scale scale, @NotNull BiConsumer<SVG, CoordinateTransformation> drawer) {
		return withDrawingOnScale(scale, drawer);
	}

	/**
	 * Sets how the bounds of the bins and the numbers of the x-axis are written, for example to add a unit. Use
	 * {@link #withBinFormatter(BiFunction)} to write both bounds of a bin at once.
	 */
	public HistogramBuilder withXFormatter(@NotNull Function<Double, String> formatter) {
		m_xFormatter = formatter;
		return this;
	}

	/**
	 * Sets how a bin is written when hovering, from its start (included) and its end (excluded). It has priority over
	 * {@link #withXFormatter(Function)}, which is still used for the numbers of the x-axis.
	 */
	public HistogramBuilder withBinFormatter(@NotNull BiFunction<Double, Double, String> formatter) {
		m_binFormatter = formatter;
		return this;
	}

	/**
	 * Sets how the values of one scale are written, for example to add a unit.
	 */
	public HistogramBuilder withYFormatter(@NotNull Scale scale, @NotNull Function<Double, String> formatter) {
		m_yFormatters.put(scale, formatter);
		return this;
	}

	/**
	 * Sets the values at both ends of one y-axis. By default, they are computed from the bars and the curves. The left one must contain 0.
	 */
	public HistogramBuilder withYRange(@NotNull Scale scale, double min, double max) {
		if(!(min < max) || !Double.isFinite(max - min) || (scale == Scale.LEFT && (min > 0.0 || max < 0.0))) {
			throw new UIConfigurationException("Bad range: [%s, %s]", min, max);
		}
		m_yRanges.put(scale, new Range(min, max));
		return this;
	}

	/**
	 * Extends the computed range of the given scales so that the value 0 is displayed. It is only useful for {@link Scale#RIGHT}, because the
	 * left one always contains 0. It has no effect on a scale whose range is set by {@link #withYRange(Scale, double, double)}.
	 */
	public HistogramBuilder withZero(@NotNull Scale... scales) {
		m_scalesWithZero.addAll(List.of(scales));
		return this;
	}

	@Override
	public SVG toSVG(int width_px, int height_px) {
		m_sortedValues = m_valuesByLabel.values().stream().flatMap(List::stream).mapToDouble(Double::doubleValue).sorted().toArray();
		m_bins = computeBins();
		m_series.replaceAll(serie -> isBars(serie) ? new Serie(serie.label(), Scale.LEFT, count(m_valuesByLabel.get(serie.label()))) : serie);
		return super.toSVG(width_px, height_px);
	}

	// BINS

	private Bins computeBins() {
		if(m_sortedValues.length == 0) {
			return null;
		}
		final double min = m_sortedValues[0];
		final double max = m_sortedValues[m_sortedValues.length - 1];
		final double start;
		final double width;
		final double nbBins;
		if(m_nbBins != null) {
			final Range range = widenIfEmpty(new Range(min, max), 0.5);
			start = range.min();
			width = (range.max() - range.min()) / m_nbBins;
			nbBins = m_nbBins;
		} else {
			width = m_binWidth != null ? m_binWidth : computeAutomaticWidth();
			start = floor(min / width) * width;
			nbBins = floor(max / width) - floor(min / width) + 1;
		}
		if(!(nbBins <= MAX_BINS)) {
			throw new UIConfigurationException("Too many bins for a histogram: width=%s for values from %s to %s", width, min, max);
		}

		return new Bins(start, width, (int) nbBins);
	}

	/**
	 * @return The number of values by bin, whose key is its center.
	 */
	private TreeMap<Double, Double> count(List<Double> values) {
		final TreeMap<Double, Double> result = new TreeMap<>();
		if(m_bins != null) {
			final int[] counts = new int[m_bins.size];
			for(double value : values) {
				final double index = m_nbBins != null ? floor((value - m_bins.start) / m_bins.width)
						: floor(value / m_bins.width) - floor(m_sortedValues[0] / m_bins.width);
				counts[(int) Math.max(0, Math.min(counts.length - 1, index))]++;
			}
			for(int i = 0; i < counts.length; i++) {
				result.put(m_bins.getCenter(i), (double) counts[i]);
			}
		}
		return result;
	}

	/** Without the rounding errors: 0.3 / 0.1 is slightly lower than 3, but 0.3 has to be in the bin that starts at 0.3. */
	private static double floor(double value) {
		final double nearest = Math.rint(value);
		return Math.abs(value - nearest) <= 1e-9 * Math.max(1.0, Math.abs(nearest)) ? nearest : Math.floor(value);
	}

	/**
	 * Uses the smallest width between the rules of Sturges and of Freedman-Diaconis, then rounds it to 1, 2 or 5 times a power of ten.
	 */
	private double computeAutomaticWidth() {
		final int size = m_sortedValues.length;
		final double min = m_sortedValues[0];
		final double range = m_sortedValues[size - 1] - min;
		double width;
		if(range > 0.0) {
			width = range / (Math.log(size) / Math.log(2) + 1);
			final double interquartileRange = m_sortedValues[(int) (0.75 * (size - 1))] - m_sortedValues[(int) (0.25 * (size - 1))];
			if(interquartileRange > 0.0) {
				width = Math.min(width, 2 * interquartileRange / Math.cbrt(size));
			}
			width = Math.max(width, range / MAX_AUTOMATIC_BINS);
		} else {
			width = min == 0.0 ? 1.0 : Math.abs(min) / 10.0;
		}
		// Otherwise, some bins could not contain any integer
		if(Arrays.stream(m_sortedValues).allMatch(value -> value == Math.rint(value))) {
			width = Math.max(1.0, width);
		}

		final double powerOfTen = Math.pow(10, Math.floor(Math.log10(width)));
		final double factor = width / powerOfTen;
		return powerOfTen * (factor < 1.5 ? 1 : factor < 3.5 ? 2 : factor < 7.5 ? 5 : 10);
	}

	// CHART

	@Override
	HistogramBuilder self() {
		return this;
	}

	@Override
	int getLighter_percent() {
		return LIGHTER_CURVES_percent;
	}

	@Override
	List<ColorHSL> computeColors(int size) {
		final List<ColorHSL> result = new ArrayList<>();
		for(ColorHSL color : ChartStyle.computeColors(m_paletteStart, m_paletteEnd, size, 0)) {
			final int i = result.size();
			result.add(i % 2 == 1 ? color : color.lighter(i < m_valuesByLabel.size() ? LIGHTER_BARS_percent : LIGHTER_CURVES_percent));
		}
		return result;
	}

	private boolean isBars(Serie serie) {
		return m_valuesByLabel.containsKey(serie.label());
	}

	@Override
	Collection<Double> getYValues(Scale scale) {
		final List<Double> result = new ArrayList<>(m_series.stream().filter(serie -> serie.scale() == scale && !isBars(serie))
				.flatMap(serie -> serie.points().values().stream()).filter(Objects::nonNull).toList());
		if(scale == Scale.LEFT) {
			if(m_bins != null) {
				for(int i = 0; i < m_bins.size; i++) {
					final double x = m_bins.getCenter(i);
					result.add(m_series.stream().filter(this::isBars).mapToDouble(serie -> serie.points().get(x)).sum());
				}
			}
			if(!result.isEmpty()) {
				result.add(0.0);
			}
		}
		return result;
	}

	@Override
	double getBandWidth() {
		return m_bins == null ? 0.0 : m_bins.width;
	}

	/** The curves may be wider than the bars: the range is extended by whole bins. */
	@Override
	Range computeXRange() {
		final List<Double> curvesX = m_series.stream().filter(serie -> !isBars(serie))
				.flatMap(serie -> serie.points().keySet().stream()).toList();
		if(m_bins == null) {
			return curvesX.isEmpty() ? new Range(0.0, 1.0) : widenIfEmpty(CoordinateTransformation.getRange(curvesX), 1.0);
		}
		double firstBin = 0;
		double endBin = m_bins.size;
		for(double x : curvesX) {
			final double position = (x - m_bins.start) / m_bins.width;
			firstBin = Math.min(firstBin, floor(position));
			endBin = Math.max(endBin, -floor(-position));
		}
		return new Range(m_bins.start + firstBin * m_bins.width, m_bins.start + endBin * m_bins.width);
	}

	@Override
	Map<Integer, String> computeXLabels(Range xRange, int width_px) {
		if(m_series.stream().allMatch(serie -> serie.points().isEmpty())) {
			return Map.of();
		}
		return Axis.computeXLabels(width_px, xRange, m_xFormatter == null ? Axis::formatLabel : (x, gridFactor) -> m_xFormatter.apply(x));
	}

	@Override
	Function<Double, String> computeTooltipXFormatter(Collection<Double> allX) {
		final Function<Double, String> formatter = m_xFormatter != null ? m_xFormatter : XYChartBuilder::formatNumber;
		if(m_bins == null) {
			return formatter;
		}
		return x -> {
			final long index = Math.round((x - m_bins.start) / m_bins.width - 0.5);
			final double start = m_bins.getBound(index);
			final double end = m_bins.getBound(index + 1);
			return m_binFormatter != null ? m_binFormatter.apply(start, end) : formatter.apply(start) + " \u2013 " + formatter.apply(end);
		};
	}

	/** Every bin, even the ones where there are only curves. */
	@Override
	Collection<Double> getHoveredX() {
		if(m_bins == null) {
			return super.getHoveredX();
		}
		final Range range = computeXRange();
		long firstBin = Math.round((range.min() - m_bins.start) / m_bins.width);
		long endBin = Math.round((range.max() - m_bins.start) / m_bins.width);
		if((double) endBin - firstBin > MAX_BINS) { // The curves are much wider than the bars
			firstBin = 0;
			endBin = m_bins.size;
		}
		final List<Double> result = new ArrayList<>();
		for(long i = firstBin; i < endBin; i++) {
			result.add(m_bins.getCenter(i));
		}
		return result;
	}

	/** The value of a curve is read at the center of the bin, on the segment between its two closest points. */
	@Override
	Double getHoveredY(Serie serie, double x) {
		if(isBars(serie)) {
			return m_bins == null ? null : serie.points().getOrDefault(x, 0.0);
		}
		final Map.Entry<Double, Double> before = serie.points().floorEntry(x);
		final Map.Entry<Double, Double> after = serie.points().ceilingEntry(x);
		if(before == null || after == null || before.getValue() == null || after.getValue() == null) {
			return null;
		} else if(before.getKey().equals(after.getKey())) {
			return before.getValue();
		}
		final double ratio = (x - before.getKey()) / (after.getKey() - before.getKey());
		return before.getValue() + ratio * (after.getValue() - before.getValue());
	}

	@Override
	double getDrawnY(Serie serie, double x) {
		return getHoveredY(serie, x);
	}

	@Override
	boolean isPointHighlighted(Serie serie) {
		return !isBars(serie);
	}

	/** The bars from top to bottom, then the curves. */
	@Override
	List<ColoredSerie> sortForTooltip(List<ColoredSerie> series) {
		final List<ColoredSerie> result = new ArrayList<>(series);
		Collections.reverse(result.subList(0, m_valuesByLabel.size()));
		return result;
	}

	@Override
	String getTotalLabel() {
		return m_bins != null && m_valuesByLabel.size() > 1 ? m_totalLabel : null;
	}

	@Override
	boolean isInTotal(Serie serie) {
		return isBars(serie);
	}

	@Override
	boolean areSeriesUnderAxes() {
		return true;
	}

	@Override
	void drawSeries(SVG svg, List<ColoredSerie> series) {
		if(m_bins != null) {
			drawBars(svg, series.subList(0, m_valuesByLabel.size()));
		}
		for(ColoredSerie curve : series.subList(m_valuesByLabel.size(), series.size())) {
			// The outline separates the curve from the bars, whatever their colors
			LineChartBuilder.drawCurve(svg, curve, Color.WHITE, CURVE_OUTLINE_WIDTH_px);
			LineChartBuilder.drawCurve(svg, curve);
		}
	}

	private void drawBars(SVG svg, List<ColoredSerie> series) {
		final CoordinateTransformation coordinates = series.get(0).coordinates();
		for(int i = 0; i < m_bins.size; i++) {
			final double left_px = coordinates.getPreciseX_px(m_bins.getBound(i));
			final double width_px = coordinates.getPreciseX_px(m_bins.getBound(i + 1)) - left_px;
			final double space_px = width_px >= 4 * BARS_SPACE_px ? BARS_SPACE_px : 0.0;
			final double barLeft_px = left_px + space_px / 2;
			final double barWidth_px = width_px - space_px;
			final List<Double> separations_px = new ArrayList<>();
			double startY = 0.0;
			for(ColoredSerie serie : series) {
				final double count = serie.serie().points().get(m_bins.getCenter(i));
				if(count > 0.0) {
					final double start_px = coordinates.getPreciseY_px(startY);
					svg.add(BarChartBuilder.createBar(barLeft_px, barWidth_px, start_px, coordinates.getPreciseY_px(startY + count), false))
							.withFillColor(serie.color()).withStrokeColor(null);
					if(startY > 0.0) {
						separations_px.add(start_px);
					}
					startY += count;
				}
			}
			for(double y_px : separations_px) {
				svg.add(new SVGPath(barLeft_px, y_px).lineAbsolute(barLeft_px + barWidth_px, y_px)).withStrokeColor(Color.WHITE);
			}
		}
	}
}
