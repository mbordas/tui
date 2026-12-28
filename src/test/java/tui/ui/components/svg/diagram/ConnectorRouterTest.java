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

import org.junit.Test;
import tui.ui.components.svg.diagram.ConnectorRouter.Box;
import tui.ui.components.svg.diagram.ConnectorRouter.Direction;
import tui.ui.components.svg.diagram.ConnectorRouter.Point;
import tui.ui.components.svg.diagram.ConnectorRouter.Terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ConnectorRouterTest {

	private static final int MARGIN_px = 10;

	private static final Box A = new Box(50, 100, 100, 140);
	private static final Box B = new Box(300, 100, 350, 140);

	private static ConnectorRouter createRouter() {
		return new ConnectorRouter(500, 400, MARGIN_px);
	}

	private static Terminal createTerminal(Box box, Direction direction) {
		final int x = direction.x < 0 ? box.left() : direction.x > 0 ? box.right() : (box.left() + box.right()) / 2;
		final int y = direction.y < 0 ? box.top() : direction.y > 0 ? box.bottom() : (box.top() + box.bottom()) / 2;
		return new Terminal(new Point(x, y), direction, box, false);
	}

	private static List<Point> route(ConnectorRouter router, Box start, Direction startSide, Box end, Direction endSide, Box... others) {
		final List<Box> obstacles = new ArrayList<>(List.of(others));
		obstacles.add(start);
		obstacles.add(end);
		return router.route(List.of(createTerminal(start, startSide)), List.of(createTerminal(end, endSide)), obstacles);
	}

	private static void checkPath(List<Point> path, List<Box> obstacles) {
		for(int i = 1; i < path.size(); i++) {
			final Point a = path.get(i - 1);
			final Point b = path.get(i);
			assertTrue(path.toString(), (a.x() == b.x()) != (a.y() == b.y()));
			for(Box box : obstacles) {
				assertFalse(path + " crosses " + box, box.isCrossedBy(a, b));
			}
		}
	}

	@Test
	public void alignedElements() {
		assertEquals(List.of(new Point(100, 120), new Point(300, 120)),
				route(createRouter(), A, Direction.RIGHT, B, Direction.LEFT));
	}

	@Test
	public void turnsInTheMiddle() {
		final Box lower = new Box(300, 200, 350, 240);
		assertEquals(List.of(new Point(100, 120), new Point(200, 120), new Point(200, 220), new Point(300, 220)),
				route(createRouter(), A, Direction.RIGHT, lower, Direction.LEFT));
	}

	@Test
	public void avoidsAnObstacleWithTheMargin() {
		final Box obstacle = new Box(180, 60, 220, 150); // The shortest way is under it
		final List<Point> path = route(createRouter(), A, Direction.RIGHT, B, Direction.LEFT, obstacle);
		checkPath(path, List.of(A, B, obstacle.extend(MARGIN_px)));
		assertEquals(6, path.size());
		assertEquals(160, path.get(2).y());
	}

	@Test
	public void goesAroundItsOwnElement() {
		final List<Point> path = route(createRouter(), A, Direction.LEFT, B, Direction.LEFT);
		assertEquals(new Point(40, 120), path.get(1));
		checkPath(path, List.of(A, B));
	}

	@Test
	public void marginIsReducedWhenElementsAreClose() {
		final Box close = new Box(106, 100, 150, 140);
		assertEquals(List.of(new Point(100, 120), new Point(106, 120)),
				route(createRouter(), A, Direction.RIGHT, close, Direction.LEFT));
	}

	@Test
	public void choosesTheBestTerminals() {
		final Box lower = new Box(300, 250, 350, 290);
		final List<Terminal> starts = new ArrayList<>();
		final List<Terminal> ends = new ArrayList<>();
		for(Direction direction : Direction.values()) {
			starts.add(createTerminal(A, direction));
			ends.add(createTerminal(lower, direction));
		}
		// Only one turn
		assertEquals(3, createRouter().route(starts, ends, List.of(A, lower)).size());
	}

	@Test
	public void noPath() {
		// The end is surrounded
		assertNull(route(createRouter(), A, Direction.RIGHT, B, Direction.LEFT, new Box(250, 50, 400, 100), new Box(250, 140, 400, 180),
				new Box(250, 100, 260, 140), new Box(390, 100, 400, 140)));
		// The start is covered
		assertNull(route(createRouter(), A, Direction.RIGHT, B, Direction.LEFT, new Box(90, 90, 130, 150)));
		// It would be out of the image
		assertNull(route(createRouter(), new Box(0, 0, 50, 50), Direction.LEFT, B, Direction.LEFT));
	}

	@Test
	public void linesDoNotOverlap() {
		final ConnectorRouter router = createRouter();
		final Box lowerA = new Box(50, 200, 100, 240);
		final Box lowerB = new Box(300, 200, 350, 240);
		// Without the first one, the second one would also turn in the middle
		final List<Point> first = route(router, A, Direction.RIGHT, lowerB, Direction.LEFT, B, lowerA);
		final List<Point> second = route(router, lowerA, Direction.RIGHT, B, Direction.LEFT, A, lowerB);
		assertEquals(4, first.size());
		assertEquals(4, second.size());
		assertNotEquals(first.get(1).x(), second.get(1).x());
	}

	@Test
	public void linesFromTheSamePointAreMerged() {
		final ConnectorRouter router = createRouter();
		final Box upper = new Box(300, 20, 350, 60);
		final Box lower = new Box(300, 180, 350, 220);
		final List<Point> first = route(router, A, Direction.RIGHT, upper, Direction.LEFT, lower);
		final List<Point> second = route(router, A, Direction.RIGHT, lower, Direction.LEFT, upper);
		assertEquals(4, first.size());
		assertEquals(first.subList(0, 2), second.subList(0, 2));
	}

	@Test
	public void randomLayouts() {
		final Random random = new Random(12);
		int nbPaths = 0;
		for(int layout = 0; layout < 100; layout++) {
			final List<Box> boxes = new ArrayList<>();
			for(int attempt = 0; attempt < 40; attempt++) {
				final int x = 20 + random.nextInt(380);
				final int y = 20 + random.nextInt(300);
				final Box box = new Box(x, y, x + 20 + random.nextInt(60), y + 20 + random.nextInt(40));
				if(boxes.stream().noneMatch(other -> other.extend(3).isCrossedBy(new Point(box.left(), box.top()),
						new Point(box.right(), box.bottom())))) {
					boxes.add(box);
				}
			}
			final ConnectorRouter router = createRouter();
			for(int i = 1; i < boxes.size(); i++) {
				final Terminal start = createTerminal(boxes.get(i - 1), Direction.values()[random.nextInt(4)]);
				final Terminal end = createTerminal(boxes.get(i), Direction.values()[random.nextInt(4)]);
				final List<Point> path = router.route(List.of(start), List.of(end), boxes);
				// There are at least 3 pixels between the elements: there is always a path
				assertNotNull(boxes + " " + start + " " + end, path);
				assertEquals(start.point(), path.get(0));
				assertEquals(end.point(), path.get(path.size() - 1));
				checkPath(path, boxes);
				nbPaths++;
			}
		}
		assertTrue(nbPaths > 500);
	}
}
