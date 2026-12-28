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

package tui.ui.components.svg.diagram;

import org.jetbrains.annotations.NotNull;
import tui.ui.UIConfigurationException;
import tui.ui.components.svg.SVG;
import tui.ui.components.svg.diagram.ConnectorRouter.Point;
import tui.ui.components.svg.diagram.DiagramElement.Attachment;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds an {@link SVG} with elements (rectangles and circles that contain a short text) and lines between them. The elements are placed by
 * the caller, then the lines are made of horizontal and vertical segments that avoid them. When there is no such path, the line goes straight
 * from its start to its end, behind the elements.
 * <p>
 * An element can contain other ones, see {@link DiagramElement#addRectangle} and {@link DiagramElement#addCircle}.
 */
public class DiagramBuilder {

	private static final int DEFAULT_MARGIN_px = 14;

	/** Without the ones that are inside other elements. */
	private final List<DiagramElement> m_elements = new ArrayList<>();
	private final List<DiagramConnector> m_connectors = new ArrayList<>();
	private int m_margin_px = DEFAULT_MARGIN_px;

	/**
	 * @param x_px Position of the left side.
	 * @param y_px Position of the top side.
	 * @param text Shortened if it is too long, then the whole text is displayed when hovering.
	 */
	public DiagramRectangle addRectangle(int x_px, int y_px, int width_px, int height_px, @NotNull String text) {
		return add(new DiagramRectangle(x_px, y_px, width_px, height_px, text));
	}

	/**
	 * @param text Shortened if it is too long, then the whole text is displayed when hovering.
	 */
	public DiagramCircle addCircle(int centerX_px, int centerY_px, int radius_px, @NotNull String text) {
		return add(new DiagramCircle(centerX_px, centerY_px, radius_px, text));
	}

	private <E extends DiagramElement> E add(E element) {
		m_elements.add(element);
		return element;
	}

	/**
	 * Adds a line between two elements, connected to the sides that give the best path.
	 */
	public DiagramConnector connect(@NotNull DiagramElement start, @NotNull DiagramElement end) {
		return connect(start.at(AttachPoint.CENTER), end.at(AttachPoint.CENTER));
	}

	/**
	 * Adds a line between two attach points, see {@link DiagramElement#at(AttachPoint)}.
	 */
	public DiagramConnector connect(@NotNull Attachment start, @NotNull Attachment end) {
		if(!m_elements.contains(start.element().getRoot()) || !m_elements.contains(end.element().getRoot())) {
			throw new UIConfigurationException("Only the elements of this diagram can be connected");
		}
		if(start.equals(end)) {
			throw new UIConfigurationException("A connector needs two different attach points");
		}
		final DiagramConnector result = new DiagramConnector(start, end);
		m_connectors.add(result);
		return result;
	}

	/**
	 * Sets the space between the lines and the elements they avoid. It is automatically reduced where the elements are too close.
	 */
	public DiagramBuilder withMargin(int margin_px) {
		if(margin_px < 1) {
			throw new UIConfigurationException("Bad margin for a diagram: %d", margin_px);
		}
		m_margin_px = margin_px;
		return this;
	}

	public SVG toSVG(int width_px, int height_px) {
		final SVG result = new SVG(width_px, height_px);
		final List<DiagramElement> elements = m_elements.stream().flatMap(DiagramElement::streamWithContent).toList();
		// From back to front: the containers, the lines, then the other elements
		elements.stream().filter(DiagramElement::isContainer).forEach(element -> element.draw(result));
		final ConnectorRouter router = new ConnectorRouter(width_px, height_px, m_margin_px);
		for(DiagramConnector connector : m_connectors) {
			final List<Point> path = connector.computePath(router, elements);
			connector.draw(result, path);
		}
		elements.stream().filter(element -> !element.isContainer()).forEach(element -> element.draw(result));
		return result;
	}
}
