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
import tui.ui.components.svg.graph.LineChartBuilder.Scale;
import tui.ui.components.svg.graph.UIGraph.Point;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds an {@link SVG} that displays series of independent points with their axes and legend, to show how two quantities are related. Many
 * points can have the same abscissa. Each serie is drawn on one of two scales: {@link Scale#LEFT} (by default) or {@link Scale#RIGHT}, which
 * have their own y-axis.
 * <p>
 * The points are translucent, so that the areas where they overlap are darker.
 * <p>
 * Use {@link #withDrawing(BiConsumer)} to complete the chart with any SVG component.
 */
public class ScatterPlotBuilder extends XYChartBuilder<ScatterPlotBuilder> {

	/** Same as the lines: translucent points would be too pale with a lighter color. */
	private static final int LIGHTER_POINTS_percent = 35;
	private static final int DEFAULT_POINT_RADIUS_px = 4;
	private static final double POINT_OPACITY = 0.8;
	private static final int MAX_HOVERING_RADIUS_px = 10;
	/** Space on both sides of the points, compared to the width of their range. */
	private static final double X_MARGIN_RATIO = 0.03;

	private final Map<String, List<Point>> m_pointsBySerie = new LinkedHashMap<>();
	private int m_pointRadius_px = DEFAULT_POINT_RADIUS_px;
	private Range m_xRange = null;
	private Function<Double, String> m_xFormatter = null;
	private Function<Point, String> m_pointFormatter = null;

	private record PlacedPoint(ColoredSerie serie, Point point, long x_px, long y_px) {
		double getDistance_px(PlacedPoint other) {
			return Math.hypot(x_px - other.x_px, y_px - other.y_px);
		}
	}

	/**
	 * Adds points on the left scale.
	 *
	 * @param points Their label is displayed when hovering, it may be null.
	 */
	public ScatterPlotBuilder addSerie(@NotNull String label, @NotNull Collection<Point> points) {
		return addSerie(label, points, Scale.LEFT);
	}

	/**
	 * Adds points on the given scale.
	 *
	 * @param points Their label is displayed when hovering, it may be null.
	 */
	public ScatterPlotBuilder addSerie(@NotNull String label, @NotNull Collection<Point> points, @NotNull Scale scale) {
		points.forEach(point -> checkPoint(label, point.x(), point.y()));
		addSerie(new Serie(label, scale, new TreeMap<>())); // Only one point by abscissa is possible there: they are kept apart
		m_pointsBySerie.put(label, List.copyOf(points));
		return this;
	}

	/**
	 * Same as {@link #withDrawing(BiConsumer)}, with the coordinates of the given scale.
	 */
	public ScatterPlotBuilder withDrawing(@NotNull Scale scale, @NotNull BiConsumer<SVG, CoordinateTransformation> drawer) {
		return withDrawingOnScale(scale, drawer);
	}

	/**
	 * Sets the radius of the points, for example to make them smaller when they are numerous.
	 */
	public ScatterPlotBuilder withPointRadius(int radius_px) {
		if(radius_px < 1) {
			throw new UIConfigurationException("Bad radius for the points: %d", radius_px);
		}
		m_pointRadius_px = radius_px;
		return this;
	}

	/**
	 * Sets how the numbers of the x-axis are written, for example to add a unit.
	 */
	public ScatterPlotBuilder withXFormatter(@NotNull Function<Double, String> formatter) {
		m_xFormatter = formatter;
		return this;
	}

	/**
	 * Sets how the values of one scale are written, for example to add a unit.
	 */
	public ScatterPlotBuilder withYFormatter(@NotNull Scale scale, @NotNull Function<Double, String> formatter) {
		m_yFormatters.put(scale, formatter);
		return this;
	}

	/**
	 * Sets how the coordinates of a point are written when hovering. By default, they are written like on the axes and separated by a comma.
	 */
	public ScatterPlotBuilder withPointFormatter(@NotNull Function<Point, String> formatter) {
		m_pointFormatter = formatter;
		return this;
	}

	/**
	 * Sets the values at both ends of the x-axis. By default, they are computed from the points. The points that are out of this range are
	 * drawn outside of the axes.
	 */
	public ScatterPlotBuilder withXRange(double min, double max) {
		m_xRange = createRange(min, max);
		return this;
	}

	/**
	 * Sets the values at both ends of one y-axis. By default, they are computed from the points. The points that are out of this range are
	 * drawn outside of the axes.
	 */
	public ScatterPlotBuilder withYRange(@NotNull Scale scale, double min, double max) {
		m_yRanges.put(scale, createRange(min, max));
		return this;
	}

	private static Range createRange(double min, double max) {
		if(!(min < max) || !Double.isFinite(max - min)) {
			throw new UIConfigurationException("Bad range: [%s, %s]", min, max);
		}
		return new Range(min, max);
	}

	/**
	 * Extends the computed range of the given scales so that the value 0 is displayed. It has no effect on a scale whose range is set by
	 * {@link #withYRange(Scale, double, double)}.
	 */
	public ScatterPlotBuilder withZero(@NotNull Scale... scales) {
		m_scalesWithZero.addAll(List.of(scales));
		return this;
	}

	@Override
	ScatterPlotBuilder self() {
		return this;
	}

	@Override
	int getLighter_percent() {
		return LIGHTER_POINTS_percent;
	}

	@Override
	Collection<Double> getYValues(Scale scale) {
		return m_series.stream().filter(serie -> serie.scale() == scale)
				.flatMap(serie -> m_pointsBySerie.get(serie.label()).stream()).map(Point::y).toList();
	}

	@Override
	double getDrawnY(Serie serie, double x) {
		throw new UnsupportedOperationException("There may be many points for this x");
	}

	/** With a margin, so that no point is drawn over the y-axes. But it doesn't add negative values when there is none. */
	@Override
	Range computeXRange() {
		if(m_xRange != null) {
			return m_xRange;
		}
		final List<Double> allX = m_pointsBySerie.values().stream().flatMap(List::stream).map(Point::x).toList();
		if(allX.isEmpty()) {
			return new Range(0.0, 1.0);
		}
		final Range range = CoordinateTransformation.getRange(allX);
		if(range.min() == range.max()) {
			return widenIfEmpty(range, range.min() == 0.0 ? 1.0 : Math.abs(range.min()) / 10.0);
		}
		final double margin = X_MARGIN_RATIO * (range.max() - range.min());
		return new Range(range.min() >= 0.0 ? Math.max(0.0, range.min() - margin) : range.min() - margin,
				range.max() <= 0.0 ? Math.min(0.0, range.max() + margin) : range.max() + margin);
	}

	@Override
	Map<Integer, String> computeXLabels(Range xRange, int width_px) {
		if(m_xRange == null && m_pointsBySerie.values().stream().allMatch(List::isEmpty)) {
			return Map.of();
		}
		return Axis.computeXLabels(width_px, xRange, m_xFormatter == null ? Axis::formatLabel : (x, gridFactor) -> m_xFormatter.apply(x));
	}

	@Override
	Function<Double, String> computeTooltipXFormatter(Collection<Double> allX) {
		return m_xFormatter != null ? m_xFormatter : XYChartBuilder::formatNumber;
	}

	@Override
	boolean areSeriesUnderAxes() {
		return false;
	}

	private List<PlacedPoint> placePoints(List<ColoredSerie> series) {
		final List<PlacedPoint> result = new ArrayList<>();
		for(ColoredSerie serie : series) {
			for(Point point : m_pointsBySerie.get(serie.serie().label())) {
				result.add(new PlacedPoint(serie, point, serie.coordinates().getX_px(point.x()),
						serie.coordinates().getY_px(point.y())));
			}
		}
		return result;
	}

	@Override
	void drawSeries(SVG svg, List<ColoredSerie> series) {
		for(PlacedPoint placed : placePoints(series)) {
			svg.add(new SVGCircle(placed.x_px, placed.y_px, m_pointRadius_px))
					.withFillColor(placed.serie.color()).withFillOpacity(POINT_OPACITY)
					.withStrokeColor(Color.WHITE);
		}
	}

	/**
	 * Each point reacts to the mouse. The area around it is larger than the point, unless another one is close.
	 */
	@Override
	void addHovering(SVG svg, List<ColoredSerie> series, Plot plot, int width_px) {
		final List<PlacedPoint> points = placePoints(series);
		final Map<PlacedPoint, Long> radiuses_px = computeHoveringRadiuses_px(points);
		final Function<Double, String> xFormatter = computeTooltipXFormatter(List.of());
		for(PlacedPoint placed : points) {
			final Point point = placed.point;
			final String serieLabel = placed.serie.serie().label();
			final String title = point.label() == null ? serieLabel : serieLabel + " \u203a " + point.label();
			final String text = m_pointFormatter != null ? m_pointFormatter.apply(point)
					: xFormatter.apply(point.x()) + ", " + formatY(placed.serie.serie().scale(), point.y());

			final SVGGroup highlight = new SVGGroup();
			highlight.add(new SVGCircle(placed.x_px, placed.y_px, m_pointRadius_px + 1)).withFillColor(placed.serie.color())
					.withStrokeColor(ChartStyle.TEXT_COLOR).withStrokeWidth(2);
			ChartStyle.addTooltip(highlight, placed.x_px, placed.y_px - m_pointRadius_px, title, text, width_px);
			svg.addHoveringZone(new SVGCircle(placed.x_px, placed.y_px, radiuses_px.get(placed)).setTransparent(), highlight);
		}
	}

	/**
	 * The areas of two points don't overlap, otherwise the last one would hide the other.
	 */
	private Map<PlacedPoint, Long> computeHoveringRadiuses_px(List<PlacedPoint> points) {
		final int max_px = Math.max(MAX_HOVERING_RADIUS_px, m_pointRadius_px);
		final List<PlacedPoint> sorted = points.stream().sorted(Comparator.comparingLong(PlacedPoint::x_px)).toList();
		final double[] closest_px = new double[sorted.size()];
		Arrays.fill(closest_px, 2.0 * max_px);
		for(int i = 0; i < sorted.size(); i++) {
			for(int j = i + 1; j < sorted.size() && sorted.get(j).x_px - sorted.get(i).x_px < 2 * max_px; j++) {
				final double distance_px = sorted.get(i).getDistance_px(sorted.get(j));
				if(distance_px > 0.0) { // Otherwise only the last one is accessible, whatever the radius
					closest_px[i] = Math.min(closest_px[i], distance_px);
					closest_px[j] = Math.min(closest_px[j], distance_px);
				}
			}
		}
		final Map<PlacedPoint, Long> result = new IdentityHashMap<>();
		for(int i = 0; i < closest_px.length; i++) {
			result.put(sorted.get(i), Math.max(1L, (long) (closest_px[i] / 2)));
		}
		return result;
	}
}
