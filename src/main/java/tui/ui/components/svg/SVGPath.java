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

package tui.ui.components.svg;

import tui.json.JsonMap;
import tui.ui.components.svg.defs.SVGMarker;

import java.util.Locale;

public class SVGPath extends SVGComponent {

	private StringBuilder m_drawing = new StringBuilder();
	private SVGMarker m_markerAtStart = null;
	private SVGMarker m_markerAtMiddle = null;
	private SVGMarker m_markerAtEnd = null;

	public SVGPath(long startX, long startY) {
		m_drawing.append(String.format("M%d,%d", startX, startY));
	}

	/**
	 * Same as {@link #SVGPath(long, long)}, for shapes that need to be more precise than one pixel.
	 */
	public SVGPath(double startX, double startY) {
		m_drawing.append(String.format(Locale.US, "M%.2f,%.2f", startX, startY));
	}

	public SVGPath lineRelative(long x, long y) {
		m_drawing.append(String.format(" l%d,%d", x, y));
		return this;
	}

	public SVGPath lineAbsolute(long x, long y) {
		m_drawing.append(String.format(" L%d,%d", x, y));
		return this;
	}

	public SVGPath lineAbsolute(double x, double y) {
		m_drawing.append(String.format(Locale.US, " L%.2f,%.2f", x, y));
		return this;
	}

	/**
	 * Draws a circular arc from the current point to the given one.
	 *
	 * @param sweepFlag True to turn clockwise.
	 */
	public SVGPath arcAbsolute(double radius, boolean largeArcFlag, boolean sweepFlag, double x, double y) {
		m_drawing.append(String.format(Locale.US, " A%.2f,%.2f,0,%d,%d,%.2f,%.2f", radius, radius, largeArcFlag ? 1 : 0,
				sweepFlag ? 1 : 0, x, y));
		return this;
	}

	/**
	 * Draws a cubic Bezier curve from the current point to (x,y).
	 *
	 * @param controlX1 Together with controlY1, gives the direction of the curve at its start.
	 * @param controlX2 Together with controlY2, gives the direction of the curve at its end.
	 */
	public SVGPath curveAbsolute(double controlX1, double controlY1, double controlX2, double controlY2, double x, double y) {
		m_drawing.append(String.format(Locale.US, " C%.2f,%.2f,%.2f,%.2f,%.2f,%.2f", controlX1, controlY1, controlX2, controlY2, x, y));
		return this;
	}

	public SVGPath arcRelative(long rx, long ry, long rotation, boolean largeArcFlag, boolean sweepFlag, long x, long y) {
		m_drawing.append(String.format(" a%d,%d,%d,%d,%d,%d,%d", rx, ry, rotation, largeArcFlag ? 1 : 0, sweepFlag ? 1 : 0, x, y));
		return this;
	}

	public SVGPath withMarkerAtStart(SVGMarker marker) {
		m_markerAtStart = marker;
		return this;
	}

	public SVGPath withMarkerAtMiddle(SVGMarker marker) {
		m_markerAtMiddle = marker;
		return this;
	}

	public SVGPath withMarkerAtEnd(SVGMarker marker) {
		m_markerAtEnd = marker;
		return this;
	}

	public SVGPath close() {
		m_drawing.append(" Z");
		return this;
	}

	@Override
	public String computeStyleAttribute() {
		String result = super.computeStyleAttribute();
		if(m_markerAtStart != null) {
			result += String.format("marker-start:url(#%s);", m_markerAtStart.getId());
		}
		if(m_markerAtMiddle != null) {
			result += String.format("marker-mid:url(#%s);", m_markerAtMiddle.getId());
		}
		if(m_markerAtEnd != null) {
			result += String.format("marker-end:url(#%s);", m_markerAtEnd.getId());
		}
		return result;
	}

	@Override
	public JsonMap toJsonMap() {
		final JsonMap result = super.toJsonMap("path");
		result.setAttribute("d", m_drawing.toString());
		setStyleAttribute(result);
		return result;
	}
}
