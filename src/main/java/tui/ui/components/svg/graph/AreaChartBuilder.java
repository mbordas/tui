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
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGPath;
import tui.ui.components.svg.graph.LineChartBuilder.Scale;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds an {@link SVG} that displays stacked areas with their axes and legend. The first serie is at the bottom, the top of the last one is
 * the sum of all the values. The x-axis contains either numbers or times.
 * <p>
 * Values must be positive or zero. When a serie has no value for the x of another one, it counts as zero in the stack.
 * <p>
 * Use {@link #withDrawing(BiConsumer)} to complete the chart with any SVG component.
 */
public class AreaChartBuilder extends ContinuousXYChartBuilder<AreaChartBuilder> {

	/** Same as the slices of the {@link PieChartBuilder}: neighbours have to be told apart. */
	private static final int LIGHTER_AREAS_percent = 45;

	private String m_totalLabel = "Total";

	/**
	 * Sets how the values are written, for example to add a unit.
	 */
	public AreaChartBuilder withYFormatter(@NotNull Function<Double, String> formatter) {
		m_yFormatters.put(Scale.LEFT, formatter);
		return this;
	}

	/**
	 * Extends the y-axis down to 0. By default, it starts close to the lowest value of the first serie, whose area is then truncated.
	 */
	public AreaChartBuilder withZero() {
		m_scalesWithZero.add(Scale.LEFT);
		return this;
	}

	/**
	 * Sets the label of the sum, which is displayed when hovering a chart with many series.
	 */
	public AreaChartBuilder withTotalLabel(@NotNull String label) {
		m_totalLabel = label;
		return this;
	}

	@Override
	AreaChartBuilder self() {
		return this;
	}

	@Override
	int getLighter_percent() {
		return LIGHTER_AREAS_percent;
	}

	@Override
	void checkPoint(String label, double x, Double y) {
		super.checkPoint(label, x, y);
		if(y != null && y < 0.0) {
			throw new UIConfigurationException("Negative values can't be stacked: '%s' x=%s y=%s", label, x, y);
		}
	}

	@Override
	Collection<Double> getYValues(Scale scale) {
		final Collection<Double> result = new ArrayList<>();
		if(scale == Scale.LEFT && m_series.stream().flatMap(serie -> serie.points().values().stream()).anyMatch(Objects::nonNull)) {
			for(double x : getAllX()) {
				double sum = 0.0;
				for(Serie serie : m_series) {
					sum += getValue(serie, x);
					result.add(sum);
				}
			}
		}
		return result;
	}

	private Collection<Double> getAllX() {
		final Collection<Double> result = new TreeSet<>();
		m_series.forEach(serie -> result.addAll(serie.points().keySet()));
		return result;
	}

	private static double getValue(Serie serie, double x) {
		final Double value = serie.points().get(x);
		return value == null ? 0.0 : value;
	}

	@Override
	double getDrawnY(Serie serie, double x) {
		double result = 0.0;
		for(Serie stacked : m_series) {
			result += getValue(stacked, x);
			if(stacked == serie) {
				break;
			}
		}
		return result;
	}

	@Override
	boolean areSeriesUnderAxes() {
		return true;
	}

	@Override
	void drawSeries(SVG svg, List<ColoredSerie> series) {
		if(getYValues(Scale.LEFT).isEmpty()) {
			return;
		}
		final List<Double> allX = List.copyOf(getAllX());
		if(allX.size() == 1) { // An area without any width would not be visible
			series.forEach(serie -> svg.add(createPoint(serie, allX.get(0), getDrawnY(serie.serie(), allX.get(0)))));
			return;
		}

		final CoordinateTransformation coordinates = series.get(0).coordinates();
		final double bottomY = coordinates.getYRange().min();
		final List<SVGPath> separators = new ArrayList<>();
		for(int i = 0; i < series.size(); i++) {
			final Serie serie = series.get(i).serie();
			final SVGPath area = createTopLine(serie, allX, coordinates);
			for(int j = allX.size() - 1; j >= 0; j--) {
				final double x = allX.get(j);
				final double y = i == 0 ? bottomY : getDrawnY(series.get(i - 1).serie(), x);
				if(i > 0 || j == 0 || j == allX.size() - 1) { // The bottom of the first area is a straight line
					area.lineAbsolute(coordinates.getPreciseX_px(x), coordinates.getPreciseY_px(y));
				}
			}
			svg.add(area.close()).withFillColor(series.get(i).color()).withStrokeColor(null);
			if(i < series.size() - 1) {
				separators.add(createTopLine(serie, allX, coordinates));
			}
		}
		separators.forEach(separator -> svg.add(separator).withNoFillColor().withStrokeColor(Color.WHITE));
	}

	private SVGPath createTopLine(Serie serie, List<Double> allX, CoordinateTransformation coordinates) {
		SVGPath result = null;
		for(double x : allX) {
			final double x_px = coordinates.getPreciseX_px(x);
			final double y_px = coordinates.getPreciseY_px(getDrawnY(serie, x));
			if(result == null) {
				result = new SVGPath(x_px, y_px);
			} else {
				result.lineAbsolute(x_px, y_px);
			}
		}
		return result;
	}

	/** Same order as the areas, from top to bottom. */
	@Override
	List<ColoredSerie> sortForTooltip(List<ColoredSerie> series) {
		final List<ColoredSerie> result = new ArrayList<>(series);
		Collections.reverse(result);
		return result;
	}

	@Override
	String getTotalLabel() {
		return m_series.size() > 1 ? m_totalLabel : null;
	}
}
