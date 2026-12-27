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

import org.junit.Test;
import tui.ui.UIConfigurationException;
import tui.ui.components.svg.CoordinateTransformation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class AreaChartBuilderTest {

	private static AreaChartBuilder createChart() {
		return new AreaChartBuilder()
				.addSerie("bottom", Map.of(0.0, 50.0, 1.0, 60.0))
				.addSerie("top", Map.of(0.0, 20.0, 1.0, 40.0));
	}

	private static String toHTML(AreaChartBuilder builder) {
		return builder.toSVG(600, 300).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(Pattern.quote(searched), -1).length - 1;
	}

	private static CoordinateTransformation getCoordinates(AreaChartBuilder builder) {
		final List<CoordinateTransformation> result = new ArrayList<>();
		builder.withDrawing((svg, coordinates) -> result.add(coordinates)).toSVG(600, 300);
		return result.get(0);
	}

	@Test
	public void valuesAreStacked() {
		final CoordinateTransformation coordinates = getCoordinates(createChart());
		final String html = toHTML(createChart());

		assertEquals(100.0, coordinates.getYRange().max(), 1e-9);
		final double x0 = coordinates.getPreciseX_px(0.0);
		final double x1 = coordinates.getPreciseX_px(1.0);
		assertTrue(html, html.contains(String.format(Locale.US, "d=\"M%.2f,%.2f L%.2f,%.2f L%.2f,%.2f L%.2f,%.2f Z\"",
				x0, coordinates.getPreciseY_px(70.0), x1, coordinates.getPreciseY_px(100.0),
				x1, coordinates.getPreciseY_px(60.0), x0, coordinates.getPreciseY_px(50.0))));
	}

	@Test
	public void withZero() {
		assertEquals(50.0, getCoordinates(createChart()).getYRange().min(), 1e-9);
		assertEquals(0.0, getCoordinates(createChart().withZero()).getYRange().min(), 0.0);
		assertEquals(100.0, getCoordinates(createChart().withZero()).getYRange().max(), 1e-9);
	}

	@Test
	public void tooltipDisplaysTheTotalOfManySeries() {
		final String html = toHTML(new AreaChartBuilder()
				.addSerie("bottom", Map.of(0.0, 51.0, 1.0, 60.0))
				.addSerie("top", Map.of(0.0, 22.0, 1.0, 40.0))
				.withYFormatter(y -> String.format("%.0f kWh", y))
				.withTotalLabel("Sum"));
		assertEquals(2, count(html, ">Sum<")); // one tooltip by abscissa
		assertEquals(1, count(html, ">73 kWh<")); // 51 + 22
		// Same order as the areas, then the total
		assertTrue(html.lastIndexOf(">top<") < html.lastIndexOf(">bottom<"));
		assertTrue(html.lastIndexOf(">bottom<") < html.lastIndexOf(">Sum<"));

		assertEquals(0, count(toHTML(new AreaChartBuilder().addSerie("alone", Map.of(0.0, 1.0, 1.0, 2.0))), ">Total<"));
	}

	@Test
	public void missingValueCountsAsZero() {
		final AreaChartBuilder builder = new AreaChartBuilder()
				.addSerie("a", Map.of(0.0, 10.0, 1.0, 10.0, 2.0, 10.0))
				.addSerie("b", Map.of(0.0, 5.0, 2.0, 5.0));
		final CoordinateTransformation coordinates = getCoordinates(builder);
		assertTrue(toHTML(builder).contains(String.format(Locale.US, "M%.2f,%.2f L%.2f,%.2f L%.2f,%.2f",
				coordinates.getPreciseX_px(0.0), coordinates.getPreciseY_px(15.0),
				coordinates.getPreciseX_px(1.0), coordinates.getPreciseY_px(10.0),
				coordinates.getPreciseX_px(2.0), coordinates.getPreciseY_px(15.0))));
	}

	@Test
	public void timeSeries() {
		final LocalDateTime start = LocalDateTime.of(2026, 3, 1, 0, 0);
		final String html = toHTML(new AreaChartBuilder().addTimeSerie("a", Map.of(start, 1.0, start.plusDays(1), 3.0)));
		assertTrue(html, html.contains(">02/03/2026<"));
	}

	@Test
	public void noDataOrSinglePoint() {
		assertFalse(toHTML(new AreaChartBuilder()).contains("NaN"));
		assertFalse(toHTML(new AreaChartBuilder().addSerie("a", Map.of())).contains("NaN"));
		final String html = toHTML(new AreaChartBuilder().addSerie("a", Map.of(1.0, 5.0)).withHovering(false));
		assertFalse(html, html.contains("NaN"));
		assertEquals(1, count(html, "<circle"));
	}

	@Test
	public void badParameters() {
		assertThrows(UIConfigurationException.class, () -> new AreaChartBuilder().addSerie("a", Map.of(0.0, -1.0)));
		assertThrows(UIConfigurationException.class, () -> new AreaChartBuilder().addSerie("a", Map.of(0.0, Double.NaN)));
		assertThrows(UIConfigurationException.class, () -> createChart().addSerie("top", Map.of()));
	}

	@Test
	public void numbersKeepTheirIntegerPart() {
		assertEquals("0.3", XYChartBuilder.formatNumber(0.1 + 0.2));
		assertEquals("1234567.89", XYChartBuilder.formatNumber(1234567.89));
		assertEquals("0.00123457", XYChartBuilder.formatNumber(0.00123456789));
		assertEquals("0", XYChartBuilder.formatNumber(0.0));
		assertEquals("1200", XYChartBuilder.formatNumber(1200.0));
	}
}
