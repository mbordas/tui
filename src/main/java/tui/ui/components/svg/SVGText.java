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

import java.util.Locale;

public class SVGText extends SVGComponent {

	public enum Anchor {START, MIDDLE, END}

	public enum DominantBaseline {AUTO, MIDDLE, HANGING}

	private static final int DEFAULT_FONT_SIZE_px = 16;
	private static final double AVERAGE_CHARACTER_WIDTH_em = 0.56;

	private long m_x;
	private long m_y;
	private String m_text;
	private final Anchor m_anchorAlignment;
	private DominantBaseline m_dominantBaseline = DominantBaseline.AUTO;
	private float m_fontSize_em = 1;

	public SVGText(long x, long y, String text, Anchor anchorAlignment) {
		m_x = x;
		m_y = y;
		m_text = text;
		m_anchorAlignment = anchorAlignment;
	}

	public SVGText(long x, long y, String text, Anchor anchorAlignment, DominantBaseline baseline) {
		m_x = x;
		m_y = y;
		m_text = text;
		m_anchorAlignment = anchorAlignment;
		m_dominantBaseline = baseline;
	}

	public SVGText(SVGPoint anchor, String text, Anchor anchorAlignment, DominantBaseline baseline) {
		this(anchor.x(), anchor.y(), text, anchorAlignment, baseline);
	}

	/**
	 * Gives an approximation, because the real width is only known by the browser.
	 */
	public static int estimateWidth_px(String text, float fontSize_em) {
		return (int) Math.ceil(text.length() * AVERAGE_CHARACTER_WIDTH_em * fontSize_em * DEFAULT_FONT_SIZE_px);
	}

	/**
	 * @return The same text if it fits in the given width, otherwise its start with an ellipsis.
	 */
	public static String shorten(String text, int maxWidth_px, float fontSize_em) {
		if(estimateWidth_px(text, fontSize_em) <= maxWidth_px) {
			return text;
		}
		final int maxLength = (int) (maxWidth_px / (AVERAGE_CHARACTER_WIDTH_em * fontSize_em * DEFAULT_FONT_SIZE_px));
		return text.substring(0, Math.min(text.length(), Math.max(0, maxLength - 1))).stripTrailing() + "\u2026";
	}

	public SVGText withFontSize_em(float size_em) {
		m_fontSize_em = size_em;
		return this;
	}

	@Override
	public String computeStyleAttribute() {
		return super.computeStyleAttribute()
				+ ";"
				+ String.format("text-anchor:%s;dominant-baseline:%s;",
				m_anchorAlignment.name().toLowerCase(),
				m_dominantBaseline.name().toLowerCase());
	}

	@Override
	public JsonMap toJsonMap() {
		final JsonMap result = super.toJsonMap("text");
		result.setAttribute("x", String.valueOf(m_x));
		result.setAttribute("y", String.valueOf(m_y));
		result.setAttribute(SVG.JSON_ATTRIBUTE_INNER_TEXT, m_text);
		result.setAttribute("font-size", String.format(Locale.US, "%.1fem", m_fontSize_em));
		setStyleAttribute(result);
		return result;
	}
}
