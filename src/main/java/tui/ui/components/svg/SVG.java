/* Copyright (c) 2024, Mathieu Bordas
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

import tui.html.HTMLConstants;
import tui.html.HTMLNode;
import tui.json.JsonArray;
import tui.json.JsonMap;
import tui.json.JsonObject;
import tui.json.JsonValue;
import tui.test.components.BadComponentException;
import tui.ui.components.UIComponent;
import tui.ui.components.UIRefreshableComponent;
import tui.ui.components.svg.defs.SVGMarker;
import tui.ui.components.svg.defs.SVGPatternStripes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public class SVG extends UIRefreshableComponent {

	public static final String JSON_TYPE = "svg";
	public static final String JSON_ATTRIBUTE_INNER_TEXT = "innerText";
	public static final String JSON_ATTRIBUTE_TITLE = "title";
	public static final String JSON_KEY_SUBCOMPONENTS = "components";

	public static final String JSON_KEY_CLICKABLE_ZONES = "clickableZones";
	public static final String JSON_KEY_CLICKABLE_ZONE_AREA = "area";
	public static final String JSON_KEY_CLICKABLE_ZONE_PARAMETERS = "parameters";

	public static final String JSON_KEY_HOVERING_COMPONENTS = "hoveringComponents";
	public static final String JSON_KEY_HOVERING_AREA = "area";
	public static final String JSON_KEY_HOVERING_CONNECTED_COMPONENT = "connectedComponent";

	public static final String HTML_CLASS_CONTAINER = "tui-container-svg";
	public static final String HTML_CLASS_CLICKABLE_ZONE = "tui-svg-clickable";
	public static final String HTML_ATTRIBUTE_CLICKABLE_ZONE_PARAMETERS = "parameters";
	public static final String HTML_CLASS_HOVERING_ZONE = "tui-svg-hovering";
	public static final String HTML_ATTRIBUTE_HOVERING_CONNECTED_COMPONENT_TUID = "connectedTUID";

	private final List<SVGComponent> m_markers = new ArrayList<>();
	private final List<SVGComponent> m_patterns = new ArrayList<>();
	private final List<SVGComponent> m_components = new ArrayList<>();
	private final List<ClickableZone> m_clickableZones = new ArrayList<>();
	private final List<HoveringEntry> m_hoveringEntries = new ArrayList<>();
	private long m_width_px;
	private long m_height_px;
	private ViewBox m_viewBox = null;

	private final Collection<UIRefreshableComponent> m_connectedComponents = new ArrayList<>();

	record ViewBox(long x, long y, long width, long height) {
		String toAttributeValue() {
			return String.format("%d %d %d %d", x, y, width, height);
		}
	}

	public SVG(long width_px, long height_px) {
		m_width_px = width_px;
		m_height_px = height_px;
	}

	public UIRefreshableComponent connectListener(UIRefreshableComponent component) {
		if(component.getSource() == null) {
			throw new BadComponentException("%s must have a source set for reload events.", UIRefreshableComponent.class.getSimpleName());
		}
		m_connectedComponents.add(component);
		return component;
	}

	public record ClickableZone(SVGComponent area, Map<String, String> parameters) {
	}

	public record HoveringEntry(SVGComponent area, SVGComponent componentToShow) {
	}

	public void addClickableZone(SVGComponent area, Map<String, String> parameters) {
		m_clickableZones.add(new ClickableZone(area, parameters));
	}

	public void addHoveringZone(SVGComponent area, SVGComponent componentToShow) {
		m_hoveringEntries.add(new HoveringEntry(area, componentToShow));
	}

	public long getWidth_px() {
		return m_width_px;
	}

	public long getHeight_px() {
		return m_height_px;
	}

	public SVGMarker addMarker(SVGMarker marker) {
		m_markers.add(marker);
		return marker;
	}

	public SVGPatternStripes addStripes(SVGPatternStripes stripes) {
		m_patterns.add(stripes);
		return stripes;
	}

	public <C extends SVGComponent> C add(C component) {
		m_components.add(component);
		return component;
	}

	/**
	 * Defines the area, in the coordinates used by the components, that is scaled to fit the size of this SVG.
	 * Without a view box, one unit is one pixel.
	 */
	public void setViewBox(long x, long y, long width, long height) {
		m_viewBox = new ViewBox(x, y, width, height);
	}

	/**
	 * Here we translate a {@link JsonMap} into {@link HTMLNode}, which is the exact same process that should be done at browser side
	 * by the Javascript.
	 */
	@Override
	public HTMLNode toHTMLNode() {
		final ContainedElement containedElement = createContainedNode("svg", HTML_CLASS_CONTAINER);

		final HTMLNode svgElement = containedElement.element();
		final JsonMap jsonMap = toJsonMap();
		for(Map.Entry<String, JsonValue<?>> attribute : jsonMap.getAttributes().entrySet()) {
			if(!attribute.getKey().equals(HTMLConstants.ATTRIBUTE_ID)) {
				svgElement.setAttribute(attribute.getKey(), attribute.getValue().toString());
			}
		}

		for(JsonObject component : jsonMap.getArray(JSON_KEY_SUBCOMPONENTS).getItems()) {
			svgElement.append(toHTMLNode(component));
		}

		for(JsonObject component : jsonMap.getArray(JSON_KEY_CLICKABLE_ZONES).getItems()) {
			if(component instanceof JsonMap zoneMap) {
				final HTMLNode zoneHTML = svgElement.append(toHTMLNode(zoneMap.getMap(JSON_KEY_CLICKABLE_ZONE_AREA)));
				zoneHTML.addClass(HTML_CLASS_CLICKABLE_ZONE);
				zoneHTML.setAttribute(HTML_ATTRIBUTE_CLICKABLE_ZONE_PARAMETERS,
						zoneMap.getArray(JSON_KEY_CLICKABLE_ZONE_PARAMETERS).toJson());
				zoneHTML.setDecorateAttributesWithSimpleQuotes(true);
			} else {
				throw new IllegalArgumentException("Bad json map");
			}
		}

		for(JsonObject component : jsonMap.getArray(JSON_KEY_HOVERING_COMPONENTS).getItems()) {
			if(component instanceof JsonMap zoneMap) {
				final JsonMap connectedComponentJsonMap = zoneMap.getMap(JSON_KEY_HOVERING_CONNECTED_COMPONENT);
				final String connectedComponentTUID = connectedComponentJsonMap.getAttribute("id");
				svgElement.append(toHTMLNode(connectedComponentJsonMap));

				final HTMLNode zoneHTML = svgElement.append(toHTMLNode(zoneMap.getMap(JSON_KEY_HOVERING_AREA)));
				zoneHTML.addClass(HTML_CLASS_HOVERING_ZONE);
				zoneHTML.setAttribute(HTML_ATTRIBUTE_HOVERING_CONNECTED_COMPONENT_TUID, connectedComponentTUID);
			} else {
				throw new IllegalArgumentException("Bad json map");
			}
		}

		return containedElement.getHigherNode();
	}

	public static HTMLNode toHTMLNode(JsonObject json) {
		final HTMLNode result = new HTMLNode(json.getType());

		if(json instanceof JsonMap map) {
			for(Map.Entry<String, JsonValue<?>> attribute : map.getAttributes().entrySet()) {
				final String key = attribute.getKey();
				if(JSON_ATTRIBUTE_INNER_TEXT.equals(key)) {
					result.setText(attribute.getValue().toString());
				} else if(JSON_ATTRIBUTE_TITLE.equals(key)) {
					result.append(new HTMLNode("title").setText(attribute.getValue().toString()));
				} else {
					result.setAttribute(key, attribute.getValue().toString());
				}
			}
			for(Map.Entry<String, JsonMap> submap : map.getMaps().entrySet()) {
				result.append(toHTMLNode(submap.getValue()));
			}
			for(Map.Entry<String, JsonArray> subarray : map.getArrays().entrySet()) {
				final JsonArray array = subarray.getValue();
				for(JsonObject item : array.getItems()) {
					result.append(toHTMLNode(item));
				}
			}
		} else if(json instanceof JsonArray array) {
			final HTMLNode child = result.createChild(array.getType());
			for(JsonObject item : array.getItems()) {
				child.append(toHTMLNode(item));
			}
		}

		return result;
	}

	public String toURLForCSS() {
		return "data:image/svg+xml;utf8," + toHTMLNode().toHTML()
				.replaceAll("\n", "")
				.replaceAll("\"", "'")
				.replaceAll("#", "%23")
				.replaceAll("<svg ", "<svg xmlns='http://www.w3.org/2000/svg' ");
	}

	@Override
	public JsonMap toJsonMap() {
		final JsonMap result = new JsonMap(JSON_TYPE);
		if(hasSource()) {
			result.setAttribute(HTMLConstants.ATTRIBUTE_ID, HTMLConstants.toId(getTUID()));
			result.setAttribute(ATTRIBUTE_SOURCE, getSource());
			result.setAttribute(ATTRIBUTE_REFRESH_ON_RESIZE, m_refreshOnWidthResize);
		}

		if(m_refreshOnWidthResize) {
			// When the refresh-on-width-resize is enabled, the size of the SVG has to be defined by its viewbox and not by
			// direct width and height values.
			final ViewBox viewBox = m_viewBox != null ? m_viewBox : new ViewBox(0, 0, m_width_px, m_height_px);
			result.setAttribute("viewBox", viewBox.toAttributeValue());
			result.setAttribute("preserveAspectRatio", "none");
		} else {
			result.setAttribute("width", m_width_px);
			result.setAttribute("height", m_height_px);
			if(m_viewBox != null) {
				result.setAttribute("viewBox", m_viewBox.toAttributeValue());
			}
		}

		final JsonArray components = result.createArray(JSON_KEY_SUBCOMPONENTS);
		if(!m_markers.isEmpty() || !m_patterns.isEmpty()) {
			components.add(createDefs(m_markers, m_patterns));
		}
		for(SVGComponent component : m_components) {
			components.add(component.toJsonMap());
		}

		appendClickableComponents(result);
		appendHoveringComponents(result);

		if(!m_connectedComponents.isEmpty()) {
			result.setAttribute(HTMLConstants.ATTRIBUTE_REFRESH_LISTENERS, getTUIsSeparatedByComa(m_connectedComponents));
		}
		appendParameters(result);

		applyCustomStyle(result);
		applyCustomTag(result);

		return result;
	}

	private void appendClickableComponents(JsonMap result) {
		final JsonArray clickableComponents = result.createArray(JSON_KEY_CLICKABLE_ZONES);
		for(ClickableZone clickableZone : m_clickableZones) {
			final JsonMap zoneJsonMap = new JsonMap("clickableZone");
			final JsonMap areaMap = clickableZone.area().toJsonMap();
			areaMap.removeAttribute("style");
			zoneJsonMap.setChild(JSON_KEY_CLICKABLE_ZONE_AREA, areaMap);

			final JsonArray zoneParametersJsonArray = new JsonArray();
			for(Map.Entry<String, String> parameter : clickableZone.parameters().entrySet()) {
				final JsonMap parameterJsonMap = new JsonMap(null);
				parameterJsonMap.setAttribute("name", parameter.getKey());
				parameterJsonMap.setAttribute("value", parameter.getValue());
				zoneParametersJsonArray.add(parameterJsonMap);
			}
			zoneJsonMap.setChild(JSON_KEY_CLICKABLE_ZONE_PARAMETERS, zoneParametersJsonArray);
			clickableComponents.add(zoneJsonMap);
		}
	}

	private void appendHoveringComponents(JsonMap result) {
		final JsonArray hoveringComponents = result.createArray(JSON_KEY_HOVERING_COMPONENTS);
		for(HoveringEntry hoveringEntry : m_hoveringEntries) {
			final JsonMap entryJsonMap = new JsonMap("hoveringZone");

			final JsonMap areaJsonMap = hoveringEntry.area.toJsonMap();
			entryJsonMap.setChild(JSON_KEY_HOVERING_AREA, areaJsonMap);

			hoveringEntry.componentToShow.setTUID(UIComponent.newTUID());
			hoveringEntry.componentToShow.hide();
			final JsonMap componentToShowJsonMap = hoveringEntry.componentToShow.toJsonMap();
			entryJsonMap.setChild(JSON_KEY_HOVERING_CONNECTED_COMPONENT, componentToShowJsonMap);

			hoveringComponents.add(entryJsonMap);
		}
	}

	private static JsonMap createDefs(Collection<? extends SVGComponent>... reusableCollections) {
		final JsonMap result = new JsonMap("defs");
		final JsonArray components = result.createArray(JSON_KEY_SUBCOMPONENTS);
		for(Collection<? extends SVGComponent> reusableCollection : reusableCollections) {
			for(SVGComponent reusable : reusableCollection) {
				components.add(reusable.toJsonMap());
			}
		}
		return result;
	}
}
