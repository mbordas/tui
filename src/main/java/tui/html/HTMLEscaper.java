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

package tui.html;

import java.util.Locale;

/**
 * Makes data safe before it is written in a page, so that it can't be interpreted as HTML or Javascript by the browser.
 */
public final class HTMLEscaper {

	/** Replaces the links that would execute some code. */
	public static final String BLOCKED_URL = "#";

	private HTMLEscaper() {
	}

	public static String escapeText(String text) {
		return text.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;");
	}

	/**
	 * @param quote The character that surrounds the value: either " or '. The other one is left as is.
	 */
	public static String escapeAttribute(String value, char quote) {
		final String result = escapeText(value);
		return quote == '\'' ? result.replace("'", "&#39;") : result.replace("\"", "&quot;");
	}

	/**
	 * @return The content of a Javascript string literal (without the quotes), that can also be used inside a 'script' element.
	 */
	public static String escapeJavascript(String value) {
		return value.replace("\\", "\\\\")
				.replace("'", "\\'")
				.replace("\"", "\\\"")
				.replace("\n", "\\n")
				.replace("\r", "\\r")
				.replace("\u2028", "\\u2028")
				.replace("\u2029", "\\u2029")
				.replace("<", "\\u003c"); // Prevents "</script>" from closing the script
	}

	/**
	 * Same as {@link #escapeJavascript(String)} for a style value, in which the single quotes may already be escaped.
	 */
	static String escapeStyleForJavascript(String styleValue) {
		return escapeJavascript(styleValue.replace("\\'", "'"));
	}

	/**
	 * @return The given url, or {@link #BLOCKED_URL} when it would execute some code instead of opening a page.
	 */
	public static String sanitizeURL(String url) {
		// The browsers ignore the spaces and control characters
		final String normalized = url.replaceAll("[\\x00-\\x20]", "").toLowerCase(Locale.ROOT);
		final boolean isCode = normalized.startsWith("javascript:") || normalized.startsWith("vbscript:") || normalized.startsWith("data:");
		return isCode ? BLOCKED_URL : url;
	}
}
