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

import java.awt.*;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds an {@link SVG} that displays curves with their axes and legend. Each curve is drawn on one of two scales: {@link Scale#LEFT} (by
 * default) or {@link Scale#RIGHT}, which have their own y-axis. The x-axis is common, it contains either numbers or times. A null value
 * interrupts the curve.
 * <p>
 * Use {@link #withDrawing(BiConsumer)} to complete the chart with any SVG component.
 */
public class LineChartBuilder extends ContinuousXYChartBuilder<LineChartBuilder> {

	public enum Scale {LEFT, RIGHT}

	private static final int LIGHTER_LINES_percent = 35;
	private static final int LINE_WIDTH_px = 2;

	public LineChartBuilder addSerie(@NotNull String label, @NotNull Map<Double, Double> points, @NotNull Scale scale) {
		return addSerieOnScale(label, points, scale);
	}

	public LineChartBuilder addTimeSerie(@NotNull String label, @NotNull Map<LocalDateTime, Double> points, @NotNull Scale scale) {
		return addTimeSerieOnScale(label, points, scale);
	}

	/**
	 * Same as {@link #withDrawing(BiConsumer)}, with the coordinates of the given scale.
	 */
	public LineChartBuilder withDrawing(@NotNull Scale scale, @NotNull BiConsumer<SVG, CoordinateTransformation> drawer) {
		return withDrawingOnScale(scale, drawer);
	}

	/**
	 * Sets how the values of one scale are written, for example to add a unit.
	 */
	public LineChartBuilder withYFormatter(@NotNull Scale scale, @NotNull Function<Double, String> formatter) {
		m_yFormatters.put(scale, formatter);
		return this;
	}

	/**
	 * Sets the values at both ends of one y-axis. By default, they are computed from the points. The points that are out of this range are
	 * drawn outside of the axes.
	 */
	public LineChartBuilder withYRange(@NotNull Scale scale, double min, double max) {
		if(!(min < max) || !Double.isFinite(max - min)) {
			throw new UIConfigurationException("Bad range: [%s, %s]", min, max);
		}
		m_yRanges.put(scale, new Range(min, max));
		return this;
	}

	/**
	 * Extends the computed range of the given scales so that the value 0 is displayed. It has no effect on a scale whose range is set by
	 * {@link #withYRange(Scale, double, double)}.
	 */
	public LineChartBuilder withZero(@NotNull Scale... scales) {
		m_scalesWithZero.addAll(List.of(scales));
		return this;
	}

	@Override
	LineChartBuilder self() {
		return this;
	}

	@Override
	int getLighter_percent() {
		return LIGHTER_LINES_percent;
	}

	@Override
	Collection<Double> getYValues(Scale scale) {
		return m_series.stream().filter(serie -> serie.scale() == scale)
				.flatMap(serie -> serie.points().values().stream()).filter(Objects::nonNull).toList();
	}

	@Override
	double getDrawnY(Serie serie, double x) {
		return serie.points().get(x);
	}

	@Override
	boolean areSeriesUnderAxes() {
		return false;
	}

	@Override
	void drawSeries(SVG svg, List<ColoredSerie> series) {
		series.forEach(serie -> drawCurve(svg, serie));
	}

	static void drawCurve(SVG svg, ColoredSerie serie) {
		drawCurve(svg, serie, serie.color().toRGB(), LINE_WIDTH_px);
	}

	static void drawCurve(SVG svg, ColoredSerie serie, Color color, int lineWidth_px) {
		SVGPath path = null;
		Map.Entry<Double, Double> start = null;
		for(Map.Entry<Double, Double> point : serie.serie().points().entrySet()) {
			if(point.getValue() == null) {
				drawIfAlone(svg, serie, start, path);
				start = null;
				path = null;
				continue;
			}
			final double x_px = serie.coordinates().getPreciseX_px(point.getKey());
			final double y_px = serie.coordinates().getPreciseY_px(point.getValue());
			if(start == null) {
				start = point;
			} else {
				if(path == null) {
					path = new SVGPath(serie.coordinates().getPreciseX_px(start.getKey()),
							serie.coordinates().getPreciseY_px(start.getValue()));
					svg.add(path).withNoFillColor()
							.withStrokeColor(color)
							.withStrokeWidth(lineWidth_px);
				}
				path.lineAbsolute(x_px, y_px);
			}
		}
		drawIfAlone(svg, serie, start, path);
	}

	/** Without any neighbour, a point doesn't make a line and would not be visible. */
	private static void drawIfAlone(SVG svg, ColoredSerie serie, Map.Entry<Double, Double> start, SVGPath path) {
		if(start != null && path == null) {
			svg.add(createPoint(serie, start.getKey(), start.getValue()));
		}
	}
}
