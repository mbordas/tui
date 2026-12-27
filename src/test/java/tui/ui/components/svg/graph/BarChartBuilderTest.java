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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class BarChartBuilderTest {

	private static BarChartBuilder createChart() {
		return new BarChartBuilder()
				.addSerie("2025", Map.of("Q1", 50.0, "Q2", 80.0))
				.addSerie("2026", Map.of("Q1", 60.0, "Q2", 100.0))
				.withCategories("Q1", "Q2");
	}

	private static String toHTML(BarChartBuilder builder) {
		return builder.toSVG(600, 300).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(Pattern.quote(searched), -1).length - 1;
	}

	private static CoordinateTransformation getCoordinates(BarChartBuilder builder) {
		final List<CoordinateTransformation> result = new ArrayList<>();
		builder.withDrawing((svg, coordinates) -> result.add(coordinates)).toSVG(600, 300);
		return result.get(0);
	}

	private static int countBars(BarChartBuilder builder) {
		return count(toHTML(builder.withHovering(false)), " Z\"");
	}

	@Test
	public void barsStartFromZeroAndAreSideBySide() {
		final CoordinateTransformation coordinates = getCoordinates(createChart());
		assertEquals(0.0, coordinates.getYRange().min(), 0.0);
		assertEquals(100.0, coordinates.getYRange().max(), 1e-9);
		assertEquals(-0.5, coordinates.getXRange().min(), 0.0);
		assertEquals(1.5, coordinates.getXRange().max(), 0.0);

		final String html = toHTML(createChart());
		assertEquals(4, countBars(createChart()));
		// Two bars of 48 px (with 2 px between them) around the center of the first category
		final double center_px = coordinates.getPreciseX_px(0.0);
		final double zero_px = coordinates.getPreciseY_px(0.0);
		assertTrue(html, html.contains(String.format(Locale.US, "d=\"M%.2f,%.2f L%.2f,%.2f", center_px - 47, zero_px,
				center_px - 47, coordinates.getPreciseY_px(50.0) + 3)));
		assertTrue(html, html.contains(String.format(Locale.US, "d=\"M%.2f,%.2f L%.2f,%.2f", center_px + 1, zero_px,
				center_px + 1, coordinates.getPreciseY_px(60.0) + 3)));
	}

	@Test
	public void negativeValues() {
		final CoordinateTransformation coordinates = getCoordinates(new BarChartBuilder().addSerie("a", Map.of("x", -30.0)));
		assertEquals(0.0, coordinates.getYRange().max(), 0.0);
		assertEquals(-30.0, coordinates.getYRange().min(), 1e-9);
	}

	@Test
	public void stacking() {
		final CoordinateTransformation coordinates = getCoordinates(createChart().withStacking());
		assertEquals(0.0, coordinates.getYRange().min(), 0.0);
		assertTrue(coordinates.getYRange().max() >= 180.0); // 80 + 100

		// In Q1, the second bar starts at the end of the first one, on the same abscissa
		final String html = toHTML(createChart().withStacking());
		final double left_px = coordinates.getPreciseX_px(0.0) - 24;
		assertTrue(html, html.contains(String.format(Locale.US, "d=\"M%.2f,%.2f L%.2f,%.2f A0.00", left_px, coordinates.getPreciseY_px(0.0),
				left_px, coordinates.getPreciseY_px(50.0))));
		assertTrue(html, html.contains(String.format(Locale.US, "d=\"M%.2f,%.2f L%.2f,%.2f A3.00", left_px, coordinates.getPreciseY_px(50.0),
				left_px, coordinates.getPreciseY_px(110.0) + 3)));
		assertEquals(4, countBars(createChart().withStacking()));
	}

	@Test
	public void negativeValuesAreStackedDownwards() {
		final CoordinateTransformation coordinates = getCoordinates(new BarChartBuilder().withStacking()
				.addSerie("a", Map.of("x", 30.0))
				.addSerie("b", Map.of("x", -10.0))
				.addSerie("c", Map.of("x", 20.0))
				.addSerie("d", Map.of("x", -20.0)));
		assertEquals(50.0, coordinates.getYRange().max(), 1e-9);
		assertEquals(-30.0, coordinates.getYRange().min(), 1e-9);
	}

	@Test
	public void tooltipDisplaysTheTotalOfStackedBars() {
		final String html = toHTML(createChart().withStacking().withTotalLabel("Sum").withYFormatter(y -> String.format(Locale.US, "%.1f k", y)));
		assertEquals(2, count(html, ">Sum<")); // one tooltip by category
		assertTrue(html, html.indexOf(">110.0 k<", html.indexOf(">Sum<")) > 0); // 50 + 60
		assertTrue(html.lastIndexOf(">2026<") < html.lastIndexOf(">2025<"));
		assertTrue(html.lastIndexOf(">2025<") < html.lastIndexOf(">Sum<"));

		assertEquals(0, count(toHTML(createChart()), ">Total<"));
		assertEquals(0, count(toHTML(new BarChartBuilder().addSerie("alone", Map.of("x", 1.0)).withStacking()), ">Total<"));
	}

	@Test
	public void categoriesOrder() {
		final Map<String, Double> values = new LinkedHashMap<>();
		values.put("z", 1.0);
		values.put("a", 2.0);
		final String html = toHTML(new BarChartBuilder().addSerie("1", values).withHovering(false));
		assertTrue(html, html.indexOf(">z<") < html.indexOf(">a<"));

		final String ordered = toHTML(new BarChartBuilder().addSerie("1", values).withCategories("a", "empty").withHovering(false));
		assertTrue(ordered, ordered.indexOf(">a<") < ordered.indexOf(">empty<"));
		assertTrue(ordered, ordered.indexOf(">empty<") < ordered.indexOf(">z<"));
	}

	@Test
	public void missingValueHasNoBar() {
		final Map<String, Double> values = new HashMap<>(Map.of("a", 1.0));
		values.put("b", null);
		assertEquals(3, countBars(new BarChartBuilder().addSerie("1", values).addSerie("2", Map.of("b", 1.0, "c", 2.0))));
	}

	@Test
	public void hovering() {
		final String html = toHTML(createChart().withYFormatter(y -> String.format("%.0f k", y)));
		assertEquals(2, count(html, "class=\"tui-svg-hovering\""));
		assertEquals(2, count(html, ">Q1<")); // axis and tooltip
		assertTrue(html, html.contains(">50 k<"));
		assertEquals(0, count(toHTML(createChart().withHovering(false)), "class=\"tui-svg-hovering\""));
	}

	@Test
	public void longOrManyLabels() {
		final String label = "A category whose name is really too long";
		final String html = toHTML(new BarChartBuilder().addSerie("a", Map.of(label, 1.0, "b", 2.0, "c", 3.0, "d", 4.0)));
		assertEquals(1, count(html, ">" + label + "<")); // only in the tooltip

		final Map<String, Double> values = new LinkedHashMap<>();
		for(int i = 0; i < 200; i++) {
			values.put("category " + i, 1.0 + i);
		}
		assertTrue(new BarChartBuilder().addSerie("a", values).computeXLabels(null, 500).size() <= 10);
	}

	@Test
	public void canBeBuiltManyTimes() {
		final BarChartBuilder builder = createChart().withHovering(false);
		assertEquals(toHTML(builder), toHTML(builder));
	}

	@Test
	public void noData() {
		assertFalse(toHTML(new BarChartBuilder()).contains("NaN"));
		assertFalse(toHTML(new BarChartBuilder().addSerie("a", Map.of())).contains("NaN"));
		assertFalse(toHTML(new BarChartBuilder().addSerie("a", Map.of("x", 0.0))).contains("NaN"));
	}

	@Test
	public void badParameters() {
		assertThrows(UIConfigurationException.class, () -> createChart().addSerie("2025", Map.of()));
		assertThrows(UIConfigurationException.class, () -> new BarChartBuilder().addSerie("a", Map.of("x", Double.NaN)));
	}
}
