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
import tui.ui.components.svg.SVGComponent;
import tui.ui.components.svg.SVGPoint;
import tui.ui.components.svg.SVGText;
import tui.ui.components.svg.diagram.ConnectorRouter.Box;
import tui.ui.components.svg.diagram.ConnectorRouter.Point;
import tui.utils.TUIColors;
import tui.utils.TUIColors.ColorHSL;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * A shape of a diagram, with a short text inside. It is created by the {@link DiagramBuilder}.
 * <p>
 * It can contain other elements, that are added with {@link #addRectangle} and {@link #addCircle}. In this case its text is written at the
 * top, and the lines from or to the inner elements can cross it.
 */
public abstract class DiagramElement {

	private static final float FONT_SIZE_em = 0.9f;
	private static final int TEXT_PADDING_px = 6;
	private static final int CONTAINER_TITLE_HEIGHT_px = 24;

	/**
	 * One end of a connector.
	 */
	public record Attachment(DiagramElement element, AttachPoint point) {
	}

	private final String m_text;
	private final List<DiagramElement> m_content = new ArrayList<>();
	private DiagramElement m_container = null;
	private Color m_fillColor = new ColorHSL(225, 60, 95).toRGB();
	private Color m_borderColor = new ColorHSL(225, 60, 42).toRGB();
	private int m_borderWidth_px = 1;
	private Color m_textColor = null;

	DiagramElement(String text) {
		m_text = text;
	}

	static void checkSize(int size_px) {
		if(size_px <= 0) {
			throw new UIConfigurationException("Bad size for the element of a diagram: %d", size_px);
		}
	}

	abstract Box getBounds();

	/**
	 * @return The point that gives the position of this element. The positions of the inner elements are relative to it.
	 */
	abstract Point getOrigin();

	// CONTENT

	/**
	 * Adds an element inside this one. Its position is relative to the top left corner of this element, or to its center if it is a circle.
	 *
	 * @param x_px Position of the left side.
	 * @param y_px Position of the top side.
	 * @param text Shortened if it is too long, then the whole text is displayed when hovering.
	 */
	public DiagramRectangle addRectangle(int x_px, int y_px, int width_px, int height_px, @NotNull String text) {
		return add(new DiagramRectangle(getOrigin().x() + x_px, getOrigin().y() + y_px, width_px, height_px, text));
	}

	/**
	 * Adds an element inside this one. Its position is relative to the top left corner of this element, or to its center if it is a circle.
	 *
	 * @param text Shortened if it is too long, then the whole text is displayed when hovering.
	 */
	public DiagramCircle addCircle(int centerX_px, int centerY_px, int radius_px, @NotNull String text) {
		return add(new DiagramCircle(getOrigin().x() + centerX_px, getOrigin().y() + centerY_px, radius_px, text));
	}

	private <E extends DiagramElement> E add(E element) {
		if(!getBounds().contains(element.getBounds())) {
			throw new UIConfigurationException("The element '%s' does not fit inside '%s'", ((DiagramElement) element).m_text, m_text);
		}
		((DiagramElement) element).m_container = this;
		m_content.add(element);
		return element;
	}

	boolean isContainer() {
		return !m_content.isEmpty();
	}

	/** Also true when there are other elements in between. */
	boolean isAround(DiagramElement other) {
		for(DiagramElement container = other.m_container; container != null; container = container.m_container) {
			if(container == this) {
				return true;
			}
		}
		return false;
	}

	DiagramElement getRoot() {
		return m_container == null ? this : m_container.getRoot();
	}

	/** This element, then all the ones it contains. */
	Stream<DiagramElement> streamWithContent() {
		return Stream.concat(Stream.of(this), m_content.stream().flatMap(DiagramElement::streamWithContent));
	}

	// GEOMETRY

	/**
	 * @return The coordinates of the given attach point, in the resulting SVG.
	 */
	public abstract SVGPoint getPoint(@NotNull AttachPoint point);

	/**
	 * @return The intersection between the border and the line that goes from the center to the given point.
	 */
	abstract SVGPoint getBorderPoint(SVGPoint target);

	/**
	 * Creates the outline of this element. It can be used as the area of {@link SVG#addClickableZone} or {@link SVG#addHoveringZone}, after a
	 * call to {@link SVGComponent#setTransparent()}.
	 */
	public abstract SVGComponent createShape();

	/**
	 * Chooses where a line is connected, see {@link DiagramBuilder#connect(Attachment, Attachment)}.
	 */
	public Attachment at(@NotNull AttachPoint point) {
		return new Attachment(this, point);
	}

	public DiagramElement withFillColor(@NotNull Color color) {
		m_fillColor = color;
		return this;
	}

	public DiagramElement withFillColor(@NotNull ColorHSL color) {
		return withFillColor(color.toRGB());
	}

	public DiagramElement withBorderColor(@NotNull Color color) {
		m_borderColor = color;
		return this;
	}

	public DiagramElement withBorderColor(@NotNull ColorHSL color) {
		return withBorderColor(color.toRGB());
	}

	/**
	 * @param width_px There is no border when it is zero.
	 */
	public DiagramElement withBorderWidth(int width_px) {
		if(width_px < 0) {
			throw new UIConfigurationException("Bad width for the border of an element: %d", width_px);
		}
		m_borderWidth_px = width_px;
		return this;
	}

	/**
	 * By default, the text is either black or white, depending on the color of the element.
	 */
	public DiagramElement withTextColor(@NotNull Color color) {
		m_textColor = color;
		return this;
	}

	public DiagramElement withTextColor(@NotNull ColorHSL color) {
		return withTextColor(color.toRGB());
	}

	void draw(SVG svg) {
		svg.add(createShape()).withFillColor(m_fillColor)
				.withStrokeColor(m_borderWidth_px == 0 ? null : m_borderColor)
				.withStrokeWidth(m_borderWidth_px);
		if(m_text.isEmpty()) {
			return;
		}
		final Box bounds = getBounds();
		final SVGPoint center = getPoint(AttachPoint.CENTER);
		final String text = SVGText.shorten(m_text, bounds.right() - bounds.left() - 2 * TEXT_PADDING_px, FONT_SIZE_em);
		final long y_px = isContainer() ? bounds.top() + CONTAINER_TITLE_HEIGHT_px / 2 : center.y();
		final SVGComponent component = svg.add(new SVGText(center.x(), y_px, text, SVGText.Anchor.MIDDLE, SVGText.DominantBaseline.MIDDLE)
						.withFontSize_em(FONT_SIZE_em))
				.withStrokeColor(null)
				.withFillColor(m_textColor != null ? m_textColor : TUIColors.computeContrastColor(m_fillColor));
		if(!text.equals(m_text)) {
			component.withTitle(m_text);
		}
	}
}
