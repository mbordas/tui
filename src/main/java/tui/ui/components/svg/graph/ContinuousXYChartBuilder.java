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
import tui.ui.components.svg.graph.LineChartBuilder.Scale;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * The charts whose x-axis contains either numbers or times.
 *
 * @param <B> The class of the builder, so that the calls can be chained.
 */
abstract class ContinuousXYChartBuilder<B extends ContinuousXYChartBuilder<B>> extends XYChartBuilder<B> {

	private Function<Double, String> m_xFormatter = null;
	private Boolean m_isTime = null;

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
		setTime(label, false);
		return addSerie(new Serie(label, scale, new TreeMap<>(points)));
	}

	B addTimeSerieOnScale(String label, Map<LocalDateTime, Double> points, Scale scale) {
		final TreeMap<Double, Double> converted = new TreeMap<>();
		points.forEach((time, y) -> converted.put(Axis.toX_ms(time), y));
		setTime(label, true);
		return addSerie(new Serie(label, scale, converted));
	}

	private void setTime(String label, boolean isTime) {
		if(m_isTime != null && m_isTime != isTime) {
			throw new UIConfigurationException("Numbers and times can't be mixed on the x-axis: '%s'", label);
		}
		m_isTime = isTime;
	}

	private boolean isTime() {
		return Boolean.TRUE.equals(m_isTime);
	}

	/**
	 * Sets how the numbers of the x-axis are written. It has no effect on times.
	 */
	public B withXFormatter(@NotNull Function<Double, String> formatter) {
		m_xFormatter = formatter;
		return self();
	}

	@Override
	Range computeXRange() {
		final Set<Double> values = new TreeSet<>();
		m_series.forEach(serie -> values.addAll(serie.points().keySet()));
		if(values.isEmpty()) {
			return new Range(0.0, 1.0);
		}
		final double oneMinute_ms = 60_000.0;
		return widenIfEmpty(CoordinateTransformation.getRange(values), isTime() ? oneMinute_ms : 1.0);
	}

	@Override
	Map<Integer, String> computeXLabels(Range xRange, int width_px) {
		if(m_series.stream().allMatch(serie -> serie.points().isEmpty())) {
			return Map.of();
		} else if(isTime()) {
			return Axis.computeXTimeLabels(width_px, new Axis.TimeRange(Axis.toTime(xRange.min()), Axis.toTime(xRange.max())));
		} else {
			return Axis.computeXLabels(width_px, xRange,
					m_xFormatter == null ? Axis::formatLabel : (x, gridFactor) -> m_xFormatter.apply(x));
		}
	}

	@Override
	Function<Double, String> computeTooltipXFormatter(Collection<Double> allX) {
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
}
