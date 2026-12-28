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
import tui.ui.components.svg.graph.LineChartBuilder.Scale;
import tui.ui.components.svg.graph.UIGraph.Point;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ScatterPlotBuilderTest {

	/** Two points have the same abscissa. */
	private static final List<Point> POINTS = List.of(new Point(10, 20), new Point(10, 80), new Point(30, 53, "special"));

	private static String toHTML(ScatterPlotBuilder builder) {
		return builder.toSVG(600, 300).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(Pattern.quote(searched), -1).length - 1;
	}

	private static CoordinateTransformation getCoordinates(ScatterPlotBuilder builder, Scale scale) {
		final List<CoordinateTransformation> result = new ArrayList<>();
		builder.withDrawing(scale, (svg, coordinates) -> result.add(coordinates)).toSVG(600, 300);
		return result.get(0);
	}

	@Test
	public void allThePointsAreDrawnAtTheirCoordinates() {
		final ScatterPlotBuilder builder = new ScatterPlotBuilder().addSerie("a", POINTS).withHovering(false);
		final CoordinateTransformation coordinates = getCoordinates(builder, Scale.LEFT);
		final String html = toHTML(builder);
		assertEquals(3, count(html, "<circle"));
		for(Point point : POINTS) {
			assertTrue(html, Pattern.compile("cx=\"" + coordinates.getX_px(point.x()) + "\"\\s+cy=\"" + coordinates.getY_px(point.y()) + "\"")
					.matcher(html).find());
		}
	}

	@Test
	public void xRange() {
		CoordinateTransformation.Range range = getCoordinates(new ScatterPlotBuilder().addSerie("a", POINTS), Scale.LEFT).getXRange();
		assertTrue(range.min() < 10.0 && range.min() > 8.0);
		assertTrue(range.max() > 30.0 && range.max() < 32.0);

		// The margin doesn't add negative values
		range = getCoordinates(new ScatterPlotBuilder().addSerie("a", List.of(new Point(0, 1), new Point(5, 2))), Scale.LEFT).getXRange();
		assertEquals(0.0, range.min(), 0.0);

		range = getCoordinates(new ScatterPlotBuilder().addSerie("a", POINTS).withXRange(-5, 50), Scale.LEFT).getXRange();
		assertEquals(-5.0, range.min(), 0.0);
		assertEquals(50.0, range.max(), 0.0);
	}

	@Test
	public void eachScaleHasItsOwnRange() {
		final ScatterPlotBuilder builder = new ScatterPlotBuilder()
				.addSerie("a", POINTS)
				.addSerie("b", List.of(new Point(15, 3000), new Point(20, 5000)), Scale.RIGHT)
				.withYFormatter(Scale.RIGHT, y -> String.format("%.0f W", y));
		assertEquals(80.0, getCoordinates(builder, Scale.LEFT).getYRange().max(), 1e-9);
		assertEquals(3000.0, getCoordinates(builder, Scale.RIGHT).getYRange().min(), 1e-6);
		assertTrue(toHTML(builder).contains(">15, 3000 W<"));
		assertEquals(0.0, getCoordinates(builder.withZero(Scale.RIGHT), Scale.RIGHT).getYRange().min(), 0.0);
		assertEquals(6000.0, getCoordinates(builder.withYRange(Scale.RIGHT, 0, 6000), Scale.RIGHT).getYRange().max(), 0.0);
	}

	@Test
	public void hovering() {
		final ScatterPlotBuilder builder = new ScatterPlotBuilder().addSerie("a", POINTS)
				.withXFormatter(x -> String.format("%.0f cm", x));
		String html = toHTML(builder);
		assertEquals(3, count(html, "class=\"tui-svg-hovering\""));
		assertTrue(html, html.contains(">10 cm, 80<"));
		assertTrue(html, html.contains(">a \u203a special<"));

		html = toHTML(builder.withPointFormatter(point -> String.format("x=%.0f y=%.0f", point.x(), point.y())));
		assertTrue(html, html.contains(">x=30 y=53<"));
		assertFalse(html, html.contains(">10 cm, 80<"));

		assertEquals(0, count(toHTML(builder.withHovering(false)), "class=\"tui-svg-hovering\""));
	}

	@Test
	public void hoveringZonesDoNotOverlap() {
		final List<Point> points = new ArrayList<>();
		for(int i = 0; i < 300; i++) {
			points.add(new Point(i * 37 % 101, i * 53 % 97));
		}
		final String html = toHTML(new ScatterPlotBuilder().addSerie("a", points));
		final List<double[]> zones = new ArrayList<>();
		final Matcher circles = Pattern.compile("<circle[^>]*>").matcher(html);
		while(circles.find()) {
			if(circles.group().contains("tui-svg-hovering")) {
				final double[] zone = new double[3];
				final String[] attributes = {"cx", "cy", "r"};
				for(int i = 0; i < 3; i++) {
					final Matcher value = Pattern.compile("\\s" + attributes[i] + "=\"(\\d+)\"").matcher(circles.group());
					assertTrue(circles.group(), value.find());
					zone[i] = Double.parseDouble(value.group(1));
				}
				zones.add(zone);
			}
		}
		assertEquals(300, zones.size());
		for(int i = 0; i < zones.size(); i++) {
			for(int j = 0; j < i; j++) {
				final double[] a = zones.get(i);
				final double[] b = zones.get(j);
				final double distance_px = Math.hypot(a[0] - b[0], a[1] - b[1]);
				assertTrue(distance_px == 0.0 || distance_px >= 2.0 && a[2] + b[2] <= distance_px || distance_px < 2.0);
			}
		}
	}

	@Test
	public void colorsAndRadius() {
		final String html = toHTML(new ScatterPlotBuilder().addSerie("a", POINTS).withHovering(false).withPointRadius(7)
				.withColors(Map.of("a", new ColorHSL(120, 50, 40))));
		assertEquals(4, count(html, TUIColors.toCSSHex(new ColorHSL(120, 50, 40)))); // Legend and 3 points
		assertEquals(3, count(html, " r=\"7\""));
	}

	@Test
	public void noDataOrOnlyOnePoint() {
		assertFalse(toHTML(new ScatterPlotBuilder()).contains("NaN"));
		assertFalse(toHTML(new ScatterPlotBuilder().addSerie("a", List.of())).contains("NaN"));
		assertFalse(toHTML(new ScatterPlotBuilder().addSerie("a", List.of(new Point(0, 0)))).contains("NaN"));
	}

	@Test
	public void badParameters() {
		final ScatterPlotBuilder builder = new ScatterPlotBuilder().addSerie("a", POINTS);
		assertThrows(UIConfigurationException.class, () -> builder.addSerie("a", POINTS));
		assertThrows(UIConfigurationException.class, () -> builder.addSerie("b", List.of(new Point(Double.NaN, 1))));
		assertThrows(UIConfigurationException.class, () -> builder.withPointRadius(0));
		assertThrows(UIConfigurationException.class, () -> builder.withXRange(2, 2));
		assertThrows(UIConfigurationException.class, () -> builder.withYRange(Scale.LEFT, 2, 1));
	}
}
