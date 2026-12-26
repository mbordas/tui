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

import tui.json.JsonArray;
import tui.json.JsonMap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An SVG element whose attributes are written exactly as they were read by the {@link SVGParser}. Contrary to the other components, no
 * default style is added, so that the undefined properties are inherited from the parent element. The styling methods of
 * {@link SVGComponent} have no effect here, that is why this class is not public.
 */
final class SVGRawComponent extends SVGComponent {

	private final String m_tagName;
	private final Map<String, String> m_attributes;
	private final List<SVGRawComponent> m_children = new ArrayList<>();

	SVGRawComponent(String tagName, Map<String, String> attributes) {
		m_tagName = tagName;
		m_attributes = new LinkedHashMap<>(attributes);
	}

	void add(SVGRawComponent child) {
		m_children.add(child);
	}

	SVGRawComponent copy() {
		final SVGRawComponent result = new SVGRawComponent(m_tagName, m_attributes);
		for(SVGRawComponent child : m_children) {
			result.add(child.copy());
		}
		return result;
	}

	/**
	 * Defines the value of 'currentColor' for this element and its children. It has to be a style property: the attribute 'color' would be
	 * overridden by the stylesheet of the page.
	 */
	void setCurrentColor(String cssColor) {
		final String property = "color:" + cssColor;
		m_attributes.merge("style", property, (style, added) -> style + ";" + added);
	}

	@Override
	public JsonMap toJsonMap() {
		final JsonMap result = super.toJsonMap(m_tagName);
		for(Map.Entry<String, String> attribute : m_attributes.entrySet()) {
			result.setAttribute(attribute.getKey(), attribute.getValue());
		}
		if(SVGGroup.JSON_TYPE.equals(m_tagName)) {
			final JsonArray children = result.createArray(SVG.JSON_KEY_SUBCOMPONENTS);
			for(SVGRawComponent child : m_children) {
				children.add(child.toJsonMap());
			}
		}
		return result;
	}
}
