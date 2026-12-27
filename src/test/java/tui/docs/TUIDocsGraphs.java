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
import tui.ui.components.svg.graph.PieChartBuilder;
import tui.utils.TUIColors.ColorHSL;

import java.util.Map;

public class TUIDocsGraphs extends Page {

	public TUIDocsGraphs() {
		super("Graphs", "graphs.html");

		final Section chapter = appendSection("Graphs");
		chapter.appendParagraph("TUI provides builders for standard graphs. Each builder produces a regular SVG.");

		createPieChartSection(chapter);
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
}
