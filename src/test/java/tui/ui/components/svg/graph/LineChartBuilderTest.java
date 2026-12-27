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
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGCircle;
import tui.ui.components.svg.graph.LineChartBuilder.Scale;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class LineChartBuilderTest {

	private static final Map<Double, Double> POINTS = Map.of(0.0, 0.0, 5.0, 100.0, 10.0, 50.0);

	private static String toHTML(LineChartBuilder builder) {
		return builder.toSVG(600, 300).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(Pattern.quote(searched), -1).length - 1;
	}

	@Test
	public void curveAndDrawingUseTheSameCoordinates() {
		final List<CoordinateTransformation> coordinates = new ArrayList<>();
		final SVG svg = new LineChartBuilder().addSerie("a", POINTS)
				.withDrawing((drawnSVG, transformation) -> {
					coordinates.add(transformation);
					drawnSVG.add(new SVGCircle(transformation.getX_px(5.0), transformation.getY_px(100.0), 17));
				})
				.toSVG(600, 300);
		final String html = svg.toHTMLNode().toHTML();

		assertEquals(1, coordinates.size());
		final CoordinateTransformation transformation = coordinates.get(0);
		assertEquals(0.0, transformation.getXRange().min(), 0.0);
		assertEquals(10.0, transformation.getXRange().max(), 0.0);
		assertEquals(100.0, transformation.getYRange().max(), 1e-9);
		assertTrue(html, html.contains("r=\"17\""));
		assertTrue(html, html.contains(String.format(java.util.Locale.US, " L%.2f,%.2f L", transformation.getPreciseX_px(5.0),
				transformation.getPreciseY_px(100.0))));
	}

	@Test
	public void eachScaleHasItsOwnRange() {
		final List<CoordinateTransformation> coordinates = new ArrayList<>();
		final String html = toHTML(new LineChartBuilder()
				.addSerie("small", Map.of(0.0, 1.0, 1.0, 3.0))
				.addSerie("big", Map.of(0.0, 1000.0, 1.0, 5000.0), Scale.RIGHT)
				.withYFormatter(Scale.RIGHT, y -> String.format("%.0f W", y))
				.withDrawing((svg, transformation) -> coordinates.add(transformation))
				.withDrawing(Scale.RIGHT, (svg, transformation) -> coordinates.add(transformation)));

		assertEquals(3.0, coordinates.get(0).getYRange().max(), 1e-9);
		assertEquals(5000.0, coordinates.get(1).getYRange().max(), 1e-6);
		assertTrue(html, html.contains(">5000 W<"));
		assertEquals(2, count(html, "marker-end:url(")); // both y-axes: the x-axis ends on the right one
	}

	private static CoordinateTransformation.Range getYRange(LineChartBuilder builder, Scale scale) {
		final List<CoordinateTransformation> coordinates = new ArrayList<>();
		builder.withDrawing(scale, (svg, transformation) -> coordinates.add(transformation)).toSVG(600, 300);
		return coordinates.get(0).getYRange();
	}

	private static LineChartBuilder createChartFarFromZero() {
		return new LineChartBuilder()
				.addSerie("positive", Map.of(0.0, 80.0, 1.0, 100.0))
				.addSerie("negative", Map.of(0.0, -100.0, 1.0, -80.0), Scale.RIGHT);
	}

	@Test
	public void withZero() {
		assertEquals(80.0, getYRange(createChartFarFromZero(), Scale.LEFT).min(), 1e-9);

		// Only one scale
		assertEquals(0.0, getYRange(createChartFarFromZero().withZero(Scale.LEFT), Scale.LEFT).min(), 0.0);
		assertEquals(100.0, getYRange(createChartFarFromZero().withZero(Scale.LEFT), Scale.LEFT).max(), 1e-9);
		assertEquals(-80.0, getYRange(createChartFarFromZero().withZero(Scale.LEFT), Scale.RIGHT).max(), 1e-9);

		// Both scales: the range of negative values is extended upwards
		assertEquals(0.0, getYRange(createChartFarFromZero().withZero(Scale.LEFT, Scale.RIGHT), Scale.LEFT).min(), 0.0);
		assertEquals(0.0, getYRange(createChartFarFromZero().withZero(Scale.LEFT, Scale.RIGHT), Scale.RIGHT).max(), 0.0);
		assertEquals(-100.0, getYRange(createChartFarFromZero().withZero(Scale.LEFT, Scale.RIGHT), Scale.RIGHT).min(), 1e-9);

		// The range chosen by the user is kept
		assertEquals(50.0, getYRange(createChartFarFromZero().withZero(Scale.LEFT).withYRange(Scale.LEFT, 50, 120), Scale.LEFT).min(), 0.0);
	}

	@Test
	public void singleScale() {
		assertEquals(2, count(toHTML(new LineChartBuilder().addSerie("a", POINTS)), "marker-end:url("));
		assertEquals(1, count(toHTML(new LineChartBuilder().addSerie("a", POINTS, Scale.RIGHT)), "marker-end:url("));
	}

	@Test
	public void nullInterruptsTheCurve() {
		final TreeMap<Double, Double> points = new TreeMap<>(Map.of(0.0, 1.0, 1.0, 2.0, 3.0, 2.0, 4.0, 1.0, 6.0, 3.0));
		points.put(2.0, null);
		points.put(5.0, null);
		final String html = toHTML(new LineChartBuilder().addSerie("a", points).withHovering(false));

		assertEquals(2, count(html, "stroke-width:2"));
		assertEquals(1, count(html, "<circle")); // the last point has no neighbour
	}

	@Test
	public void hovering() {
		final LineChartBuilder builder = new LineChartBuilder().addSerie("a", POINTS);
		assertEquals(3, count(toHTML(builder), "class=\"tui-svg-hovering\""));

		final Map<Double, Double> manyPoints = new TreeMap<>();
		for(int i = 0; i < 10_000; i++) {
			manyPoints.put((double) i, Math.sin(i / 1000.0));
		}
		assertTrue(count(toHTML(new LineChartBuilder().addSerie("a", manyPoints)), "class=\"tui-svg-hovering\"") <= 150);

		assertEquals(0, count(toHTML(builder.withHovering(false)), "class=\"tui-svg-hovering\""));
	}

	@Test
	public void timeSerie() {
		final LocalDateTime start = LocalDateTime.of(2026, 3, 1, 0, 0);
		final String html = toHTML(new LineChartBuilder()
				.addTimeSerie("a", Map.of(start, 1.0, start.plusDays(1), 3.0, start.plusDays(2), 2.0)));

		assertTrue(html, html.contains(">02/03 12:00<") || html.contains(">02/03<"));
		assertTrue(html, html.contains(">02/03/2026<")); // tooltip
		assertEquals(start, Axis.toTime(Axis.toX_ms(start)));
	}

	@Test
	public void colorsByLabel() {
		final ColorHSL green = new ColorHSL(120, 50, 40);
		final String html = toHTML(new LineChartBuilder().addSerie("a", POINTS).withColors(Map.of("a", green)).withHovering(false));
		assertEquals(2, count(html, TUIColors.toCSSHex(green))); // curve and legend
	}

	@Test
	public void noData() {
		assertFalse(toHTML(new LineChartBuilder()).contains("NaN"));
		final String html = toHTML(new LineChartBuilder().addSerie("a", Map.of()).withDrawing((svg, coordinates) -> {
			throw new IllegalStateException("There is nothing to complete");
		}));
		assertFalse(html, html.contains("NaN"));
	}

	@Test
	public void constantValues() {
		for(double value : new double[] { 0.0, -5.0, 1e-7, 3e12 }) {
			assertFalse(toHTML(new LineChartBuilder().addSerie("a", Map.of(1.0, value))).contains("NaN"));
		}
	}

	@Test
	public void badParameters() {
		final LineChartBuilder builder = new LineChartBuilder().addSerie("a", POINTS);
		assertThrows(UIConfigurationException.class, () -> builder.addSerie("a", POINTS));
		assertThrows(UIConfigurationException.class, () -> builder.addSerie("b", Map.of(0.0, Double.NaN)));
		assertThrows(UIConfigurationException.class, () -> builder.addTimeSerie("b", Map.of(LocalDateTime.now(), 1.0)));
		assertThrows(UIConfigurationException.class, () -> builder.withYRange(Scale.LEFT, 1.0, 1.0));
		assertThrows(UIConfigurationException.class, () -> builder.toSVG(600, 50));
	}
}
