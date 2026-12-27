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
import tui.ui.components.svg.SVGCircle;
import tui.ui.components.svg.SVGGroup;
import tui.ui.components.svg.SVGLine;
import tui.ui.components.svg.SVGPoint;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.SVGText;
import tui.ui.components.svg.graph.LineChartBuilder.Scale;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * What the charts with an x-axis and at least one y-axis have in common: axes, legend, hovering and additional drawings. The x-axis contains
 * either numbers or times.
 *
 * @param <B> The class of the builder, so that the calls can be chained.
 */
abstract class XYChartBuilder<B extends XYChartBuilder<B>> {

	private static final int POINT_RADIUS_px = 3;

	private static final int MARGIN_px = 10;
	private static final int ARROW_LENGTH_px = 10;
	private static final int X_LABELS_HEIGHT_px = 22;
	/** The last label of the x-axis is centered on its tick: it may exceed the end of the axis. */
	private static final int X_LABEL_OVERFLOW_px = 40;
	private static final int Y_LABEL_OFFSET_px = 10;
	private static final int MIN_PLOT_SIZE_px = 20;
	private static final float AXIS_FONT_SIZE_em = 0.8f;

	private static final float LEGEND_FONT_SIZE_em = 0.9f;
	private static final int LEGEND_ROW_HEIGHT_px = 22;
	private static final int LEGEND_MARK_WIDTH_px = 14;
	private static final int LEGEND_MARK_HEIGHT_px = 4;
	private static final int LEGEND_SPACE_px = 20;
	private static final int MARK_LABEL_SPACE_px = 6;

	private static final float TOOLTIP_FONT_SIZE_em = 0.8f;
	private static final int TOOLTIP_ROW_HEIGHT_px = 18;
	private static final int TOOLTIP_PADDING_px = 8;
	private static final int TOOLTIP_DISTANCE_px = 10;
	private static final int MIN_HOVERING_WIDTH_px = 4;

	/**
	 * @param points The y values by x, some of them may be null.
	 */
	record Serie(String label, Scale scale, TreeMap<Double, Double> points) {
	}

	record ColoredSerie(Serie serie, ColorHSL color, CoordinateTransformation coordinates) {
	}

	private record Drawing(Scale scale, BiConsumer<SVG, CoordinateTransformation> drawer) {
	}

	private record Plot(int left_px, int top_px, int width_px, int height_px) {
		int right_px() {
			return left_px + width_px;
		}

		int bottom_px() {
			return top_px + height_px;
		}
	}

	final List<Serie> m_series = new ArrayList<>();
	private final List<Drawing> m_drawings = new ArrayList<>();
	final Map<Scale, Function<Double, String>> m_yFormatters = new EnumMap<>(Scale.class);
	final Map<Scale, Range> m_yRanges = new EnumMap<>(Scale.class);
	final Set<Scale> m_scalesWithZero = EnumSet.noneOf(Scale.class);
	private Function<Double, String> m_xFormatter = null;
	private Boolean m_isTime = null;
	private boolean m_hovering = true;
	private ColorHSL m_paletteStart = ChartStyle.DEFAULT_PALETTE_START;
	private ColorHSL m_paletteEnd = ChartStyle.DEFAULT_PALETTE_END;
	private Map<String, ColorHSL> m_colors = Map.of();

	abstract B self();

	/** How much one color out of two of the palette is made lighter. */
	abstract int getLighter_percent();

	/**
	 * All the ordinates that have to be visible on the given scale, empty if there is nothing to display.
	 */
	abstract Collection<Double> getYValues(Scale scale);

	/**
	 * Where the value of the given serie is drawn, there must be a value for this x.
	 */
	abstract double getDrawnY(Serie serie, double x);

	/** True if the series would hide the axes. */
	abstract boolean areSeriesUnderAxes();

	abstract void drawSeries(SVG svg, List<ColoredSerie> series);

	/**
	 * @param points The y values by x.
	 */
	public B addSerie(@NotNull String label, @NotNull Map<Double, Double> points) {
		return addSerieOnScale(label, points, Scale.LEFT);
	}

	/**
	 * Adds a serie with times on the x-axis. In the {@link CoordinateTransformation}, x is given by {@link Axis#toX_ms(LocalDateTime)}.
	 *
	 * @param points The y values by time.
	 */
	public B addTimeSerie(@NotNull String label, @NotNull Map<LocalDateTime, Double> points) {
		return addTimeSerieOnScale(label, points, Scale.LEFT);
	}

	B addSerieOnScale(String label, Map<Double, Double> points, Scale scale) {
		return addSerie(new Serie(label, scale, new TreeMap<>(points)), false);
	}

	B addTimeSerieOnScale(String label, Map<LocalDateTime, Double> points, Scale scale) {
		final TreeMap<Double, Double> converted = new TreeMap<>();
		points.forEach((time, y) -> converted.put(Axis.toX_ms(time), y));
		return addSerie(new Serie(label, scale, converted), true);
	}

	void checkPoint(String label, double x, Double y) {
		if(!Double.isFinite(x) || (y != null && !Double.isFinite(y))) {
			throw new UIConfigurationException("Bad point for a chart: '%s' x=%s y=%s", label, x, y);
		}
	}

	private B addSerie(Serie serie, boolean isTime) {
		if(m_isTime != null && m_isTime != isTime) {
			throw new UIConfigurationException("Numbers and times can't be mixed on the x-axis: '%s'", serie.label);
		}
		if(m_series.stream().anyMatch(other -> other.label.equals(serie.label))) {
			throw new UIConfigurationException("Label already used in this chart: '%s'", serie.label);
		}
		for(Map.Entry<Double, Double> point : serie.points.entrySet()) {
			checkPoint(serie.label, point.getKey(), point.getValue());
		}
		m_isTime = isTime;
		m_series.add(serie);
		return self();
	}

	/**
	 * Completes the chart with any SVG component. The drawer is called by {@link #toSVG(int, int)} with the resulting SVG and the
	 * transformation from the coordinates of the points to the pixels of the SVG. It is not called when there is no point to display.
	 */
	public B withDrawing(@NotNull BiConsumer<SVG, CoordinateTransformation> drawer) {
		return withDrawingOnScale(Scale.LEFT, drawer);
	}

	B withDrawingOnScale(Scale scale, BiConsumer<SVG, CoordinateTransformation> drawer) {
		m_drawings.add(new Drawing(scale, drawer));
		return self();
	}

	/**
	 * Sets how the numbers of the x-axis are written. It has no effect on times.
	 */
	public B withXFormatter(@NotNull Function<Double, String> formatter) {
		m_xFormatter = formatter;
		return self();
	}

	/**
	 * By default, all the values at the abscissa of the mouse are displayed. Disable it when your own drawings have to react to the mouse
	 * (title or clickable zone).
	 */
	public B withHovering(boolean enabled) {
		m_hovering = enabled;
		return self();
	}

	/**
	 * The colors of the series are interpolated between the given ones, then one out of two is made lighter.
	 */
	public B withPalette(@NotNull ColorHSL start, @NotNull ColorHSL end) {
		m_paletteStart = start;
		m_paletteEnd = end;
		return self();
	}

	/**
	 * Sets the color of each serie, by label. Series without any color keep the one of the palette, and unknown labels are ignored.
	 */
	public B withColors(@NotNull Map<String, ColorHSL> colors) {
		m_colors = Map.copyOf(colors);
		return self();
	}

	public SVG toSVG(int width_px, int height_px) {
		final SVG result = new SVG(width_px, height_px);
		final boolean hasRightAxis = m_series.stream().anyMatch(serie -> serie.scale == Scale.RIGHT);
		final boolean hasLeftAxis = !hasRightAxis || m_series.stream().anyMatch(serie -> serie.scale == Scale.LEFT);

		final int legendWidth_px = (width_px - 2 * MARGIN_px) / (hasLeftAxis && hasRightAxis ? 2 : 1);
		final List<List<Serie>> leftLegend = computeLegendRows(Scale.LEFT, legendWidth_px);
		final List<List<Serie>> rightLegend = computeLegendRows(Scale.RIGHT, legendWidth_px);
		final int legendHeight_px = Math.max(leftLegend.size(), rightLegend.size()) * LEGEND_ROW_HEIGHT_px;

		final int top_px = MARGIN_px + legendHeight_px + ARROW_LENGTH_px;
		final int plotHeight_px = height_px - top_px - X_LABELS_HEIGHT_px - MARGIN_px / 2;
		checkPlotSize(plotHeight_px, width_px, height_px);
		final Range leftRange = computeYRange(Scale.LEFT, plotHeight_px);
		final Range rightRange = computeYRange(Scale.RIGHT, plotHeight_px);
		final int left_px = hasLeftAxis ? computeYLabelsWidth_px(Scale.LEFT, leftRange, plotHeight_px) : X_LABEL_OVERFLOW_px;
		final int right_px = hasRightAxis ? computeYLabelsWidth_px(Scale.RIGHT, rightRange, plotHeight_px) : X_LABEL_OVERFLOW_px;
		final int plotWidth_px = width_px - left_px - right_px;
		checkPlotSize(plotWidth_px, width_px, height_px);
		final Plot plot = new Plot(left_px, top_px, plotWidth_px, plotHeight_px);

		final Range xRange = computeXRange();
		final SVGPoint topLeft = new SVGPoint(plot.left_px, plot.top_px);
		final Map<Scale, CoordinateTransformation> coordinates = new EnumMap<>(Scale.class);
		coordinates.put(Scale.LEFT, new CoordinateTransformation(topLeft, plot.width_px, plot.height_px, xRange, leftRange));
		coordinates.put(Scale.RIGHT, new CoordinateTransformation(topLeft, plot.width_px, plot.height_px, xRange, rightRange));

		final List<ColoredSerie> series = new ArrayList<>();
		final List<ColorHSL> palette = computeColors(m_series.size());
		for(Serie serie : m_series) {
			final ColorHSL color = m_colors.getOrDefault(serie.label, palette.get(series.size()));
			series.add(new ColoredSerie(serie, color, coordinates.get(serie.scale)));
		}
		drawGrid(result, plot, coordinates.get(hasLeftAxis ? Scale.LEFT : Scale.RIGHT), hasLeftAxis ? Scale.LEFT : Scale.RIGHT);
		if(areSeriesUnderAxes()) {
			drawSeries(result, series);
		}
		drawAxes(result, plot, xRange, leftRange, rightRange, hasLeftAxis, hasRightAxis);
		if(!areSeriesUnderAxes()) {
			drawSeries(result, series);
		}
		drawLegend(result, series, leftLegend, legendWidth_px, false, width_px);
		drawLegend(result, series, rightLegend, legendWidth_px, true, width_px);

		if(m_hovering) {
			addHovering(result, series, plot, width_px);
		}
		for(Drawing drawing : m_drawings) {
			if(hasPoints(drawing.scale)) {
				drawing.drawer.accept(result, coordinates.get(drawing.scale));
			}
		}
		return result;
	}

	List<ColorHSL> computeColors(int size) {
		return ChartStyle.computeColors(m_paletteStart, m_paletteEnd, size, getLighter_percent());
	}

	private static void checkPlotSize(int size_px, int width_px, int height_px) {
		if(size_px < MIN_PLOT_SIZE_px) {
			throw new UIConfigurationException("%dx%d pixels is too small for this chart", width_px, height_px);
		}
	}

	private boolean hasPoints(Scale scale) {
		return !getYValues(scale).isEmpty();
	}

	private Range computeYRange(Scale scale, int height_px) {
		if(m_yRanges.containsKey(scale)) {
			return m_yRanges.get(scale);
		}
		final Collection<Double> values = getYValues(scale);
		if(values.isEmpty()) {
			return new Range(0.0, 1.0);
		}
		Range range = CoordinateTransformation.getRange(values);
		if(m_scalesWithZero.contains(scale)) {
			range = CoordinateTransformation.getRange(range, 0.0);
		}
		return Axis.extendToLabels(widenIfEmpty(range, range.min() == 0.0 ? 1.0 : Math.abs(range.min()) / 10.0), height_px);
	}

	private Range computeXRange() {
		final Set<Double> values = new TreeSet<>();
		m_series.forEach(serie -> values.addAll(serie.points.keySet()));
		if(values.isEmpty()) {
			return new Range(0.0, 1.0);
		}
		final double oneMinute_ms = 60_000.0;
		return widenIfEmpty(CoordinateTransformation.getRange(values), isTime() ? oneMinute_ms : 1.0);
	}

	private static Range widenIfEmpty(Range range, double margin) {
		return range.min() < range.max() ? range : new Range(range.min() - margin, range.max() + margin);
	}

	private boolean isTime() {
		return Boolean.TRUE.equals(m_isTime);
	}

	private BiFunction<Double, Axis.GridFactor, String> getYAxisFormatter(Scale scale) {
		if(!hasPoints(scale) && !m_yRanges.containsKey(scale)) {
			return (y, gridFactor) -> "";
		}
		final Function<Double, String> formatter = m_yFormatters.get(scale);
		return formatter == null ? Axis::formatLabel : (y, gridFactor) -> formatter.apply(y);
	}

	private int computeYLabelsWidth_px(Scale scale, Range range, int height_px) {
		final int labelsWidth_px = Axis.computeYLabels(height_px, range, getYAxisFormatter(scale)).values().stream()
				.mapToInt(label -> ChartStyle.estimateWidth_px(label, AXIS_FONT_SIZE_em)).max().orElse(0);
		return MARGIN_px + labelsWidth_px + Y_LABEL_OFFSET_px;
	}

	/** Only one grid, even with two scales: two would not be readable. */
	private void drawGrid(SVG svg, Plot plot, CoordinateTransformation coordinates, Scale scale) {
		for(double y : Axis.computeYLabels(plot.height_px, coordinates.getYRange(), getYAxisFormatter(scale)).keySet()) {
			final long y_px = Math.round(coordinates.getPreciseY_px(y));
			if(y_px != plot.bottom_px()) {
				svg.add(new SVGLine(plot.left_px + 5, y_px, plot.right_px() - 5, y_px)).withStrokeColor(ChartStyle.GRID_COLOR);
			}
		}
	}

	private void drawAxes(SVG svg, Plot plot, Range xRange, Range leftRange, Range rightRange, boolean hasLeftAxis,
			boolean hasRightAxis) {
		final Color color = ChartStyle.SECONDARY_TEXT_COLOR;
		if(hasLeftAxis) {
			Axis.drawYAxisWithArrow(svg, leftRange, new SVGPoint(plot.left_px, plot.bottom_px()), plot.height_px, color,
					getYAxisFormatter(Scale.LEFT), SVGText.Anchor.END, AXIS_FONT_SIZE_em);
		}
		if(hasRightAxis) {
			Axis.drawYAxisWithArrow(svg, rightRange, new SVGPoint(plot.right_px(), plot.bottom_px()),
					plot.height_px, color, getYAxisFormatter(Scale.RIGHT), SVGText.Anchor.START, AXIS_FONT_SIZE_em);
		}
		Axis.drawXAxis(svg, computeXLabels(xRange, plot.width_px), new SVGPoint(plot.left_px, plot.bottom_px()), plot.width_px,
				X_LABELS_HEIGHT_px, color, hasRightAxis ? null : svg.addMarker(UIGraph.buildArrow(color)), AXIS_FONT_SIZE_em);
	}

	private Map<Integer, String> computeXLabels(Range xRange, int width_px) {
		if(m_series.stream().allMatch(serie -> serie.points.isEmpty())) {
			return Map.of();
		} else if(isTime()) {
			return Axis.computeXTimeLabels(width_px, new Axis.TimeRange(Axis.toTime(xRange.min()), Axis.toTime(xRange.max())));
		} else {
			return Axis.computeXLabels(width_px, xRange,
					m_xFormatter == null ? Axis::formatLabel : (x, gridFactor) -> m_xFormatter.apply(x));
		}
	}

	static SVGCircle createPoint(ColoredSerie serie, double x, double y) {
		final SVGCircle result = new SVGCircle(Math.round(serie.coordinates.getPreciseX_px(x)),
				Math.round(serie.coordinates.getPreciseY_px(y)), POINT_RADIUS_px);
		result.withFillColor(serie.color).withStrokeColor(Color.WHITE);
		return result;
	}

	private static int computeLegendItemWidth_px(Serie serie, int maxWidth_px) {
		return Math.min(maxWidth_px, LEGEND_MARK_WIDTH_px + MARK_LABEL_SPACE_px
				+ ChartStyle.estimateWidth_px(serie.label, LEGEND_FONT_SIZE_em) + LEGEND_SPACE_px);
	}

	private List<List<Serie>> computeLegendRows(Scale scale, int maxWidth_px) {
		final List<List<Serie>> result = new ArrayList<>();
		int rowWidth_px = 0;
		for(Serie serie : m_series) {
			if(serie.scale == scale) {
				final int itemWidth_px = computeLegendItemWidth_px(serie, maxWidth_px);
				if(result.isEmpty() || rowWidth_px + itemWidth_px > maxWidth_px) {
					result.add(new ArrayList<>());
					rowWidth_px = 0;
				}
				result.get(result.size() - 1).add(serie);
				rowWidth_px += itemWidth_px;
			}
		}
		return result;
	}

	/**
	 * The legend of each scale is on the same side as its axis.
	 */
	private static void drawLegend(SVG svg, List<ColoredSerie> series, List<List<Serie>> rows, int maxWidth_px, boolean alignRight,
			int width_px) {
		int y_px = MARGIN_px + LEGEND_ROW_HEIGHT_px / 2;
		for(List<Serie> row : rows) {
			final int rowWidth_px = row.stream().mapToInt(serie -> computeLegendItemWidth_px(serie, maxWidth_px)).sum() - LEGEND_SPACE_px;
			int x_px = alignRight ? width_px - MARGIN_px - rowWidth_px : MARGIN_px;
			for(Serie serie : row) {
				final int itemWidth_px = computeLegendItemWidth_px(serie, maxWidth_px);
				final ColorHSL color = series.stream().filter(item -> item.serie == serie).findFirst().orElseThrow().color;
				final int labelWidth_px = itemWidth_px - LEGEND_MARK_WIDTH_px - MARK_LABEL_SPACE_px - LEGEND_SPACE_px;
				svg.add(new SVGRectangle(x_px, y_px - LEGEND_MARK_HEIGHT_px / 2, LEGEND_MARK_WIDTH_px, LEGEND_MARK_HEIGHT_px)
						.withCornerRadius(2, 2)).withStrokeColor(null).withFillColor(color);
				svg.add(ChartStyle.createText(x_px + LEGEND_MARK_WIDTH_px + MARK_LABEL_SPACE_px, y_px,
						ChartStyle.shorten(serie.label, labelWidth_px, LEGEND_FONT_SIZE_em), SVGText.Anchor.START, LEGEND_FONT_SIZE_em,
						ChartStyle.TEXT_COLOR)).withTitle(serie.label);
				x_px += itemWidth_px;
			}
			y_px += LEGEND_ROW_HEIGHT_px;
		}
	}

	/**
	 * Splits the plot into vertical bands, one for each abscissa. When the points are too close to each other, some of them are skipped.
	 */
	private void addHovering(SVG svg, List<ColoredSerie> series, Plot plot, int width_px) {
		if(series.isEmpty()) {
			return;
		}
		final CoordinateTransformation coordinates = series.get(0).coordinates; // x is the same for both scales
		final TreeSet<Double> allX = new TreeSet<>();
		series.forEach(serie -> serie.serie.points.forEach((x, y) -> {
			if(y != null) {
				allX.add(x);
			}
		}));
		final List<Double> hoveredX = new ArrayList<>();
		for(double x : allX) {
			if(hoveredX.isEmpty() || coordinates.getPreciseX_px(x)
					- coordinates.getPreciseX_px(hoveredX.get(hoveredX.size() - 1)) >= MIN_HOVERING_WIDTH_px) {
				hoveredX.add(x);
			}
		}

		final Function<Double, String> xFormatter = computeTooltipXFormatter(allX);
		long start_px = plot.left_px;
		for(int i = 0; i < hoveredX.size(); i++) {
			final double x = hoveredX.get(i);
			final long end_px = i == hoveredX.size() - 1 ? plot.right_px()
					: Math.round((coordinates.getPreciseX_px(x) + coordinates.getPreciseX_px(hoveredX.get(i + 1))) / 2);
			final SVGRectangle area = new SVGRectangle(start_px, plot.top_px, end_px - start_px, plot.height_px);
			area.setTransparent();
			svg.addHoveringZone(area, createTooltip(series, x, xFormatter.apply(x), plot, width_px));
			start_px = end_px;
		}
	}

	private Function<Double, String> computeTooltipXFormatter(Collection<Double> allX) {
		if(!isTime()) {
			return m_xFormatter != null ? m_xFormatter : XYChartBuilder::formatNumber;
		}
		final List<LocalTime> times = allX.stream().map(x -> Axis.toTime(x).toLocalTime()).toList();
		final String pattern;
		if(times.stream().allMatch(LocalTime.MIDNIGHT::equals)) {
			pattern = "dd/MM/yyyy";
		} else if(times.stream().allMatch(time -> time.getSecond() == 0 && time.getNano() == 0)) {
			pattern = "dd/MM/yyyy HH:mm";
		} else if(times.stream().allMatch(time -> time.getNano() == 0)) {
			pattern = "dd/MM/yyyy HH:mm:ss";
		} else {
			pattern = "dd/MM/yyyy HH:mm:ss.SSS";
		}
		final DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);
		return x -> Axis.toTime(x).format(formatter);
	}

	/** Keeps 6 significant digits, or more when the number is large: the integer part and 2 decimals are never lost. */
	static String formatNumber(double value) {
		final BigDecimal exact = new BigDecimal(value);
		final int nbIntegerDigits = exact.precision() - exact.scale();
		return exact.setScale(Math.max(2, 6 - nbIntegerDigits), RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
	}

	private String formatY(Scale scale, double y) {
		final Function<Double, String> formatter = m_yFormatters.get(scale);
		return formatter != null ? formatter.apply(y)
				: formatNumber(y);
	}

	/** The order of the series in the tooltip. */
	List<ColoredSerie> sortForTooltip(List<ColoredSerie> series) {
		return series;
	}

	/**
	 * @return The label of the sum of all the values, or null if it must not be displayed in the tooltip.
	 */
	String getTotalLabel() {
		return null;
	}

	private SVGGroup createTooltip(List<ColoredSerie> series, double x, String title, Plot plot, int width_px) {
		final List<ColoredSerie> displayed = sortForTooltip(series).stream()
				.filter(serie -> serie.serie.points.get(x) != null).toList();
		final List<String> labels = new ArrayList<>();
		final List<String> values = new ArrayList<>();
		final int maxLabelWidth_px = width_px / 3;
		int contentWidth_px = ChartStyle.estimateWidth_px(title, TOOLTIP_FONT_SIZE_em);
		for(ColoredSerie serie : displayed) {
			labels.add(ChartStyle.shorten(serie.serie.label, maxLabelWidth_px, TOOLTIP_FONT_SIZE_em));
			values.add(formatY(serie.serie.scale, serie.serie.points.get(x)));
		}
		final String totalLabel = getTotalLabel();
		if(totalLabel != null) {
			labels.add(ChartStyle.shorten(totalLabel, maxLabelWidth_px, TOOLTIP_FONT_SIZE_em));
			values.add(formatY(Scale.LEFT, displayed.stream().mapToDouble(serie -> serie.serie.points.get(x)).sum()));
		}
		for(int i = 0; i < labels.size(); i++) {
			contentWidth_px = Math.max(contentWidth_px, LEGEND_MARK_WIDTH_px + MARK_LABEL_SPACE_px + LEGEND_SPACE_px
					+ ChartStyle.estimateWidth_px(labels.get(i), TOOLTIP_FONT_SIZE_em)
					+ ChartStyle.estimateWidth_px(values.get(i), TOOLTIP_FONT_SIZE_em));
		}

		final long x_px = Math.round(displayed.get(0).coordinates.getPreciseX_px(x));
		final int boxWidth_px = contentWidth_px + 2 * TOOLTIP_PADDING_px;
		final int boxHeight_px = (labels.size() + 1) * TOOLTIP_ROW_HEIGHT_px + TOOLTIP_PADDING_px;
		final boolean fitsOnRight = x_px + TOOLTIP_DISTANCE_px + boxWidth_px <= width_px;
		final long boxX_px = fitsOnRight ? x_px + TOOLTIP_DISTANCE_px : Math.max(0, x_px - TOOLTIP_DISTANCE_px - boxWidth_px);

		final SVGGroup result = new SVGGroup();
		result.add(new SVGLine(x_px, plot.top_px, x_px, plot.bottom_px())).withStrokeColor(ChartStyle.SECONDARY_TEXT_COLOR)
				.withStrokeDashArray(3, 3);
		displayed.forEach(serie -> result.add(createPoint(serie, x, getDrawnY(serie.serie, x))));
		result.add(new SVGRectangle(boxX_px, plot.top_px, boxWidth_px, boxHeight_px).withCornerRadius(4, 4))
				.withFillColor(Color.WHITE).withFillOpacity(0.95)
				.withStrokeColor(ChartStyle.GRID_COLOR);

		int y_px = plot.top_px + TOOLTIP_PADDING_px / 2 + TOOLTIP_ROW_HEIGHT_px / 2;
		final long left_px = boxX_px + TOOLTIP_PADDING_px;
		result.add(ChartStyle.createText(left_px, y_px, title, SVGText.Anchor.START, TOOLTIP_FONT_SIZE_em,
				ChartStyle.SECONDARY_TEXT_COLOR));
		for(int i = 0; i < labels.size(); i++) {
			y_px += TOOLTIP_ROW_HEIGHT_px;
			if(i < displayed.size()) {
				result.add(new SVGRectangle(left_px, y_px - LEGEND_MARK_HEIGHT_px / 2, LEGEND_MARK_WIDTH_px, LEGEND_MARK_HEIGHT_px)
						.withCornerRadius(2, 2)).withStrokeColor(null).withFillColor(displayed.get(i).color);
			} else { // Total
				final int lineY_px = y_px - TOOLTIP_ROW_HEIGHT_px / 2;
				result.add(new SVGLine(left_px, lineY_px, left_px + contentWidth_px, lineY_px)).withStrokeColor(ChartStyle.GRID_COLOR);
			}
			result.add(ChartStyle.createText(left_px + LEGEND_MARK_WIDTH_px + MARK_LABEL_SPACE_px, y_px, labels.get(i),
					SVGText.Anchor.START, TOOLTIP_FONT_SIZE_em, ChartStyle.TEXT_COLOR));
			result.add(ChartStyle.createText(boxX_px + boxWidth_px - TOOLTIP_PADDING_px, y_px, values.get(i), SVGText.Anchor.END,
					TOOLTIP_FONT_SIZE_em, ChartStyle.TEXT_COLOR));
		}
		return result;
	}
}
