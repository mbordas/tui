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

package tui.docs;

import tui.ui.components.Page;
import tui.ui.components.Section;
import tui.ui.components.svg.SVGLine;
import tui.ui.components.svg.SVGRectangle;
import tui.ui.components.svg.SVGText;
import tui.ui.components.svg.graph.AreaChartBuilder;
import tui.ui.components.svg.graph.BarChartBuilder;
import tui.ui.components.svg.graph.HistogramBuilder;
import tui.ui.components.svg.graph.LineChartBuilder;
import tui.ui.components.svg.graph.LineChartBuilder.Scale;
import tui.ui.components.svg.graph.PieChartBuilder;
import tui.ui.components.svg.graph.SankeyDiagramBuilder;
import tui.ui.components.svg.graph.ScatterPlotBuilder;
import tui.ui.components.svg.graph.TreeMapBuilder;
import tui.ui.components.svg.graph.UIGraph;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.stream.Stream;

public class TUIDocsGraphs extends Page {

	public TUIDocsGraphs() {
		super("Graphs", "graphs.html");

		final Section chapter = appendSection("Graphs");
		chapter.appendParagraph("TUI provides builders for standard graphs. Each builder produces a regular SVG.");

		createPieChartSection(chapter);
		createLineChartSection(chapter);
		createAreaChartSection(chapter);
		createBarChartSection(chapter);
		createSankeyDiagramSection(chapter);
		createTreeMapSection(chapter);
		createHistogramSection(chapter);
		createScatterPlotSection(chapter);
	}

	private static void createPieChartSection(Section chapter) {
		final Section section = chapter.createSubSection("Pie chart");
		section.appendParagraph("The PieChartBuilder takes the values with their labels:");
		section.append(new CodeParagraph("""
				Map<String, Double> values = Map.of(
					"Housing", 850.0,
					"Food", 420.0,
					"Transport", 260.0,
					"Leisure", 180.0,
					"Health", 95.0,
					"Other", 140.0);
				SVG svg = new PieChartBuilder(values).toSVG(600, 260);"""));
		section.appendParagraph("Produces:");

		final Map<String, Double> values = Map.of(
				"Housing", 850.0,
				"Food", 420.0,
				"Transport", 260.0,
				"Leisure", 180.0,
				"Health", 95.0,
				"Other", 140.0);
		section.append(new PieChartBuilder(values).toSVG(600, 260));

		section.appendParagraph("The slices are sorted by decreasing value, clockwise from the top. Move the mouse over a slice, or its"
				+ " legend, to highlight both.");
		section.appendParagraph("You can change how the values are written, and the two colors between which the palette is computed:");
		section.append(new CodeParagraph("""
				new PieChartBuilder(values)
					.withValueFormatter(value -> String.format("%.0f EUR", value))
					.withPalette(new ColorHSL(160, 60, 35), new ColorHSL(260, 60, 45))
					.toSVG(600, 260);"""));

		section.appendParagraph("You can also choose the color of each value. The values without any color keep the one of the palette:");
		section.append(new CodeParagraph("""
				Map<String, Double> answers = Map.of("Yes", 62.0, "No", 27.0, "No opinion", 11.0);
				new PieChartBuilder(answers)
					.withColors(Map.of(
						"Yes", new ColorHSL(150, 55, 38),
						"No", new ColorHSL(10, 70, 55),
						"No opinion", new ColorHSL(0, 0, 75)))
					.toSVG(600, 200);"""));
		section.appendParagraph("Produces:");
		section.append(new PieChartBuilder(Map.of("Yes", 62.0, "No", 27.0, "No opinion", 11.0))
				.withColors(Map.of(
						"Yes", new ColorHSL(150, 55, 38),
						"No", new ColorHSL(10, 70, 55),
						"No opinion", new ColorHSL(0, 0, 75)))
				.toSVG(600, 200));
	}

	private static void createLineChartSection(Section chapter) {
		final Section section = chapter.createSubSection("Line chart");
		section.appendParagraph("The LineChartBuilder draws one or many curves. Each curve has a label and its points: the y values by x.");
		section.append(new CodeParagraph("""
				Map<Double, Double> paris = Map.of(1.0, 5.0, 2.0, 6.0, 3.0, 9.5, [...]);
				SVG svg = new LineChartBuilder()
					.addSerie("Paris", paris)
					.addSerie("Oslo", oslo)
					.addSerie("Sevilla", sevilla)
					.toSVG(700, 320);"""));
		section.appendParagraph("Produces:");
		section.append(new LineChartBuilder()
				.addSerie("Paris", toMonths(5.0, 6.0, 9.5, 12.5, 16.0, 19.5, 21.5, 21.0, 17.5, 13.5, 8.5, 5.5))
				.addSerie("Oslo", toMonths(-4.0, -3.5, 0.5, 5.5, 11.5, 15.5, 18.0, 16.5, 11.5, 6.0, 1.0, -3.5))
				.addSerie("Sevilla", toMonths(11.0, 12.5, 15.5, 17.5, 21.5, 26.0, 29.0, 28.5, 25.0, 20.0, 15.0, 12.0))
				.toSVG(700, 320));
		section.appendParagraph("Move the mouse over the chart to read the values. A null value interrupts the curve.");

		createTwoScalesSection(section);
		createZeroSection(section);
		createTimeSection(section);
	}

	private static void createTwoScalesSection(Section parent) {
		final Section section = parent.createSubSection("Two scales and additional drawings");
		section.appendParagraph("A curve can be drawn on a second scale, which has its own axis on the right. The legend of a curve is on the"
				+ " same side as its axis.");
		section.appendParagraph("Use 'withDrawing' to complete the chart with any SVG component. You are given a CoordinateTransformation"
				+ " that converts the coordinates of the points into pixels. Give Scale.RIGHT as first parameter to use the right scale.");
		section.append(new CodeParagraph("""
				new LineChartBuilder()
					.addSerie("Temperature", temperatures)
					.addSerie("Power", powers, Scale.RIGHT)
					.withYFormatter(Scale.LEFT, y -> String.format("%.0f\u00b0C", y))
					.withYFormatter(Scale.RIGHT, y -> String.format("%.0f W", y))
					.withXFormatter(x -> String.format("%.0f min", x))
					.withDrawing((svg, coordinates) -> {
						long y_px = coordinates.getY_px(60.0);
						long left_px = coordinates.getX_px(coordinates.getXRange().min());
						long right_px = coordinates.getX_px(coordinates.getXRange().max());
						svg.add(new SVGLine(left_px, y_px, right_px, y_px))
							.withStrokeColor(Color.RED)
							.withStrokeDashArray(6, 4);
						svg.add(new SVGText(right_px - 10, y_px - 6, "Limit", SVGText.Anchor.END))
							.withStrokeColor(null)
							.withFillColor(Color.RED);
					})
					.toSVG(700, 320);"""));
		section.appendParagraph("Produces:");

		final Map<Double, Double> temperatures = new TreeMap<>();
		final Map<Double, Double> powers = new TreeMap<>();
		for(double x = 0.0; x <= 60.0; x += 2.0) {
			temperatures.put(x, 20.0 + 55.0 * (1.0 - Math.exp(-x / 18.0)));
			powers.put(x, 300.0 + 1700.0 * Math.exp(-x / 14.0));
		}
		section.append(new LineChartBuilder()
			.addSerie("Temperature", temperatures)
			.addSerie("Power", powers, Scale.RIGHT)
			.withYFormatter(Scale.LEFT, y -> String.format("%.0f\u00b0C", y))
			.withYFormatter(Scale.RIGHT, y -> String.format("%.0f W", y))
			.withXFormatter(x -> String.format("%.0f min", x))
			.withDrawing((svg, coordinates) -> {
				long y_px = coordinates.getY_px(60.0);
				long left_px = coordinates.getX_px(coordinates.getXRange().min());
				long right_px = coordinates.getX_px(coordinates.getXRange().max());
				svg.add(new SVGLine(left_px, y_px, right_px, y_px))
					.withStrokeColor(Color.RED)
					.withStrokeDashArray(6, 4);
				svg.add(new SVGText(right_px - 10, y_px - 6, "Limit", SVGText.Anchor.END))
					.withStrokeColor(null)
					.withFillColor(Color.RED);
			})
			.toSVG(700, 320));
		section.appendParagraph("The drawings are under the zones that react to the mouse. If you add a title or a clickable zone, call"
				+ " withHovering(false).");
	}

	private static void createZeroSection(Section parent) {
		final Section section = parent.createSubSection("Displaying zero");
		section.appendParagraph("By default, each scale is computed from its points, so the value 0 may not be displayed. Use 'withZero' to"
				+ " extend one scale, or both, down (or up) to 0:");
		section.append(new CodeParagraph("""
				new LineChartBuilder()
					.addSerie("Price", prices)
					.addSerie("Sales", sales, Scale.RIGHT)
					.withZero(Scale.LEFT, Scale.RIGHT)
					.toSVG(700, 260);"""));
		section.appendParagraph("Produces:");
		final Map<Double, Double> prices = toMonths(82.0, 84.0, 83.0, 87.0, 90.0, 92.0, 91.0, 94.0, 96.0, 95.0, 98.0, 99.0);
		final Map<Double, Double> sales = toMonths(640.0, 610.0, 625.0, 580.0, 560.0, 530.0, 545.0, 510.0, 490.0, 500.0, 470.0, 455.0);
		section.append(new LineChartBuilder()
			.addSerie("Price", prices)
			.addSerie("Sales", sales, Scale.RIGHT)
			.withZero(Scale.LEFT, Scale.RIGHT)
			.toSVG(700, 260));
		section.appendParagraph("If you also call 'withYRange' for the same scale, the range that you have set is kept.");
	}

	private static void createTimeSection(Section parent) {
		final Section section = parent.createSubSection("Times");
		section.appendParagraph("The x-axis can also contain times:");
		section.append(new CodeParagraph("""
				Map<LocalDateTime, Double> visitors = [...];
				new LineChartBuilder()
					.addTimeSerie("Visitors", visitors)
					.withYRange(Scale.LEFT, 0, 500)
					.toSVG(700, 260);"""));
		section.appendParagraph("Produces:");
		final Map<LocalDateTime, Double> visitors = new TreeMap<>();
		final LocalDateTime start = LocalDateTime.of(2026, 6, 1, 0, 0);
		for(int hour = 0; hour <= 72; hour++) {
			visitors.put(start.plusHours(hour), Math.rint(220.0 - 180.0 * Math.cos(2 * Math.PI * (hour - 3) / 24.0) + hour));
		}
		section.append(new LineChartBuilder()
				.addTimeSerie("Visitors", visitors)
				.withYRange(Scale.LEFT, 0, 500)
				.toSVG(700, 260));
		section.appendParagraph("In your drawings, use Axis.toX_ms(time) to get the x of a time.");
	}

	private static void createAreaChartSection(Section chapter) {
		final Section section = chapter.createSubSection("Area chart");
		section.appendParagraph("The AreaChartBuilder stacks the values of many series. It is used like the LineChartBuilder, with a single"
				+ " scale. The first serie is at the bottom.");
		section.append(new CodeParagraph("""
				new AreaChartBuilder()
					.addSerie("Nuclear", nuclear)
					.addSerie("Hydro", hydro)
					.addSerie("Wind", wind)
					.addSerie("Solar", solar)
					.withZero()
					.withYFormatter(y -> String.format("%.0f GW", y))
					.withXFormatter(x -> String.format("%.0fh", x))
					.withDrawing((svg, coordinates) -> {
						long x_px = coordinates.getX_px(19.0);
						long top_px = coordinates.getY_px(coordinates.getYRange().max());
						long bottom_px = coordinates.getY_px(coordinates.getYRange().min());
						svg.add(new SVGLine(x_px, top_px, x_px, bottom_px))
							.withStrokeDashArray(6, 4);
						svg.add(new SVGText(x_px + 6, top_px + 12, "Peak", SVGText.Anchor.START))
							.withStrokeColor(null);
					})
					.toSVG(700, 320);"""));
		section.appendParagraph("Produces:");

		final Map<Double, Double> nuclear = new TreeMap<>();
		final Map<Double, Double> hydro = new TreeMap<>();
		final Map<Double, Double> wind = new TreeMap<>();
		final Map<Double, Double> solar = new TreeMap<>();
		for(double hour = 0.0; hour <= 24.0; hour++) {
			nuclear.put(hour, 38.0 + 2.0 * Math.sin(hour / 4.0));
			hydro.put(hour, 7.0 + 4.0 * Math.exp(-Math.pow((hour - 19.0) / 2.5, 2)) + 2.0 * Math.exp(-Math.pow((hour - 8.0) / 2.0, 2)));
			wind.put(hour, 8.0 + 3.0 * Math.cos(hour / 5.0));
			solar.put(hour, Math.max(0.0, 14.0 * Math.sin(Math.PI * (hour - 6.0) / 14.0)) * (hour > 6.0 && hour < 20.0 ? 1.0 : 0.0));
		}
		section.append(new AreaChartBuilder()
			.addSerie("Nuclear", nuclear)
			.addSerie("Hydro", hydro)
			.addSerie("Wind", wind)
			.addSerie("Solar", solar)
			.withZero()
			.withYFormatter(y -> String.format("%.0f GW", y))
			.withXFormatter(x -> String.format("%.0fh", x))
			.withDrawing((svg, coordinates) -> {
				long x_px = coordinates.getX_px(19.0);
				long top_px = coordinates.getY_px(coordinates.getYRange().max());
				long bottom_px = coordinates.getY_px(coordinates.getYRange().min());
				svg.add(new SVGLine(x_px, top_px, x_px, bottom_px))
					.withStrokeDashArray(6, 4);
				svg.add(new SVGText(x_px + 6, top_px + 12, "Peak", SVGText.Anchor.START))
					.withStrokeColor(null);
			})
			.toSVG(700, 320));

		section.appendParagraph("When there are many series, the tooltip also displays their sum. Use 'withTotalLabel' to change its label.");
		section.appendParagraph("Without 'withZero', the y-axis starts close to the lowest value of the first serie: the changes are easier"
				+ " to see, but the height of the first area is no longer proportional to its values.");
		section.appendParagraph("Values must be positive. A missing value counts as zero in the stack.");
	}

	private static void createBarChartSection(Section chapter) {
		final Section section = chapter.createSubSection("Bar chart");
		section.appendParagraph("The BarChartBuilder displays values by category. When there are many series, their bars are side by side.");
		section.append(new CodeParagraph("""
				new BarChartBuilder()
					.addSerie("2024", Map.of("Q1", 42.0, "Q2", 55.0, "Q3", 38.0, "Q4", 61.0))
					.addSerie("2025", Map.of("Q1", 48.0, "Q2", 59.0, "Q3", 45.0, "Q4", 72.0))
					.addSerie("2026", Map.of("Q1", 57.0, "Q2", 66.0, "Q3", 52.0, "Q4", 79.0))
					.withCategories("Q1", "Q2", "Q3", "Q4")
					.withYFormatter(y -> String.format("%.0f k", y))
					.withDrawing((svg, coordinates) -> {
						long y_px = coordinates.getY_px(70.0);
						long left_px = coordinates.getX_px(coordinates.getXRange().min());
						long right_px = coordinates.getX_px(coordinates.getXRange().max());
						svg.add(new SVGLine(left_px, y_px, right_px, y_px))
							.withStrokeDashArray(6, 4);
						svg.add(new SVGText(left_px + 10, y_px - 6, "Target", SVGText.Anchor.START))
							.withStrokeColor(null);
					})
					.toSVG(700, 320);"""));
		section.appendParagraph("Produces:");
		section.append(new BarChartBuilder()
			.addSerie("2024", Map.of("Q1", 42.0, "Q2", 55.0, "Q3", 38.0, "Q4", 61.0))
			.addSerie("2025", Map.of("Q1", 48.0, "Q2", 59.0, "Q3", 45.0, "Q4", 72.0))
			.addSerie("2026", Map.of("Q1", 57.0, "Q2", 66.0, "Q3", 52.0, "Q4", 79.0))
			.withCategories("Q1", "Q2", "Q3", "Q4")
			.withYFormatter(y -> String.format("%.0f k", y))
			.withDrawing((svg, coordinates) -> {
				long y_px = coordinates.getY_px(70.0);
				long left_px = coordinates.getX_px(coordinates.getXRange().min());
				long right_px = coordinates.getX_px(coordinates.getXRange().max());
				svg.add(new SVGLine(left_px, y_px, right_px, y_px))
					.withStrokeDashArray(6, 4);
				svg.add(new SVGText(left_px + 10, y_px - 6, "Target", SVGText.Anchor.START))
					.withStrokeColor(null);
			})
			.toSVG(700, 320));

		section.appendParagraph("The categories are displayed in the order of the Map. Use 'withCategories' when this order is not defined,"
				+ " like with Map.of.");
		section.appendParagraph("In 'withDrawing', x is the index of the category: the first one is centered on 0, the second one on 1, etc.");
		section.appendParagraph("Use 'withStacking' to stack the bars. The tooltip then also displays their sum, 'withTotalLabel' changes its"
				+ " label.");
		section.append(new CodeParagraph("""
				new BarChartBuilder()
					.addSerie("Paris", Map.of("Q1", 42.0, "Q2", 55.0, "Q3", 38.0, "Q4", 61.0))
					.addSerie("Oslo", Map.of("Q1", 23.0, "Q2", 19.0, "Q3", 27.0, "Q4", 31.0))
					.addSerie("Sevilla", Map.of("Q1", 12.0, "Q2", 18.0, "Q3", 25.0, "Q4", 16.0))
					.withCategories("Q1", "Q2", "Q3", "Q4")
					.withStacking()
					.toSVG(700, 280);"""));
		section.appendParagraph("Produces:");
		section.append(new BarChartBuilder()
			.addSerie("Paris", Map.of("Q1", 42.0, "Q2", 55.0, "Q3", 38.0, "Q4", 61.0))
			.addSerie("Oslo", Map.of("Q1", 23.0, "Q2", 19.0, "Q3", 27.0, "Q4", 31.0))
			.addSerie("Sevilla", Map.of("Q1", 12.0, "Q2", 18.0, "Q3", 25.0, "Q4", 16.0))
			.withCategories("Q1", "Q2", "Q3", "Q4")
			.withStacking()
			.toSVG(700, 280));
		section.appendParagraph("The y-axis always contains 0. Values can be negative, they are then drawn (or stacked) downwards:");
		section.append(new CodeParagraph("""
				Map<String, Double> results = new LinkedHashMap<>(); // keeps the order of the categories
				results.put("January", 12.5);
				[...]
				new BarChartBuilder()
					.addSerie("Result", results)
					.toSVG(700, 240);"""));
		section.appendParagraph("Produces:");
		final Map<String, Double> results = new LinkedHashMap<>();
		results.put("January", 12.5);
		results.put("February", 8.0);
		results.put("March", -6.5);
		results.put("April", -11.0);
		results.put("May", 3.5);
		results.put("June", 17.0);
		section.append(new BarChartBuilder()
			.addSerie("Result", results)
			.toSVG(700, 240));
	}

	private static void createSankeyDiagramSection(Section chapter) {
		final Section section = chapter.createSubSection("Sankey diagram");
		section.appendParagraph("The SankeyDiagramBuilder displays how quantities flow from left to right. You only give the flows, the nodes"
				+ " are created and placed automatically.");
		section.append(new CodeParagraph("""
				new SankeyDiagramBuilder()
					.addFlow("Salary", "Income", 3200.0)
					.addFlow("Rent received", "Income", 600.0)
					.addFlow("Income", "Taxes", 520.0)
					.addFlow("Income", "Budget", 2680.0)
					.addFlow("Income", "Savings", 600.0)
					.addFlow("Budget", "Housing", 1150.0)
					.addFlow("Budget", "Food", 680.0)
					.addFlow("Budget", "Transport", 420.0)
					.addFlow("Budget", "Leisure", 430.0)
					.withValueFormatter(value -> String.format("%.0f EUR", value))
					.withDrawing((svg, nodes) -> {
						SVGRectangle taxes = nodes.get("Taxes");
						svg.add(new SVGRectangle(taxes))
							.withNoFillColor()
							.withStrokeColor(Color.RED)
							.withStrokeWidth(2);
					})
					.toSVG(700, 360);"""));
		section.appendParagraph("Produces:");
		section.append(new SankeyDiagramBuilder()
			.addFlow("Salary", "Income", 3200.0)
			.addFlow("Rent received", "Income", 600.0)
			.addFlow("Income", "Taxes", 520.0)
			.addFlow("Income", "Budget", 2680.0)
			.addFlow("Income", "Savings", 600.0)
			.addFlow("Budget", "Housing", 1150.0)
			.addFlow("Budget", "Food", 680.0)
			.addFlow("Budget", "Transport", 420.0)
			.addFlow("Budget", "Leisure", 430.0)
			.withValueFormatter(value -> String.format("%.0f EUR", value))
			.withDrawing((svg, nodes) -> {
				SVGRectangle taxes = nodes.get("Taxes");
				svg.add(new SVGRectangle(taxes))
					.withNoFillColor()
					.withStrokeColor(Color.RED)
					.withStrokeWidth(2);
			})
			.toSVG(700, 360));
		section.appendParagraph("Move the mouse over a flow, or a node, to highlight it. There is no axis here: 'withDrawing' gives the"
				+ " rectangle of each node, by label.");
		section.appendParagraph("The value of a node is the largest of its input and its output. Flows must not make any loop.");
	}

	private static void createTreeMapSection(Section chapter) {
		final Section section = chapter.createSubSection("Tree map");
		section.appendParagraph("The TreeMapBuilder displays values as tiles, whose area is proportional to the value. Use 'addGroup' to put"
				+ " tiles together, or 'addValues' for tiles that are not in a group.");
		section.append(new CodeParagraph("""
				new TreeMapBuilder()
					.addGroup("Media", Map.of("Videos", 184.0, "Photos", 96.0, "Music", 41.0))
					.addGroup("Projects", Map.of("Sources", 22.0, "Builds", 74.0, "Archives", 35.0))
					.addGroup("System", Map.of("Applications", 58.0, "Cache", 27.0, "Logs", 9.0, "Fonts", 3.0))
					.addValues(Map.of("Free space", 63.0))
					.withColors(Map.of("Free space", new ColorHSL(0, 0, 85)))
					.withValueFormatter(value -> String.format("%.0f GB", value))
					.withDrawing((svg, tiles) -> {
						SVGRectangle builds = tiles.get("Projects", "Builds");
						svg.add(new SVGText(builds.getCenter(), "To clean", SVGText.Anchor.MIDDLE, SVGText.DominantBaseline.MIDDLE))
							.withStrokeColor(null);
					})
					.toSVG(700, 360);"""));
		section.appendParagraph("Produces:");
		section.append(new TreeMapBuilder()
			.addGroup("Media", Map.of("Videos", 184.0, "Photos", 96.0, "Music", 41.0))
			.addGroup("Projects", Map.of("Sources", 22.0, "Builds", 74.0, "Archives", 35.0))
			.addGroup("System", Map.of("Applications", 58.0, "Cache", 27.0, "Logs", 9.0, "Fonts", 3.0))
			.addValues(Map.of("Free space", 63.0))
			.withColors(Map.of("Free space", new ColorHSL(0, 0, 85)))
			.withValueFormatter(value -> String.format("%.0f GB", value))
			.withDrawing((svg, tiles) -> {
				SVGRectangle builds = tiles.get("Projects", "Builds");
				svg.add(new SVGText(builds.getCenter(), "To clean", SVGText.Anchor.MIDDLE, SVGText.DominantBaseline.MIDDLE))
					.withStrokeColor(null);
			})
			.toSVG(700, 360));
		section.appendParagraph("Move the mouse over a tile, or the title of a group, to read its value and its part of the total. Labels are"
				+ " only written in the tiles that are large enough.");
		section.appendParagraph("The titles take some space in the groups: areas can be accurately compared inside a group, but only"
				+ " approximately between groups.");
	}

	private static void createHistogramSection(Section chapter) {
		final Section section = chapter.createSubSection("Histogram");
		section.appendParagraph("The HistogramBuilder counts values by intervals of the same width, the bins. Give it the raw values: a readable"
				+ " width is chosen automatically. Use 'withBinWidth' or 'withNbBins' to set it."
				+ " 'withXFormatter' writes the numbers of the axis, and 'withBinFormatter' both bounds of the hovered bin.");
		section.append(new CodeParagraph("""
				Random random = new Random(3);
				List<Double> durations_ms = Stream.generate(() -> 120 + 25 * random.nextGaussian()).limit(400).toList();

				new HistogramBuilder("Requests", durations_ms)
					.withXFormatter(x -> String.format("%.0f ms", x))
					.withBinFormatter((start, end) -> String.format("%.0f to %.0f ms", start, end))
					.toSVG(700, 280);"""));
		section.appendParagraph("Produces:");
		Random random = new Random(3);
		List<Double> durations_ms = Stream.generate(() -> 120 + 25 * random.nextGaussian()).limit(400).toList();
		section.append(new HistogramBuilder("Requests", durations_ms)
			.withXFormatter(x -> String.format("%.0f ms", x))
			.withBinFormatter((start, end) -> String.format("%.0f to %.0f ms", start, end))
			.toSVG(700, 280));

		final Section stacked = section.createSubSection("Stacked series");
		stacked.appendParagraph("Use 'addSerie' to add other values: they are counted with the same bins, and their bars are stacked. The total"
				+ " of each bin is displayed when hovering.");
		stacked.append(new CodeParagraph("""
				Random generator = new Random(5);
				List<Double> fromCache_ms = Stream.generate(() -> 70 + 15 * generator.nextGaussian()).limit(250).toList();
				List<Double> fromDatabase_ms = Stream.generate(() -> 120 + 25 * generator.nextGaussian()).limit(400).toList();
				List<Double> failed_ms = Stream.generate(() -> 160 + 20 * generator.nextGaussian()).limit(60).toList();

				new HistogramBuilder("From cache", fromCache_ms)
					.addSerie("From database", fromDatabase_ms)
					.addSerie("Failed", failed_ms)
					.withTotalLabel("All requests")
					.withXFormatter(x -> String.format("%.0f ms", x))
					.withBinFormatter((start, end) -> String.format("%.0f to %.0f ms", start, end))
					.toSVG(700, 320);"""));
		stacked.appendParagraph("Produces:");
		Random generator = new Random(5);
		List<Double> fromCache_ms = Stream.generate(() -> 70 + 15 * generator.nextGaussian()).limit(250).toList();
		List<Double> fromDatabase_ms = Stream.generate(() -> 120 + 25 * generator.nextGaussian()).limit(400).toList();
		List<Double> failed_ms = Stream.generate(() -> 160 + 20 * generator.nextGaussian()).limit(60).toList();
		stacked.append(new HistogramBuilder("From cache", fromCache_ms)
			.addSerie("From database", fromDatabase_ms)
			.addSerie("Failed", failed_ms)
			.withTotalLabel("All requests")
			.withXFormatter(x -> String.format("%.0f ms", x))
			.withBinFormatter((start, end) -> String.format("%.0f to %.0f ms", start, end))
			.toSVG(700, 320));

		final Section curves = section.createSubSection("Curves over the bars");
		curves.appendParagraph("Curves are drawn either on the same scale as the bars, or on a second one with its axis on the right. When"
				+ " hovering, their value is read at the center of the bin.");
		curves.append(new CodeParagraph("""
				Map<Double, Double> model = new TreeMap<>();
				for(double x = 40; x <= 220; x += 2) {
					double density = Math.exp(-Math.pow((x - 120) / 25, 2) / 2) / (25 * Math.sqrt(2 * Math.PI));
					model.put(x, density * 400 * 10); // Number of values and width of the bins
				}
				Map<Double, Double> cumulative = new TreeMap<>();
				for(double x = 40; x <= 220; x += 10) {
					double end = x;
					cumulative.put(x, 100.0 * durations_ms.stream().filter(value -> value < end).count() / 400);
				}

				new HistogramBuilder("Requests", durations_ms)
					.withBinWidth(10)
					.addCurve("Normal distribution", model)
					.addCurve("Cumulative", cumulative, Scale.RIGHT)
					.withYRange(Scale.RIGHT, 0, 100)
					.withXFormatter(x -> String.format("%.0f ms", x))
					.withYFormatter(Scale.LEFT, y -> String.format("%.0f", y))
					.withYFormatter(Scale.RIGHT, y -> String.format("%.0f %%", y))
					.toSVG(700, 320);"""));
		curves.appendParagraph("Produces:");
		Map<Double, Double> model = new TreeMap<>();
		for(double x = 40; x <= 220; x += 2) {
			double density = Math.exp(-Math.pow((x - 120) / 25, 2) / 2) / (25 * Math.sqrt(2 * Math.PI));
			model.put(x, density * 400 * 10); // Number of values and width of the bins
		}
		Map<Double, Double> cumulative = new TreeMap<>();
		for(double x = 40; x <= 220; x += 10) {
			double end = x;
			cumulative.put(x, 100.0 * durations_ms.stream().filter(value -> value < end).count() / 400);
		}
		curves.append(new HistogramBuilder("Requests", durations_ms)
			.withBinWidth(10)
			.addCurve("Normal distribution", model)
			.addCurve("Cumulative", cumulative, Scale.RIGHT)
			.withYRange(Scale.RIGHT, 0, 100)
			.withXFormatter(x -> String.format("%.0f ms", x))
			.withYFormatter(Scale.LEFT, y -> String.format("%.0f", y))
			.withYFormatter(Scale.RIGHT, y -> String.format("%.0f %%", y))
			.toSVG(700, 320));
		curves.appendParagraph("The left axis always contains 0. Use 'withZero' or 'withYRange' for the right one, and 'withDrawing' to add any"
				+ " SVG component.");
	}

	private static void createScatterPlotSection(Section chapter) {
		final Section section = chapter.createSubSection("Scatter plot");
		section.appendParagraph("The ScatterPlotBuilder displays independent points, to show how two quantities are related. The points are"
				+ " translucent: the areas where they overlap are darker. Move the mouse over a point to read its coordinates.");
		section.append(new CodeParagraph("""
				Random random = new Random(8);
				List<UIGraph.Point> flats = Stream.generate(() -> 25 + 85 * random.nextDouble()).limit(80)
					.map(area -> new UIGraph.Point(area, 40 + 3.1 * area + 30 * random.nextGaussian())).toList();
				List<UIGraph.Point> houses = Stream.generate(() -> 70 + 90 * random.nextDouble()).limit(50)
					.map(area -> new UIGraph.Point(area, 60 + 2.2 * area + 35 * random.nextGaussian())).toList();

				new ScatterPlotBuilder()
					.addSerie("Flats", flats)
					.addSerie("Houses", houses)
					.withZero(Scale.LEFT)
					.withXFormatter(x -> String.format("%.0f m\u00b2", x))
					.withYFormatter(Scale.LEFT, y -> String.format("%.0f k\u20ac", y))
					.withDrawing((svg, coordinates) -> svg.add(new SVGLine(
							coordinates.getX_px(30), coordinates.getY_px(40 + 3.1 * 30),
							coordinates.getX_px(110), coordinates.getY_px(40 + 3.1 * 110)))
						.withStrokeDashArray(6, 4))
					.toSVG(700, 360);"""));
		section.appendParagraph("Produces:");
		Random random = new Random(8);
		List<UIGraph.Point> flats = Stream.generate(() -> 25 + 85 * random.nextDouble()).limit(80)
			.map(area -> new UIGraph.Point(area, 40 + 3.1 * area + 30 * random.nextGaussian())).toList();
		List<UIGraph.Point> houses = Stream.generate(() -> 70 + 90 * random.nextDouble()).limit(50)
			.map(area -> new UIGraph.Point(area, 60 + 2.2 * area + 35 * random.nextGaussian())).toList();
		section.append(new ScatterPlotBuilder()
			.addSerie("Flats", flats)
			.addSerie("Houses", houses)
			.withZero(Scale.LEFT)
			.withXFormatter(x -> String.format("%.0f m\u00b2", x))
			.withYFormatter(Scale.LEFT, y -> String.format("%.0f k\u20ac", y))
			.withDrawing((svg, coordinates) -> svg.add(new SVGLine(
					coordinates.getX_px(30), coordinates.getY_px(40 + 3.1 * 30),
					coordinates.getX_px(110), coordinates.getY_px(40 + 3.1 * 110)))
				.withStrokeDashArray(6, 4))
			.toSVG(700, 360));

		final Section labels = section.createSubSection("Labels and second scale");
		labels.appendParagraph("The label of a point is displayed when hovering. A serie can be put on a second scale, with its axis on the"
				+ " right. Use 'withPointFormatter' to write the coordinates in your own way.");
		labels.append(new CodeParagraph("""
				new ScatterPlotBuilder()
					.addSerie("Speed", List.of(new UIGraph.Point(1.2, 95, "Model A"), new UIGraph.Point(2.5, 140, "Model B"),
						new UIGraph.Point(4.1, 210, "Model C")))
					.addSerie("Price", List.of(new UIGraph.Point(1.2, 400, "Model A"), new UIGraph.Point(2.5, 950, "Model B"),
						new UIGraph.Point(4.1, 2300, "Model C")), Scale.RIGHT)
					.withPointRadius(6)
					.withXRange(0, 5)
					.withZero(Scale.LEFT, Scale.RIGHT)
					.withPointFormatter(point -> String.format("%.0f for %.1f kg", point.y(), point.x()))
					.toSVG(700, 280);"""));
		labels.appendParagraph("Produces:");
		labels.append(new ScatterPlotBuilder()
			.addSerie("Speed", List.of(new UIGraph.Point(1.2, 95, "Model A"), new UIGraph.Point(2.5, 140, "Model B"),
				new UIGraph.Point(4.1, 210, "Model C")))
			.addSerie("Price", List.of(new UIGraph.Point(1.2, 400, "Model A"), new UIGraph.Point(2.5, 950, "Model B"),
				new UIGraph.Point(4.1, 2300, "Model C")), Scale.RIGHT)
			.withPointRadius(6)
			.withXRange(0, 5)
			.withZero(Scale.LEFT, Scale.RIGHT)
			.withPointFormatter(point -> String.format("%.0f for %.1f kg", point.y(), point.x()))
			.toSVG(700, 280));
	}

	private static Map<Double, Double> toMonths(double... values) {
		final Map<Double, Double> result = new TreeMap<>();
		for(double value : values) {
			result.put(result.size() + 1.0, value);
		}
		return result;
	}
}
