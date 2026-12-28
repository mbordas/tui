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
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGText;
import tui.ui.components.svg.diagram.AttachPoint;
import tui.ui.components.svg.diagram.DiagramBuilder;
import tui.ui.components.svg.diagram.DiagramElement;
import tui.utils.TUIColors.ColorHSL;

public class TUIDocsDiagrams extends Page {

	public TUIDocsDiagrams() {
		super("Diagrams", "diagrams.html");

		final Section chapter = appendSection("Diagrams");
		chapter.appendParagraph("TUI can draw diagrams: elements that are connected with lines. The result is a regular SVG.");

		createBasicSection(chapter);
		createLineStyleSection(chapter);
		createContainersSection(chapter);
		createRoutingSection(chapter);
		createMouseSection(chapter);
	}

	private static void createBasicSection(Section chapter) {
		final Section section = chapter.createSubSection("Elements and connectors");
		section.appendParagraph("The DiagramBuilder draws elements (rectangles and circles with a short text) and connects them with"
				+ " lines. You give the position of the elements in pixels: the top left corner of the rectangles, and the"
				+ " center of the circles.");
		section.append(new CodeParagraph("""
				DiagramBuilder diagram = new DiagramBuilder();
				DiagramElement client = diagram.addRectangle(20, 30, 120, 50, "Client");
				DiagramElement server = diagram.addRectangle(260, 30, 120, 50, "Server").withFillColor(new ColorHSL(225, 60, 42));
				DiagramElement database = diagram.addCircle(540, 160, 45, "Database").withFillColor(new ColorHSL(140, 45, 85));

				diagram.connect(client.at(AttachPoint.RIGHT), server.at(AttachPoint.LEFT)).withArrowAtEnd();
				diagram.connect(server, database).withArrowAtEnd();
				diagram.connect(client.at(AttachPoint.BOTTOM), database.at(AttachPoint.LEFT));

				SVG svg = diagram.toSVG(620, 230);"""));
		section.appendParagraph("Produces:");
		DiagramBuilder diagram = new DiagramBuilder();
		DiagramElement client = diagram.addRectangle(20, 30, 120, 50, "Client");
		DiagramElement server = diagram.addRectangle(260, 30, 120, 50, "Server").withFillColor(new ColorHSL(225, 60, 42));
		DiagramElement database = diagram.addCircle(540, 160, 45, "Database").withFillColor(new ColorHSL(140, 45, 85));

		diagram.connect(client.at(AttachPoint.RIGHT), server.at(AttachPoint.LEFT)).withArrowAtEnd();
		diagram.connect(server, database).withArrowAtEnd();
		diagram.connect(client.at(AttachPoint.BOTTOM), database.at(AttachPoint.LEFT));
		section.append(diagram.toSVG(620, 230));
		section.appendParagraph("With 'at', you choose where the line is connected: the middle of a side, a corner, or the center. Without"
				+ " it, the sides that give the best path are used.");
	}

	private static void createLineStyleSection(Section chapter) {
		final Section section = chapter.createSubSection("Style of the lines");
		section.appendParagraph("A line is continuous or dashed, with a color, a width and optional arrows at both ends.");
		section.append(new CodeParagraph("""
				DiagramBuilder diagram = new DiagramBuilder();
				DiagramElement[] starts = new DiagramElement[4];
				DiagramElement[] ends = new DiagramElement[4];
				for(int i = 0; i < 4; i++) {
					starts[i] = diagram.addRectangle(20, 20 + 65 * i, 110, 38, "Start " + (i + 1));
					ends[i] = diagram.addRectangle(400, 45 + 65 * i, 110, 38, "End " + (i + 1));
				}
				diagram.connect(starts[0].at(AttachPoint.RIGHT), ends[0].at(AttachPoint.LEFT))
					.withArrowAtEnd();
				diagram.connect(starts[1].at(AttachPoint.RIGHT), ends[1].at(AttachPoint.LEFT))
					.withColor(new ColorHSL(225, 60, 42)).withWidth(3).withArrowAtStart().withArrowAtEnd();
				diagram.connect(starts[2].at(AttachPoint.RIGHT), ends[2].at(AttachPoint.LEFT))
					.withColor(new ColorHSL(15, 60, 42)).withWidth(2).withDash(8, 5).withArrowAtEnd();
				diagram.connect(starts[3].at(AttachPoint.RIGHT), ends[3].at(AttachPoint.LEFT))
					.withDash(2, 4).withStraightLine();

				SVG svg = diagram.toSVG(530, 290);"""));
		section.appendParagraph("Produces:");
		DiagramBuilder diagram = new DiagramBuilder();
		DiagramElement[] starts = new DiagramElement[4];
		DiagramElement[] ends = new DiagramElement[4];
		for(int i = 0; i < 4; i++) {
			starts[i] = diagram.addRectangle(20, 20 + 65 * i, 110, 38, "Start " + (i + 1));
			ends[i] = diagram.addRectangle(400, 45 + 65 * i, 110, 38, "End " + (i + 1));
		}
		diagram.connect(starts[0].at(AttachPoint.RIGHT), ends[0].at(AttachPoint.LEFT))
			.withArrowAtEnd();
		diagram.connect(starts[1].at(AttachPoint.RIGHT), ends[1].at(AttachPoint.LEFT))
			.withColor(new ColorHSL(225, 60, 42)).withWidth(3).withArrowAtStart().withArrowAtEnd();
		diagram.connect(starts[2].at(AttachPoint.RIGHT), ends[2].at(AttachPoint.LEFT))
			.withColor(new ColorHSL(15, 60, 42)).withWidth(2).withDash(8, 5).withArrowAtEnd();
		diagram.connect(starts[3].at(AttachPoint.RIGHT), ends[3].at(AttachPoint.LEFT))
			.withDash(2, 4).withStraightLine();
		section.append(diagram.toSVG(530, 290));
		section.appendParagraph("The last line uses 'withStraightLine': it goes directly from its start to its end.");
	}

	private static void createContainersSection(Section chapter) {
		final Section section = chapter.createSubSection("Elements inside other ones");
		section.appendParagraph("To put an element inside another one, call 'addRectangle' or 'addCircle' on the container instead of the"
				+ " DiagramBuilder. The position is then relative to the top left corner of the container (to its center if it is a circle),"
				+ " so moving the container also moves its content.");
		section.append(new CodeParagraph("""
				DiagramBuilder diagram = new DiagramBuilder();
				DiagramElement browser = diagram.addRectangle(20, 85, 110, 50, "Browser");
				DiagramElement server = diagram.addRectangle(200, 20, 310, 180, "Server").withFillColor(new ColorHSL(225, 20, 96));

				// Added to 'server', so inside it: the positions start from its top left corner
				DiagramElement api = server.addRectangle(30, 65, 100, 50, "API");
				DiagramElement cache = server.addCircle(240, 90, 40, "Cache");

				diagram.connect(browser, api).withArrowAtEnd();
				diagram.connect(api, cache).withArrowAtEnd();

				SVG svg = diagram.toSVG(530, 220);"""));
		section.appendParagraph("Produces:");
		DiagramBuilder diagram = new DiagramBuilder();
		DiagramElement browser = diagram.addRectangle(20, 85, 110, 50, "Browser");
		DiagramElement server = diagram.addRectangle(200, 20, 310, 180, "Server").withFillColor(new ColorHSL(225, 20, 96));

		// Added to 'server', so inside it: the positions start from its top left corner
		DiagramElement api = server.addRectangle(30, 65, 100, 50, "API");
		DiagramElement cache = server.addCircle(240, 90, 40, "Cache");

		diagram.connect(browser, api).withArrowAtEnd();
		diagram.connect(api, cache).withArrowAtEnd();
		section.append(diagram.toSVG(530, 220));
		section.appendParagraph("The text of a container is written at the top, and the lines can cross its border to reach the inner"
				+ " elements. An inner element has to fit inside its container, otherwise there is an exception.");
	}

	private static void createRoutingSection(Section chapter) {
		final Section section = chapter.createSubSection("Avoiding the elements");
		section.appendParagraph("The lines are made of horizontal and vertical segments that avoid the elements. They also try not to"
				+ " overlap each other. Use 'withMargin' to change the space between the lines and the elements.");
		section.appendParagraph("In this example, 'Orders', 'Stock' and 'Bills' are inside 'Cluster': their lines can cross its border.");
		section.append(new CodeParagraph("""
				DiagramBuilder diagram = new DiagramBuilder();
				DiagramElement cluster = diagram.addRectangle(230, 20, 260, 260, "Cluster").withFillColor(new ColorHSL(225, 20, 96))
					.withBorderColor(new ColorHSL(225, 20, 70));
				DiagramElement gateway = diagram.addRectangle(20, 125, 110, 50, "Gateway");
				DiagramElement orders = cluster.addRectangle(30, 40, 90, 45, "Orders");
				DiagramElement stock = cluster.addRectangle(140, 108, 90, 44, "Stock");
				DiagramElement bills = cluster.addRectangle(30, 180, 90, 45, "Bills");
				DiagramElement archive = diagram.addCircle(610, 150, 45, "Archive");

				diagram.connect(gateway.at(AttachPoint.RIGHT), orders.at(AttachPoint.LEFT)).withArrowAtEnd();
				diagram.connect(gateway.at(AttachPoint.RIGHT), bills.at(AttachPoint.LEFT)).withArrowAtEnd();
				diagram.connect(orders.at(AttachPoint.RIGHT), stock.at(AttachPoint.TOP)).withArrowAtEnd();
				diagram.connect(stock, archive).withArrowAtEnd();
				diagram.connect(gateway.at(AttachPoint.TOP), archive.at(AttachPoint.TOP)).withArrowAtEnd()
					.withColor(new ColorHSL(15, 60, 42)).withDash(6, 4);
				diagram.connect(orders.at(AttachPoint.BOTTOM), archive.at(AttachPoint.BOTTOM)).withArrowAtEnd()
					.withColor(new ColorHSL(290, 60, 42));

				SVG svg = diagram.toSVG(680, 320);"""));
		section.appendParagraph("Produces:");
		DiagramBuilder diagram = new DiagramBuilder();
		DiagramElement cluster = diagram.addRectangle(230, 20, 260, 260, "Cluster").withFillColor(new ColorHSL(225, 20, 96))
			.withBorderColor(new ColorHSL(225, 20, 70));
		DiagramElement gateway = diagram.addRectangle(20, 125, 110, 50, "Gateway");
		DiagramElement orders = cluster.addRectangle(30, 40, 90, 45, "Orders");
		DiagramElement stock = cluster.addRectangle(140, 108, 90, 44, "Stock");
		DiagramElement bills = cluster.addRectangle(30, 180, 90, 45, "Bills");
		DiagramElement archive = diagram.addCircle(610, 150, 45, "Archive");

		diagram.connect(gateway.at(AttachPoint.RIGHT), orders.at(AttachPoint.LEFT)).withArrowAtEnd();
		diagram.connect(gateway.at(AttachPoint.RIGHT), bills.at(AttachPoint.LEFT)).withArrowAtEnd();
		diagram.connect(orders.at(AttachPoint.RIGHT), stock.at(AttachPoint.TOP)).withArrowAtEnd();
		diagram.connect(stock, archive).withArrowAtEnd();
		diagram.connect(gateway.at(AttachPoint.TOP), archive.at(AttachPoint.TOP)).withArrowAtEnd()
			.withColor(new ColorHSL(15, 60, 42)).withDash(6, 4);
		diagram.connect(orders.at(AttachPoint.BOTTOM), archive.at(AttachPoint.BOTTOM)).withArrowAtEnd()
			.withColor(new ColorHSL(290, 60, 42));
		section.append(diagram.toSVG(680, 320));
		section.appendParagraph("When there is no way around the elements, for example if an attach point is covered by another element,"
				+ " the line goes straight from its start to its end, behind the elements.");
	}

	private static void createMouseSection(Section chapter) {
		final Section section = chapter.createSubSection("Reacting to the mouse");
		section.appendParagraph("The result is a regular SVG: any component can be added to it. The method 'createShape' gives the outline"
				+ " of an element, to make it clickable or to display something when hovering.");
		section.append(new CodeParagraph("""
				DiagramBuilder diagram = new DiagramBuilder();
				DiagramElement draft = diagram.addCircle(60, 60, 45, "Draft");
				DiagramElement published = diagram.addCircle(260, 60, 45, "Published");
				diagram.connect(draft, published).withArrowAtEnd();
				SVG svg = diagram.toSVG(460, 120);

				SVGComponent details = new SVGText(320, 60, "Visible by all", SVGText.Anchor.START, SVGText.DominantBaseline.MIDDLE)
					.withStrokeColor(null);
				svg.addHoveringZone(published.createShape().setTransparent(), details);"""));
		section.appendParagraph("Produces:");
		DiagramBuilder diagram = new DiagramBuilder();
		DiagramElement draft = diagram.addCircle(60, 60, 45, "Draft");
		DiagramElement published = diagram.addCircle(260, 60, 45, "Published");
		diagram.connect(draft, published).withArrowAtEnd();
		SVG svg = diagram.toSVG(460, 120);

		SVGComponent details = new SVGText(320, 60, "Visible by all", SVGText.Anchor.START, SVGText.DominantBaseline.MIDDLE)
			.withStrokeColor(null);
		svg.addHoveringZone(published.createShape().setTransparent(), details);
		section.append(svg);
		section.appendParagraph("Move the mouse over 'Published' to display the text.");
	}
}
