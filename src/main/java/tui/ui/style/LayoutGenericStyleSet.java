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

package tui.ui.style;

import tui.ui.components.svg.SVG;
import tui.utils.TUIColors;

import java.awt.*;
import java.util.function.BiConsumer;

/**
 * This class stores the style properties (except for text). It is used for normal style and hover style as well.
 */
public class LayoutGenericStyleSet {

	private StyleSet.Icon m_icon = null;
	private String m_backgroundColor = null;
	private String m_borderStyle = null;
	private String m_borderColor = null;
	private String m_borderWidth = null;
	private String m_borderRadius_px = null;
	private String m_boxShadow = null;

	private String m_cursor = null;

	private Style.Padding m_padding = null;
	private Style.Margin m_margin = null;
	private String m_width = null;
	private String m_height = null;
	private String m_display = null;
	private String m_pageBreak = null;

	public LayoutGenericStyleSet setDisplayInlineBlock() {
		m_display = "inline-block";
		return this;
	}

	public LayoutGenericStyleSet setIcon(SVG svg) {
		m_icon = new StyleSet.Icon(svg);
		return this;
	}

	public LayoutGenericStyleSet setNoBorder() {
		m_borderStyle = "none";
		return this;
	}

	public LayoutGenericStyleSet setBorderColor(TUIColors.ColorHSL color) {
		return setBorderColor(TUIColors.toCSSHex(color));
	}

	public LayoutGenericStyleSet setBorderColor(Color color) {
		return setBorderColor(TUIColors.toCSSHex(color));
	}

	public LayoutGenericStyleSet setBorderColor(String cssValue) {
		m_borderColor = cssValue;
		m_borderStyle = "solid";
		return this;
	}

	public LayoutGenericStyleSet setBorderWidth_px(int top, int right, int bottom, int left) {
		m_borderWidth = String.format("%dpx %dpx %dpx %dpx", top, right, bottom, left);
		return this;
	}

	public LayoutGenericStyleSet setBorderWidth_px(int width_px) {
		m_borderWidth = String.format("%dpx", width_px);
		return this;
	}

	public LayoutGenericStyleSet setBorderRadius_px(int radius_px) {
		m_borderRadius_px = String.format("%dpx", radius_px);
		return this;
	}

	public LayoutGenericStyleSet setBorderRadius_px(int topLeftRadius_px, int topRightRadius_px, int bottomRightRadius_px,
			int bottomLeftRadius_px) {
		m_borderRadius_px = String.format("%dpx %dpx %dpx %dpx",
				topLeftRadius_px, topRightRadius_px, bottomRightRadius_px, bottomLeftRadius_px);
		return this;
	}

	public LayoutGenericStyleSet setBoxShadow(int x_px, int y_px, int blurRadius_px, int spreadRadius_px, TUIColors.ColorHSL color) {
		m_boxShadow = String.format("%dpx %dpx %dpx %dpx %s", x_px, y_px, blurRadius_px, spreadRadius_px, TUIColors.toCSSHex(color));
		return this;
	}

	public LayoutGenericStyleSet setNoBoxShadow() {
		m_boxShadow = "none";
		return this;
	}

	public LayoutGenericStyleSet setCursorPointingHand() {
		m_cursor = "pointer";
		return this;
	}

	public LayoutGenericStyleSet setBackgroundColor(String cssValue) {
		m_backgroundColor = cssValue;
		return this;
	}

	public LayoutGenericStyleSet setBackgroundColor(Color color) {
		m_backgroundColor = TUIColors.toCSSHex(color);
		return this;
	}

	public LayoutGenericStyleSet setBackgroundColor(TUIColors.ColorHSL color) {
		m_backgroundColor = TUIColors.toCSSHex(color);
		return this;
	}

	public LayoutGenericStyleSet setNoBackground() {
		m_backgroundColor = "transparent";
		return this;
	}

	public LayoutGenericStyleSet setPadding(int top, int right, int bottom, int left) {
		m_padding = new Style.Padding(top, right, bottom, left);
		return this;
	}

	public LayoutGenericStyleSet setMargin(int top, int right, int bottom, int left) {
		m_margin = new Style.Margin(top, right, bottom, left);
		return this;
	}

	public LayoutGenericStyleSet setWidth_px(int width_px) {
		m_width = String.format("%dpx", width_px);
		return this;
	}

	public LayoutGenericStyleSet setWidth_percent(int width_percent) {
		m_width = String.format("%d%%", width_percent);
		return this;
	}

	public LayoutGenericStyleSet setWidthAuto() {
		m_width = "auto";
		return this;
	}

	public LayoutGenericStyleSet setWidthFitContent() {
		m_width = "fit-content";
		return this;
	}

	public LayoutGenericStyleSet setHeight_px(int height_px) {
		m_height = String.format("%dpx", height_px);
		return this;
	}

	public LayoutGenericStyleSet setHeight_percent(int height_percent) {
		m_height = String.format("%d%%", height_percent);
		return this;
	}

	public LayoutGenericStyleSet setAvoidPageBreak() {
		m_pageBreak = "avoid";
		return this;
	}

	<T> void apply(T node, BiConsumer<T, StyleSet.Property> setter) {
		StyleSet.setStylePropertyIfDefined(node, "background-color", m_backgroundColor, setter);
		StyleSet.setStylePropertyIfDefined(node, "border-style", m_borderStyle, setter);
		StyleSet.setStylePropertyIfDefined(node, "border-color", m_borderColor, setter);
		StyleSet.setStylePropertyIfDefined(node, "border-width", m_borderWidth, setter);
		StyleSet.setStylePropertyIfDefined(node, "border-radius", m_borderRadius_px, setter);
		StyleSet.setStylePropertyIfDefined(node, "box-shadow", m_boxShadow, setter);

		StyleSet.setStylePropertyIfDefined(node, "cursor", m_cursor, setter);
		StyleSet.setStylePropertyIfDefined(node, "width", m_width, setter);
		StyleSet.setStylePropertyIfDefined(node, "height", m_height, setter);
		StyleSet.setStylePropertyIfDefined(node, "display", m_display, setter);
		StyleSet.setStylePropertyIfDefined(node, "page-break-inside", m_pageBreak, setter);

		if(m_margin != null) {
			StyleSet.setStylePropertyIfDefined(node, "margin", String.format("%dpx %dpx %dpx %dpx",
					m_margin.top_px(), m_margin.right_px(), m_margin.bottom_px(), m_margin.left_px()), setter);
		}
		if(m_padding != null) {
			StyleSet.setStylePropertyIfDefined(node, "padding", String.format("%dpx %dpx %dpx %dpx",
					m_padding.top_px(), m_padding.right_px(), m_padding.bottom_px(), m_padding.left_px()), setter);
		}
		if(m_icon != null) {
			m_icon.applyStyle(node, setter);
		}
	}
}
