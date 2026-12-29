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

package tui.test;

import org.jetbrains.annotations.NotNull;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.interactions.Actions;
import tui.html.HTMLFetchErrorMessage;
import tui.test.components.TFormTest;
import tui.test.components.TModalFormTest;
import tui.test.components.TSearchTest;
import tui.test.components.TSectionTest;
import tui.test.components.TTableTest;
import tui.ui.components.NavButton;
import tui.ui.components.NavLink;
import tui.ui.components.Paragraph;
import tui.ui.components.RefreshButton;
import tui.ui.components.Table;
import tui.ui.components.UIComponent;
import tui.ui.components.form.Form;
import tui.ui.components.form.ModalForm;
import tui.ui.components.form.Search;
import tui.ui.components.layout.TabbedFlow;
import tui.ui.components.layout.VerticalFlow;
import tui.ui.components.layout.VerticalScroll;

import javax.annotation.Nullable;
import java.io.Closeable;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

import static tui.test.components.TFormTest.getFieldLabel;
import static tui.test.components.TFormTest.getFieldName;

public class Browser implements Closeable {

	private final FirefoxDriver m_driver;
	private final String m_host;

	public Browser(int port) {
		this(port, true);
	}

	/**
	 * @param withGUI Set it to false when running on a headless server.
	 */
	public Browser(int port, boolean withGUI) {
		m_host = String.format("http://localhost:%d", port);
		final FirefoxOptions options = new FirefoxOptions();
		// The date inputs follow the format of the host (day first in French), instead of the language of Firefox.
		options.addPreference("intl.regional_prefs.use_os_locales", true);
		if(!withGUI) {
			options.addArguments("--headless");
			options.addArguments("--disable-gpu");
		}

		m_driver = new FirefoxDriver(options);
	}

	public void open(String target) {
		if(target.startsWith("/")) {
			m_driver.get(m_host + target);
		} else {
			m_driver.get(m_host + "/" + target);
		}

		// This JavaScript injection will probably be too late to catch errors thrown during the loading of the page.
		// But we can't do it before opening the page with 'driver.get()' because this resets the running JavaScript of the current window.
		instrumentJavascriptErrorsHandling();
	}

	public String getCurrentURL() {
		return m_driver.getCurrentUrl();
	}

	public String getTitle() {
		return m_driver.getTitle();
	}

	public Collection<String> getWindowHandles() {
		return m_driver.getWindowHandles();
	}

	/**
	 * Open the first tab found other than the current one.
	 */
	public void switchTab() {
		final String currentHandle = m_driver.getWindowHandle();
		for(String handle : m_driver.getWindowHandles()) {
			if(!handle.equals(currentHandle)) {
				m_driver.switchTo().window(handle);
				break;
			}
		}
	}

	public void close() {
		m_driver.quit();
		try {
			Thread.sleep(100);
		} catch(InterruptedException e) {
			throw new RuntimeException(e);
		}
	}

	public void waitClosedManually() {
		while(true) {
			try {
				m_driver.getTitle();
				Thread.sleep(500);
			} catch(Throwable t) {
				break;
			}
		}
	}

	// SECTIONS

	public List<WebElement> getSections() {
		return m_driver.findElements(By.tagName("section"));
	}

	public WebElement getSection(String title) {
		final Optional<WebElement> anySectionElement = getSections().stream()
				.filter(WebElement::isDisplayed)
				.filter((element) -> title.equals(TSectionTest.getTitle(element)))
				.findAny();

		if(anySectionElement.isPresent()) {
			return anySectionElement.get();
		} else {
			throw new RuntimeException("Section element not found: " + title);
		}
	}

	// PARAGRAPHS

	public List<WebElement> getParagraphs() {
		return m_driver.findElements(By.tagName("p"));
	}

	public List<WebElement> getParagraphsWithText() {
		return getParagraphs().stream()
				.filter((paragraph) -> !paragraph.getText().isEmpty())
				.toList();
	}

	// NAVLINKS

	public List<WebElement> getNavLinks() {
		return m_driver.findElements(By.className(NavLink.HTML_CLASS));
	}

	// NAVBUTTONS

	public List<WebElement> getNavButtons() {
		return m_driver.findElements(By.className(NavButton.HTML_CLASS));
	}

	// REFRESH BUTTONS

	public void clickRefreshButton(String label) {
		final WebElement button = getRefreshButton(label);
		button.click();
	}

	public List<WebElement> getRefreshButtons() {
		return m_driver.findElements(By.className(RefreshButton.HTML_CLASS));
	}

	public WebElement getRefreshButton(String label) {
		final Optional<WebElement> anyButton = getRefreshButtons().stream()
				.filter((element) -> label.equals(element.getText()))
				.findAny();
		if(anyButton.isPresent()) {
			return anyButton.get();
		} else {
			throw new RuntimeException("RefreshButton element not found with label: " + label);
		}
	}

	// TABLES

	public WebElement getTable(String title) {
		final Optional<WebElement> anyTableElement = getTables().stream()
				.filter(WebElement::isDisplayed)
				.filter((element) -> title.equals(TTableTest.getTitle(element)))
				.findAny();

		if(anyTableElement.isPresent()) {
			return anyTableElement.get();
		} else {
			throw new RuntimeException("Table element not found: " + title);
		}
	}

	private WebElement getTableNavigation(String title) {
		final WebElement tableElement = getTable(title);
		final WebElement tableContainer = getParent(tableElement);
		return tableContainer.findElement(By.className(Table.HTML_CLASS_NAVIGATION));
	}

	public WebElement getTableNavigationButtonPrevious(String tableTitle) {
		return getTableNavigationButton(tableTitle, "<");
	}

	public WebElement getTableNavigationButtonNext(String tableTitle) {
		return getTableNavigationButton(tableTitle, ">");
	}

	public String getTableNavigationLocationText(String tableTitle) {
		final WebElement tableNavigation = getTableNavigation(tableTitle);
		final WebElement span = tableNavigation.findElement(By.tagName("span"));
		return span.getText();
	}

	private WebElement getTableNavigationButton(String tableTitle, String label) {
		final WebElement tableNavigation = getTableNavigation(tableTitle);
		final Optional<WebElement> anyButton = tableNavigation.findElements(By.tagName("button")).stream()
				.filter((button) -> button.getText().equals(label))
				.findAny();
		if(anyButton.isEmpty()) {
			throw new NullPointerException(String.format("Table navigation button '%s' not found.", label));
		} else {
			return anyButton.get();
		}
	}

	public List<WebElement> getTables() {
		return m_driver.findElements(By.tagName("table"));
	}

	@Nullable
	public WebElement getTableCellByText(WebElement table, Predicate<String> conditionOnText) {
		final List<WebElement> cells = table.findElements(By.tagName("td"));
		final Optional<WebElement> anyCell = cells.stream()
				.filter((cell) -> {
					final List<WebElement> spans = cell.findElements(By.tagName(Paragraph.Text.HTML_TAG));
					return spans.stream().anyMatch((span) -> conditionOnText.test(span.getText()));
				})
				.findAny();
		return anyCell.orElse(null);
	}

	//
	// SVG
	//

	public List<WebElement> getSVGs() {
		return m_driver.findElements(By.tagName("svg"));
	}

	//
	// PANELS
	//

	public List<WebElement> getPanels() {
		return m_driver.findElements(By.className("tui-panel"));
	}

	// IMAGES

	public List<WebElement> getImages() {
		return m_driver.findElements(By.tagName("img"));
	}

	// SEARCH

	public List<WebElement> getSearches() {
		return m_driver.findElements(By.className(Search.HTML_CLASS));
	}

	public WebElement getSearch(String title) {
		final Optional<WebElement> anySearchElement = getSearches().stream()
				.filter(WebElement::isDisplayed)
				.filter((element) -> title.equals(TSearchTest.getTitle(element)))
				.findAny();

		if(anySearchElement.isPresent()) {
			return anySearchElement.get();
		} else {
			throw new RuntimeException("Search element not found: " + title);
		}
	}

	public Collection<WebElement> getSearchFields(String searchTitle) {
		final WebElement searchElement = getSearch(searchTitle);
		return TSearchTest.getFields(searchElement);
	}

	public void typeSearch(@NotNull String title, @NotNull String parameterName, String value) {
		final WebElement searchElement = getSearch(title);
		for(WebElement inputElement : searchElement.findElements(By.tagName("input"))) {
			if(parameterName.equals(inputElement.getAttribute("name"))) {
				inputElement.sendKeys(value);
				return;
			}
		}
		throw new RuntimeException("Search input element not found: " + parameterName);
	}

	public void selectSearchRadio(String searchTitle, String name, String option) {
		final Optional<WebElement> anyInput = getSearchFields(searchTitle).stream()
				.filter((inputElement) ->
						name.equals(inputElement.getAttribute("name"))
								&& inputElement.getAttribute("type").equals("radio")
								&& inputElement.getAttribute("value").equals(option))
				.findAny();

		if(anyInput.isEmpty()) {
			throw new RuntimeException(String.format("Option '%s' not found in radio '%s'", option, name));
		} else {
			anyInput.get().click();
		}
	}

	public void submitSearch(@NotNull String title) {
		final WebElement searchElement = getSearch(title);
		final Optional<WebElement> anyButton = searchElement.findElements(By.tagName("button")).stream()
				.findAny();
		if(anyButton.isPresent()) {
			anyButton.get().click();
		} else {
			throw new RuntimeException("Submit button not found.");
		}
	}

	// FORMS

	public void openModalForm(String openButtonLabel) {
		final Optional<WebElement> anyOpenFormButton = m_driver.findElements(By.className("tui-modal-form-open-button")).stream()
				.filter((element) -> element.getText().equals(openButtonLabel))
				.findAny();
		if(anyOpenFormButton.isPresent()) {
			anyOpenFormButton.get().click();
		} else {
			throw new RuntimeException("ModalForm open button not found: " + openButtonLabel);
		}
	}

	public void closeModalForm(String openButtonLabel) {
		final Optional<WebElement> anyOpenFormButton = m_driver.findElements(By.className("tui-modal-form-open-button")).stream()
				.filter((element) -> element.getText().equals(openButtonLabel))
				.findAny();
		if(anyOpenFormButton.isPresent()) {
			getParent(anyOpenFormButton.get()).findElement(By.className("tui-form-close-button")).click();
		} else {
			throw new RuntimeException("ModalForm open button not found: " + openButtonLabel);
		}
	}

	public WebElement getForm(String title) {
		final Optional<WebElement> anyFormElement = getForms().stream()
				.filter(WebElement::isDisplayed)
				.filter((element) -> title.equals(TFormTest.getTitle(element)))
				.findAny();

		if(anyFormElement.isPresent()) {
			return anyFormElement.get();
		} else {
			throw new RuntimeException("Form element not found: " + title);
		}
	}

	public WebElement getModalForm(String openButtonLabel) {
		final Optional<WebElement> anyFormElement = getModalForms().stream()
				.filter(WebElement::isDisplayed)
				.filter((element) -> openButtonLabel.equals(TModalFormTest.getOpenButtonLabel(element)))
				.findAny();

		if(anyFormElement.isPresent()) {
			return anyFormElement.get();
		} else {
			throw new RuntimeException("ModalForm element not found: " + openButtonLabel);
		}
	}

	public List<WebElement> getForms() {
		final List<WebElement> result = new ArrayList<>();
		result.addAll(m_driver.findElements(By.className(Form.HTML_CLASS)));
		return result;
	}

	public List<WebElement> getModalForms() {
		final List<WebElement> result = new ArrayList<>();
		result.addAll(m_driver.findElements(By.className(ModalForm.HTML_CLASS)));
		return result;
	}

	public Collection<WebElement> getFormFields(String formTitle) {
		final WebElement formElement = getForm(formTitle);
		return TFormTest.getFields(formElement);
	}

	public Collection<WebElement> getModalFormFields(String openButtonLabel) {
		final WebElement formElement = getModalForm(openButtonLabel);
		return TFormTest.getFields(formElement);
	}

	public void typeFormField(String formTitle, String label, String value) {
		final Optional<WebElement> anyFieldName = getFormFields(formTitle).stream()
				.filter((field) -> label.equals(getFieldLabel(field)))
				.findAny();

		if(anyFieldName.isPresent()) {
			final WebElement inputElement = TFormTest.getInputElementsOfFieldElement(anyFieldName.get()).get(0);

			// When running multiple tests, sendKeys() adds 20 spaces at the start of the value into 'textarea' tags!
			// Calling element.clear() prevents this. I haven't found any explanation.
			inputElement.clear();

			inputElement.sendKeys(value);
		} else {
			throw new RuntimeException("Field input element not found: " + label);
		}
	}

	public void typeModalFormField(String openButtonLabel, String label, String value) {
		final Optional<WebElement> anyFieldName = getModalFormFields(openButtonLabel).stream()
				.filter((field) -> label.equals(getFieldLabel(field)))
				.findAny();

		if(anyFieldName.isPresent()) {
			final WebElement inputElement = TFormTest.getInputElementsOfFieldElement(anyFieldName.get()).get(0);

			// When running multiple tests, sendKeys() adds 20 spaces at the start of the value into 'textarea' tags!
			// Calling element.clear() prevents this. I haven't found any explanation.
			inputElement.clear();

			inputElement.sendKeys(value);
		} else {
			throw new RuntimeException("ModalField input element not found: " + label);
		}
	}

	public void selectFormRadio(String formTitle, String name, String option) {
		final Optional<WebElement> anyFieldName = getFormFields(formTitle).stream()
				.filter((field) -> name.equals(getFieldName(field)))
				.findAny();

		if(anyFieldName.isPresent()) {
			final Optional<WebElement> anyInput = anyFieldName.get().findElements(By.tagName("input")).stream()
					.filter((input) -> input.getAttribute("value").equals(option))
					.findAny();
			if(anyInput.isEmpty()) {
				throw new RuntimeException(String.format("Option '%s' not found in radio '%s'", option, name));
			} else {
				anyInput.get().click();
			}
		} else {
			throw new RuntimeException("Field input element not found: " + name);
		}
	}

	public void selectFormOption(String formTitle, String name, String option) {
		final Optional<WebElement> anyFieldName = getFormFields(formTitle).stream()
				.filter((field) -> name.equals(getFieldName(field)))
				.findAny();

		if(anyFieldName.isPresent()) {
			final Optional<WebElement> anyInput = anyFieldName.get().findElements(By.tagName("option")).stream()
					.filter((input) -> input.getText().equals(option))
					.findAny();
			if(anyInput.isEmpty()) {
				throw new RuntimeException(String.format("Option '%s' not found in select '%s'", option, name));
			} else {
				anyInput.get().click();
			}
		} else {
			throw new RuntimeException("Field input element not found: " + name);
		}
	}

	public void selectFormFile(String formTitle, String label, File localFile) {
		final Optional<WebElement> anyFieldName = getFormFields(formTitle).stream()
				.filter((field) -> label.equals(getFieldLabel(field)))
				.findAny();

		if(anyFieldName.isPresent()) {
			WebElement inputElement = anyFieldName.get().findElement(By.tagName("input"));
			inputElement.sendKeys(localFile.getAbsolutePath());
		} else {
			throw new RuntimeException("Field input element not found: " + label);
		}
	}

	public void submitForm(String formTitle) {
		final WebElement formElement = getForm(formTitle);
		final Optional<WebElement> anySubmitButton = formElement.findElements(By.tagName("button")).stream()
				.filter((button) -> "submit".equals(button.getAttribute("type")))
				.filter((button) -> !getClasses(button).contains("tui-modal-form-open-button"))
				.findAny();
		if(anySubmitButton.isPresent()) {
			anySubmitButton.get().click();
		} else {
			throw new RuntimeException("Submit button not found.");
		}
	}

	public void submitModalForm(String openButtonLabel) {
		final WebElement formElement = getModalForm(openButtonLabel);
		final Optional<WebElement> anySubmitButton = formElement.findElements(By.tagName("button")).stream()
				.filter((button) -> "submit".equals(button.getAttribute("type")))
				.filter((button) -> !getClasses(button).contains("tui-modal-form-open-button"))
				.findAny();
		if(anySubmitButton.isPresent()) {
			anySubmitButton.get().click();
		} else {
			throw new RuntimeException("Submit button not found.");
		}
	}

	/**
	 * Gives the functional message displayed right under the fields. This is the general text put into the form submission response.
	 */
	public String getFormMessage(String formTitle) {
		final WebElement formElement = getForm(formTitle);
		final WebElement messageElement = formElement.findElement(By.className("tui-form-message"));
		assert messageElement.isDisplayed();
		return messageElement.getText();
	}

	// LAYOUTS

	// VerticalFlow

	public List<WebElement> getVerticalFlows() {
		return m_driver.findElements(By.className(VerticalFlow.HTML_CLASS));
	}

	// VerticalScroll

	public List<WebElement> getVerticalScrolls() {
		return m_driver.findElements(By.className(VerticalScroll.HTML_CLASS));
	}

	// TabbedFlow

	public List<WebElement> getTabbedFlows() {
		return m_driver.findElements(By.className(TabbedFlow.HTML_CLASS));
	}

	// ERRORS

	/**
	 * A technical error occurs when the backend returns an error HTML code.
	 */
	public boolean isOnTechnicalError(WebElement element) {
		final WebElement containerElement = getParent(element);
		final WebElement errorElement = containerElement.findElement(By.className(HTMLFetchErrorMessage.HTML_CLASS_ERROR_ELEMENT));
		return errorElement.isDisplayed();
	}

	/**
	 * A technical error occurs when the backend returns an error HTML code. In such a case, the component will have an orange border
	 * and the error message will be displayed on top of the component.
	 */
	public String getTechnicalErrorMessage(WebElement element) {
		final WebElement containerElement = getParent(element);
		final WebElement errorElement = containerElement.findElement(By.className(HTMLFetchErrorMessage.HTML_CLASS_ERROR_ELEMENT));
		return errorElement.getText();
	}

	/**
	 * Injects JavaScript hook function into {@link FirefoxDriver} that will catch errors and store them into 'windowwindow.__jsErrors'
	 * and 'window.__consoleErrors'. These errors will be accessible later.
	 */
	private void instrumentJavascriptErrorsHandling() {
		final String script = """
				(function() {
					if(window.__HOOK_INSTALLED__) {
						return;
					} else {
						window.__HOOK_INSTALLED__ = true;
					}
				
					window.__jsErrors = [];
					window.__consoleErrors = [];
				
					window.addEventListener('error', function(event) {
						 window.__jsErrors.push({
							 type: 'error',
							 message: event.message || '',
							 source: event.filename || '',
							 lineno: event.lineno || 0,
							 colno: event.colno || 0,
							 stack: event.error && event.error.stack ? event.error.stack : null
						 });
					}, true);
				
					window.addEventListener('unhandledrejection', function(event) {
					window.__jsErrors.push({
						type: 'unhandledrejection',
						message: event.reason ? event.reason.toString() : 'promise rejected',
						stack: event.reason && event.reason.stack ? event.reason.stack : null
						});
					}, true);
				
					const origConsoleError = console.error;
					console.error = function(...args) {
						window.__consoleErrors.push(args.map(a => String(a)).join(' '));
						origConsoleError.apply(console, args);
					};
				})();""";
		m_driver.executeScript(script);
	}

	public void ctrlClick(WebElement element) {
		new Actions(m_driver)
				.keyDown(Keys.CONTROL)
				.click(element)
				.keyUp(Keys.CONTROL)
				.perform();
	}

	public record ScriptError(String message, String stack) {
	}

	public List<ScriptError> getScriptErrors() {
		final JavascriptExecutor jsExecutor = m_driver;
		final List<java.util.Map<String, Object>> jsErrors = (java.util.List<java.util.Map<String, Object>>) jsExecutor.executeScript(
				"return window.__jsErrors || [];");
		final List<String> consoleErrors = (java.util.List<String>) jsExecutor.executeScript("return window.__consoleErrors || [];");

		final List<ScriptError> result = new ArrayList<>();
		if((jsErrors != null && !jsErrors.isEmpty()) || (consoleErrors != null && !consoleErrors.isEmpty())) {
			if(jsErrors != null) {
				for(var jsError : jsErrors) {
					final Object message = jsError.get("message");
					final Object stack = jsError.get("stack");
					result.add(new ScriptError("" + message, "" + stack));
				}
			}
			if(consoleErrors != null) {
				for(String message : consoleErrors) {
					result.add(new ScriptError(message, ""));
				}
			}
		}

		return result;
	}

	public void assertNoScriptErrors() {
		final List<ScriptError> scriptErrors = getScriptErrors();
		if(!scriptErrors.isEmpty()) {
			for(ScriptError scriptError : scriptErrors) {
				System.err.println("Script error: " + scriptError.message());
				if(!scriptError.stack().isEmpty()) {
					System.err.println(scriptError.stack());
				}
			}
			assert false;
		}
	}

	// UTILS

	public static WebElement getParent(WebElement element) {
		return element.findElement(By.xpath("parent::*"));
	}

	public static WebElement getUniqueChild(WebElement element) {
		final List<WebElement> childrenElements = element.findElements(By.xpath("./*"));
		if(childrenElements.size() != 1) {
			throw new TestExecutionException("Child is not unique");
		}
		return childrenElements.get(0);
	}

	public static @Nullable WebElement getFirstMatchingChild(WebElement element, Predicate<WebElement> condition) {
		final List<WebElement> childrenElements = element.findElements(By.xpath("./*"));
		for(WebElement childElement : childrenElements) {
			if(condition.test(childElement)) {
				return childElement;
			}
		}
		return null;
	}

	public static @NotNull WebElement getInputChildByName(WebElement formElement, String inputName) {
		for(WebElement field : TFormTest.getFields(formElement)) {
			final Optional<WebElement> anyElement = TFormTest.getInputElementsOfFieldElement(field).stream()
					.filter((element) -> element.getAttribute("name").equals(inputName))
					.findAny();
			if(anyElement.isPresent() && anyElement.get().getAttribute("name").equals(inputName)) {
				return anyElement.get();
			}
		}
		throw new RuntimeException(String.format("No child element of type 'input' with name='%s'", inputName));
	}

	public static WebElement getFormParameterByName(WebElement formElement, String name) {
		final Optional<WebElement> anyElement = formElement.findElements(By.tagName("input")).stream()
				.filter((element) -> element.getAttribute("type").equals("hidden"))
				.filter((element) -> element.getAttribute("name").equals(name))
				.findAny();
		if(anyElement.isPresent()) {
			return anyElement.get();
		} else {
			throw new RuntimeException("Form parameter not found with name: " + name);
		}
	}

	public static Collection<String> getClasses(WebElement element) {
		return Arrays.asList(element.getAttribute("class").split(" "));
	}

	public static String getCustomTag(WebElement element) {
		return element.getAttribute(UIComponent.HTML_ATTRIBUTE_CUSTOM_TAG);
	}

	public static Map<String, String> parseStyleProperties(WebElement element) {
		final Map<String, String> result = new TreeMap<>();
		final String styleStr = element.getAttribute("style");
		if(!styleStr.isEmpty()) {
			try {
				final String[] propertiesStrings = styleStr.split(";");
				for(String propertiesString : propertiesStrings) {
					final String[] propertiesWords = propertiesString.split(":");
					result.put(propertiesWords[0].trim(), propertiesWords[1].trim());
				}
			} catch(Throwable t) {
				final String message = String.format("Error parsing style '%s': %s", styleStr, t.getMessage());
				throw new RuntimeException(message, t);
			}
		}
		return result;
	}

	public String getComputedStyle(WebElement element, String propertyName) {
		return m_driver.executeScript("return window.getComputedStyle(arguments[0]).getPropertyValue(arguments[1]);",
						element, propertyName)
				.toString();
	}

	public WebElement getByTUID(long tuid) {
		return m_driver.findElement(By.id(String.valueOf(tuid)));
	}

	public void clickInElement(WebElement svgElement, long xOffset_px, long yOffset_px) {
		// I tried with Selenium 'Actions' but it did not work, maybe because of security restrictions.
		// For now the Javascript way is good enough.
		final String script = "var svg = arguments[0];" +
				"var rect = svg.getBoundingClientRect();" +
				"var x = rect.left + arguments[1];" +
				"var y = rect.top + arguments[2];" +
				"var evt = new MouseEvent('click', {" +
				"  clientX: x," +
				"  clientY: y," +
				"  bubbles: true," +
				"  cancelable: true" +
				"});" +
				"document.elementFromPoint(x, y).dispatchEvent(evt);";
		m_driver.executeScript(script, svgElement, xOffset_px, yOffset_px);
	}

	public void moveTo(WebElement element) {
		final Actions actions = new Actions(m_driver);
		actions.moveToElement(element).perform();
	}

}
