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

package tui.http;

import org.junit.After;
import org.junit.Ignore;
import org.junit.Test;
import tui.html.HTMLNode;
import tui.ui.components.Page;
import tui.ui.components.Section;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Iterator;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class UIBackendTest {

	@After
	public void resetPrettyPrint() {
		HTMLNode.PRETTY_PRINT = false; // Shared by all the test classes
	}

	@Ignore
	@Test
	public void defaultPage() throws Exception {
		HTMLNode.PRETTY_PRINT = true;
		final Page page = new Page("Server default page", "/index");
		final Section subSection = page.appendSection("Title 1").createSubSection("Title 2");
		subSection.appendParagraph("Lorem ipsum");

		final TUIBackend backend = new TUIBackend(TUIBackend.findAvailablePort());
		backend.registerPage(page);

		backend.start();

		Thread.sleep(60_000);
	}

	@Test
	public void portIsInRangeAndAvailable() throws IOException {
		final int port = TUIBackend.findAvailablePort();

		assertTrue(port >= TUIBackend.MIN_RANDOM_PORT && port <= TUIBackend.MAX_RANDOM_PORT);
		try(ServerSocket socket = new ServerSocket(port)) {
			assertEquals(port, socket.getLocalPort());
		}
	}

	@Test
	public void anotherPortIsTriedWhenTheFirstOneIsBusy() throws IOException {
		final int availablePort = TUIBackend.findAvailablePort();
		try(ServerSocket busy = new ServerSocket(0)) {
			final Iterator<Integer> candidates = List.of(busy.getLocalPort(), availablePort).iterator();

			assertEquals(availablePort, TUIBackend.findAvailablePort(candidates::next, 2));
		}
	}

	@Test
	public void explicitExceptionWhenNoPortIsAvailable() throws IOException {
		try(ServerSocket busy = new ServerSocket(0)) {
			final TUIBackend.NoAvailablePortException exception = assertThrows(TUIBackend.NoAvailablePortException.class,
					() -> TUIBackend.findAvailablePort(busy::getLocalPort, 3));

			assertEquals("Unable to find an available port for the backend after 3 attempts.", exception.getMessage());
			assertNotNull(exception.getCause());
		}
	}

}