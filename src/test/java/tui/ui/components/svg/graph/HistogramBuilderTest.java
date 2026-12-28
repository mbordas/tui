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
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class HistogramBuilderTest {

	private static final List<Double> VALUES = List.of(12.0, 3.0, 10.0, 19.9, 35.0, 20.0, 11.0);

	private static String toHTML(HistogramBuilder builder) {
		return builder.toSVG(600, 300).toHTMLNode().toHTML();
	}

	private static int count(String text, String searched) {
		return text.split(Pattern.quote(searched), -1).length - 1;
	}

	/** Reads the tooltips: count by bin. */
	private static Map<String, String> getCounts(HistogramBuilder builder) {
		final Map<String, String> result = new TreeMap<>();
		final Matcher matcher = Pattern.compile(">([^<>]+ \u2013 [^<>]+)<.*?>Count<.*?>([^<>]+)</text>", Pattern.DOTALL)
				.matcher(toHTML(builder));
		while(matcher.find()) {
			result.put(matcher.group(1), matcher.group(2).trim());
		}
		return result;
	}

	private static CoordinateTransformation getCoordinates(HistogramBuilder builder, Scale scale) {
		final List<CoordinateTransformation> result = new ArrayList<>();
		builder.withDrawing(scale, (svg, coordinates) -> result.add(coordinates)).toSVG(600, 300);
		return result.get(0);
	}

	@Test
	public void binWidth() {
		// The start of a bin is included, its end is excluded
		assertEquals(Map.of("0 \u2013 10", "1", "10 \u2013 20", "4", "20 \u2013 30", "1", "30 \u2013 40", "1"),
				getCounts(new HistogramBuilder("Count", VALUES).withBinWidth(10)));
	}

	private static List<String> getTexts(String html) {
		final List<String> result = new ArrayList<>();
		final Matcher matcher = Pattern.compile("<text[^>]*>([^<]*)").matcher(html);
		while(matcher.find()) {
			result.add(matcher.group(1).trim());
		}
		return result;
	}

	@Test
	public void stackedSeries() {
		final HistogramBuilder builder = new HistogramBuilder("Count", VALUES)
				.addCurve("Curve", Map.of(0.0, 2.5, 60.0, 2.5)) // The curves are not part of the total
				.addSerie("Other", List.of(11.0, 12.0, 55.0))
				.withBinWidth(10)
				.withTotalLabel("Sum");
		final CoordinateTransformation coordinates = getCoordinates(builder, Scale.LEFT);
		assertEquals(6.0, coordinates.getYRange().max(), 1e-9);
		assertEquals(60.0, coordinates.getXRange().max(), 1e-9); // The bins contain the values of all the series

		final String html = toHTML(builder);
		// The bars from top to bottom, their total, then the curve
		final List<String> texts = getTexts(html);
		final int start = texts.indexOf("10 \u2013 20");
		assertEquals(List.of("10 \u2013 20", "Other", "2", "Count", "4", "Sum", "6", "Curve", "2.5"), texts.subList(start, start + 9));
		// The second serie starts where the first one ends
		assertTrue(html, html.contains(String.format(java.util.Locale.US, "M%.2f,%.2f L%.2f,%.2f",
				coordinates.getPreciseX_px(10.0) + 0.5, coordinates.getPreciseY_px(4.0),
				coordinates.getPreciseX_px(10.0) + 0.5, coordinates.getPreciseY_px(6.0))));
	}

	@Test
	public void noTotalWithOnlyOneSerie() {
		assertFalse(toHTML(new HistogramBuilder("Count", VALUES).addCurve("Curve", Map.of(0.0, 1.0, 40.0, 1.0))).contains(">Total<"));
	}

	@Test
	public void binFormatter() {
		final String html = toHTML(new HistogramBuilder("Count", VALUES).withBinWidth(10)
				.withXFormatter(x -> String.format("%.0f ms", x))
				.withBinFormatter((start, end) -> String.format("from %.0f to %.0f ms", start, end)));
		assertTrue(html, html.contains(">from 10 to 20 ms<"));
		assertFalse(html, html.contains("\u2013"));
		assertTrue(html, html.contains(">20 ms<")); // The axis keeps its own formatter
	}

	@Test
	public void negativeValues() {
		assertEquals(Map.of("-10 \u2013 0", "2", "0 \u2013 10", "1"),
				getCounts(new HistogramBuilder("Count", List.of(-10.0, -0.5, 0.0)).withBinWidth(10)));
	}

	@Test
	public void boundsAreNotAffectedByRoundingErrors() {
		assertEquals(Map.of("0.1 \u2013 0.2", "1", "0.2 \u2013 0.3", "0", "0.3 \u2013 0.4", "1", "0.4 \u2013 0.5", "0",
						"0.5 \u2013 0.6", "0", "0.6 \u2013 0.7", "0", "0.7 \u2013 0.8", "1"),
				getCounts(new HistogramBuilder("Count", List.of(0.1, 0.3, 0.7)).withBinWidth(0.1)));
	}

	@Test
	public void nbBins() {
		// The highest value is in the last bin
		assertEquals(Map.of("0 \u2013 2", "2", "2 \u2013 4", "1", "4 \u2013 6", "2"),
				getCounts(new HistogramBuilder("Count", List.of(0.0, 1.0, 2.0, 5.0, 6.0)).withNbBins(3)));
	}

	@Test
	public void automaticBinsContainAllTheValues() {
		final Random random = new Random(1);
		for(double scale : new double[]{1e-6, 1.0, 1e9}) {
			for(int size : new int[]{1, 2, 10, 1000}) {
				final List<Double> values = random.doubles(size).mapToObj(value -> value * scale).toList();
				final List<Integer> counts = getCounts(new HistogramBuilder("Count", values).withXFormatter(String::valueOf))
						.values().stream().map(Integer::parseInt).toList();
				assertEquals(size, counts.stream().mapToInt(Integer::intValue).sum());
				assertTrue(scale + " " + size + ": " + counts.size(), counts.size() <= 80);
			}
		}
		// Bins smaller than 1 would be empty
		assertEquals(Map.of("1 \u2013 2", "50", "2 \u2013 3", "50", "3 \u2013 4", "50"), getCounts(new HistogramBuilder("Count",
				Collections.nCopies(50, List.of(1.0, 2.0, 3.0)).stream().flatMap(List::stream).toList())));
	}

	@Test
	public void curveOnTheSameScale() {
		final HistogramBuilder builder = new HistogramBuilder("Count", VALUES).withBinWidth(10)
				.addCurve("Curve", Map.of(0.0, 0.0, 40.0, 8.0));
		final CoordinateTransformation coordinates = getCoordinates(builder, Scale.LEFT);
		assertEquals(0.0, coordinates.getYRange().min(), 0.0);
		assertEquals(8.0, coordinates.getYRange().max(), 1e-9); // Greater than the counts

		final String html = toHTML(builder);
		assertTrue(html, html.contains(String.format(java.util.Locale.US, "M%.2f,%.2f L%.2f,%.2f", coordinates.getPreciseX_px(0.0),
				coordinates.getPreciseY_px(0.0), coordinates.getPreciseX_px(40.0), coordinates.getPreciseY_px(8.0))));
		// At the center of the bin 30 - 40
		assertTrue(html, html.contains(">7<"));
	}

	@Test
	public void curveOnTheSecondScale() {
		final HistogramBuilder builder = new HistogramBuilder("Count", VALUES).withBinWidth(10)
				.addCurve("Curve", Map.of(0.0, 500.0, 40.0, 900.0), Scale.RIGHT)
				.withYFormatter(Scale.RIGHT, y -> String.format("%.0f W", y));
		assertEquals(4.0, getCoordinates(builder, Scale.LEFT).getYRange().max(), 1e-9);
		assertEquals(500.0, getCoordinates(builder, Scale.RIGHT).getYRange().min(), 1e-9);
		assertTrue(toHTML(builder).contains(">900 W<")); // axis
		assertTrue(toHTML(builder).contains(">650 W<")); // tooltip of 10 - 20

		assertEquals(0.0, getCoordinates(builder.withZero(Scale.RIGHT), Scale.RIGHT).getYRange().min(), 0.0);
		assertEquals(1000.0, getCoordinates(builder.withYRange(Scale.RIGHT, 100, 1000), Scale.RIGHT).getYRange().max(), 0.0);
	}

	@Test
	public void curveWiderThanTheBars() {
		final HistogramBuilder builder = new HistogramBuilder("Count", VALUES).withBinWidth(10)
				.addCurve("Curve", Map.of(-12.0, 1.0, 50.0, 1.0));
		final CoordinateTransformation.Range range = getCoordinates(builder, Scale.LEFT).getXRange();
		assertEquals(-20.0, range.min(), 1e-9);
		assertEquals(50.0, range.max(), 1e-9);
		assertEquals("0", getCounts(builder).get("40 \u2013 50"));
		assertEquals(7, count(toHTML(builder), "class=\"tui-svg-hovering\""));
	}

	@Test
	public void interruptedCurve() {
		final TreeMap<Double, Double> points = new TreeMap<>(Map.of(0.0, 1.0, 10.0, 1.0, 30.0, 1.0, 40.0, 1.0));
		points.put(20.0, null);
		final String html = toHTML(new HistogramBuilder("Count", VALUES).withBinWidth(10).addCurve("Curve", points));
		// Legend (label and its title), and only the tooltips of the first and last bins
		final String withoutTitles = html.replaceAll("(?s)<title>.*?</title>", "");
		assertEquals(3, count(withoutTitles, ">Curve<"));
	}

	@Test
	public void hoveringAndColors() {
		final HistogramBuilder builder = new HistogramBuilder("Count", VALUES).withBinWidth(10);
		assertEquals(4, count(toHTML(builder), "class=\"tui-svg-hovering\""));
		final String html = toHTML(builder.withHovering(false).withColors(Map.of("Count", new ColorHSL(120, 50, 40))));
		assertEquals(0, count(html, "class=\"tui-svg-hovering\""));
		assertEquals(5, count(html, TUIColors.toCSSHex(new ColorHSL(120, 50, 40)))); // Legend and 4 bars
	}

	@Test
	public void noData() {
		assertFalse(toHTML(new HistogramBuilder("Count", List.of())).contains("NaN"));
		final String html = toHTML(new HistogramBuilder("Count", List.of()).addCurve("Curve", Map.of(0.0, 1.0, 1.0, 3.0)));
		assertFalse(html, html.contains("NaN"));
		assertEquals(2, count(html, "class=\"tui-svg-hovering\""));
		assertFalse(toHTML(new HistogramBuilder("Count", List.of(5.0, 5.0)).withNbBins(3)).contains("NaN"));
	}

	@Test
	public void badParameters() {
		final HistogramBuilder builder = new HistogramBuilder("Count", VALUES);
		assertThrows(UIConfigurationException.class, () -> new HistogramBuilder("Count", List.of(Double.NaN)));
		assertThrows(UIConfigurationException.class, () -> builder.addSerie("Count", VALUES));
		assertThrows(UIConfigurationException.class, () -> builder.addSerie("Other", List.of(Double.NaN)));
		assertThrows(UIConfigurationException.class, () -> builder.withBinWidth(0.0));
		assertThrows(UIConfigurationException.class, () -> builder.withNbBins(0));
		assertThrows(UIConfigurationException.class, () -> builder.withYRange(Scale.LEFT, 1.0, 10.0));
		assertThrows(UIConfigurationException.class, () -> builder.addCurve("Count", Map.of()));
		assertThrows(UIConfigurationException.class, () -> builder.withBinWidth(1e-6).toSVG(600, 300));
	}
}
