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

import tui.ui.components.svg.SVGPoint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.TreeSet;

/**
 * Finds paths made of horizontal and vertical segments that avoid some obstacles.
 * <p>
 * The possible positions of the segments are deduced from the sides of the obstacles, which gives an irregular grid. The best path in this
 * grid is found with the A* algorithm. It is a compromise between its length, its number of turns, and the lines it crosses or overlaps.
 */
class ConnectorRouter {

	/** Costs are in pixels: this is how much longer a path can be to avoid one turn. */
	private static final double TURN_COST = 40.0;
	private static final double CROSSING_COST = 25.0;
	/** The other costs are multiplied by the length of the segment. */
	private static final double OVERLAP_COST_RATIO = 3.0;
	/** Very low: only used to choose between paths that are otherwise equivalent. */
	private static final double BORDER_COST_RATIO = 0.05;

	private static final int LINES_SPACE_px = 8;
	private static final int MIN_LINES_SPACE_px = 5;

	record Point(int x, int y) {
		static Point of(SVGPoint point) {
			return new Point((int) point.x(), (int) point.y());
		}
	}

	record Box(int left, int top, int right, int bottom) {
		Box extend(int margin_px) {
			return new Box(left - margin_px, top - margin_px, right + margin_px, bottom + margin_px);
		}

		boolean contains(Box other) {
			return left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom;
		}

		/** Following a side is not crossing. */
		boolean isCrossedBy(Point a, Point b) {
			return Math.min(a.x, b.x) < right && Math.max(a.x, b.x) > left && Math.min(a.y, b.y) < bottom && Math.max(a.y, b.y) > top;
		}
	}

	enum Direction {
		LEFT(-1, 0), RIGHT(1, 0), UP(0, -1), DOWN(0, 1);

		final int x;
		final int y;

		Direction(int x, int y) {
			this.x = x;
			this.y = y;
		}

		Direction getOpposite() {
			return switch(this) {
				case LEFT -> RIGHT;
				case RIGHT -> LEFT;
				case UP -> DOWN;
				case DOWN -> UP;
			};
		}

		AttachPoint getSide() {
			return switch(this) {
				case LEFT -> AttachPoint.LEFT;
				case RIGHT -> AttachPoint.RIGHT;
				case UP -> AttachPoint.TOP;
				case DOWN -> AttachPoint.BOTTOM;
			};
		}
	}

	/**
	 * One possible end of a path.
	 *
	 * @param direction To go away from the element.
	 * @param owner     The bounds of the element.
	 * @param inward    True if the path is inside the element.
	 */
	record Terminal(Point point, Direction direction, Box owner, boolean inward) {
		/** Where the path is far enough from the element to turn. */
		Point getExit(int margin_px) {
			if(inward) {
				return new Point(point.x + margin_px * direction.x, point.y + margin_px * direction.y);
			}
			return switch(direction) {
				case LEFT -> new Point(owner.left - margin_px, point.y);
				case RIGHT -> new Point(owner.right + margin_px, point.y);
				case UP -> new Point(point.x, owner.top - margin_px);
				case DOWN -> new Point(point.x, owner.bottom + margin_px);
			};
		}
	}

	/** A terminal with its position in the grid. */
	private record Gate(Terminal terminal, Point exit, double length_px) {
	}

	private record Step(int state, double cost, double estimatedTotal, int order) {
	}

	private final int m_width_px;
	private final int m_height_px;
	private final int m_margin_px;
	private final List<List<Point>> m_previousPaths = new ArrayList<>();

	ConnectorRouter(int width_px, int height_px, int margin_px) {
		m_width_px = width_px;
		m_height_px = height_px;
		m_margin_px = margin_px;
	}

	/**
	 * Finds the best path from any of the starts to any of the ends. The next paths will avoid to overlap this one.
	 *
	 * @param obstacles They have to contain the owners of the terminals, unless the path is allowed to cross them.
	 * @return The start, the corners and the end, or null if there is no path.
	 */
	List<Point> route(List<Terminal> starts, List<Terminal> ends, Collection<Box> obstacles) {
		for(int margin_px = m_margin_px; margin_px >= 1; margin_px /= 2) {
			final List<Point> result = new Search(starts, ends, obstacles, margin_px).run();
			if(result != null) {
				m_previousPaths.add(result);
				return result;
			}
		}
		return null;
	}

	private boolean isInside(Point point) {
		return point.x >= 0 && point.x <= m_width_px && point.y >= 0 && point.y <= m_height_px;
	}

	/**
	 * Removes the points that are not corners.
	 */
	private static List<Point> simplify(List<Point> points) {
		final List<Point> result = new ArrayList<>();
		for(Point point : points) {
			final int size = result.size();
			if(size > 0 && result.get(size - 1).equals(point)) {
				continue;
			}
			if(size > 1) {
				final Point a = result.get(size - 2);
				final Point b = result.get(size - 1);
				if((a.x == b.x && b.x == point.x) || (a.y == b.y && b.y == point.y)) {
					result.remove(size - 1);
				}
			}
			result.add(point);
		}
		return result;
	}

	/**
	 * The search of one path, with a given margin around the obstacles. A state is a position in the grid with the direction used to get there.
	 */
	private class Search {

		private static final Direction[] DIRECTIONS = Direction.values();

		private final List<Box> m_obstacles;
		private final List<Gate> m_starts;
		private final List<Gate> m_ends;
		private int[] m_x;
		private int[] m_y;
		/** Cost to go from (i,j) to (i+1,j). */
		private double[][] m_horizontalCosts;
		/** Cost to go from (i,j) to (i,j+1). */
		private double[][] m_verticalCosts;

		Search(List<Terminal> starts, List<Terminal> ends, Collection<Box> obstacles, int margin_px) {
			m_obstacles = obstacles.stream().map(box -> box.extend(margin_px)).toList();
			m_starts = createGates(starts, margin_px);
			m_ends = createGates(ends, margin_px);
		}

		private List<Gate> createGates(List<Terminal> terminals, int margin_px) {
			final List<Gate> result = new ArrayList<>();
			for(Terminal terminal : terminals) {
				final Point point = terminal.point;
				final Point exit = terminal.getExit(margin_px);
				final Box owner = terminal.owner.extend(margin_px);
				if(isInside(exit) && m_obstacles.stream().noneMatch(box -> !box.equals(owner) && box.isCrossedBy(point, exit))) {
					result.add(new Gate(terminal, exit, Math.abs(exit.x - point.x) + Math.abs(exit.y - point.y)));
				}
			}
			return result;
		}

		List<Point> run() {
			if(m_starts.isEmpty() || m_ends.isEmpty()) {
				return null;
			}
			createGrid();
			computeCosts();
			return findPath();
		}

		private void createGrid() {
			final TreeSet<Integer> allX = new TreeSet<>();
			final TreeSet<Integer> allY = new TreeSet<>();
			for(Box box : m_obstacles) {
				allX.addAll(List.of(box.left, box.right));
				allY.addAll(List.of(box.top, box.bottom));
			}
			for(List<Gate> gates : List.of(m_starts, m_ends)) {
				for(Gate gate : gates) {
					allX.add(gate.exit.x);
					allY.add(gate.exit.y);
				}
			}
			addMiddles(allX);
			addMiddles(allY);
			for(List<Point> path : m_previousPaths) {
				if(isSharingEnd(path)) {
					continue;
				}
				for(int i = 1; i < path.size(); i++) {
					final Point a = path.get(i - 1);
					if(a.x == path.get(i).x) {
						allX.addAll(List.of(a.x - LINES_SPACE_px, a.x + LINES_SPACE_px));
					} else {
						allY.addAll(List.of(a.y - LINES_SPACE_px, a.y + LINES_SPACE_px));
					}
				}
			}
			m_x = allX.stream().filter(x -> x >= 0 && x <= m_width_px).mapToInt(Integer::intValue).toArray();
			m_y = allY.stream().filter(y -> y >= 0 && y <= m_height_px).mapToInt(Integer::intValue).toArray();
		}

		/** So that the lines can go through the middle of the space between two elements. */
		private static void addMiddles(TreeSet<Integer> values) {
			final List<Integer> sorted = List.copyOf(values);
			for(int i = 1; i < sorted.size(); i++) {
				values.add((sorted.get(i - 1) + sorted.get(i)) / 2);
			}
		}

		private void computeCosts() {
			m_horizontalCosts = createCosts(m_x, m_y);
			m_verticalCosts = createCosts(m_y, m_x);
			for(Box box : m_obstacles) {
				addObstacle(m_horizontalCosts, m_x, m_y, box.left, box.right, box.top, box.bottom);
				addObstacle(m_verticalCosts, m_y, m_x, box.top, box.bottom, box.left, box.right);
			}
			for(List<Point> path : m_previousPaths) {
				if(isSharingEnd(path)) {
					continue; // Lines that come from or go to the same point can be merged
				}
				for(int i = 1; i < path.size(); i++) {
					final Point a = path.get(i - 1);
					final Point b = path.get(i);
					if(a.y == b.y) {
						addLine(m_horizontalCosts, m_verticalCosts, m_x, m_y, Math.min(a.x, b.x), Math.max(a.x, b.x), a.y);
					} else {
						addLine(m_verticalCosts, m_horizontalCosts, m_y, m_x, Math.min(a.y, b.y), Math.max(a.y, b.y), a.x);
					}
				}
			}
		}

		private boolean isSharingEnd(List<Point> path) {
			final List<Point> pathEnds = List.of(path.get(0), path.get(path.size() - 1));
			return m_starts.stream().anyMatch(gate -> pathEnds.contains(gate.terminal.point))
					|| m_ends.stream().anyMatch(gate -> pathEnds.contains(gate.terminal.point));
		}

		/**
		 * The four next methods work for both axes: 'main' is the one of the segments, 'cross' is the other one. The first index of the costs is
		 * always the one of the main axis.
		 */
		private static double[][] createCosts(int[] main, int[] cross) {
			final double[][] result = new double[Math.max(0, main.length - 1)][cross.length];
			for(int i = 0; i < result.length; i++) {
				Arrays.fill(result[i], main[i + 1] - main[i]);
			}
			return result;
		}

		private static void addObstacle(double[][] costs, int[] main, int[] cross, int mainMin, int mainMax, int crossMin, int crossMax) {
			for(int i = 0; i < costs.length; i++) {
				if(main[i] < mainMax && main[i + 1] > mainMin) {
					for(int j = 0; j < cross.length; j++) {
						if(cross[j] > crossMin && cross[j] < crossMax) {
							costs[i][j] = Double.POSITIVE_INFINITY;
						} else if(cross[j] == crossMin || cross[j] == crossMax) {
							costs[i][j] += BORDER_COST_RATIO * (main[i + 1] - main[i]);
						}
					}
				}
			}
		}

		private static void addLine(double[][] costs, double[][] perpendicularCosts, int[] main, int[] cross, int mainMin, int mainMax,
				int crossPosition) {
			for(int i = 0; i < costs.length; i++) {
				if(main[i] < mainMax && main[i + 1] > mainMin) {
					for(int j = 0; j < cross.length; j++) {
						if(Math.abs(cross[j] - crossPosition) < MIN_LINES_SPACE_px) {
							costs[i][j] += OVERLAP_COST_RATIO * (main[i + 1] - main[i]);
						}
					}
				}
			}
			for(int j = 0; j < perpendicularCosts.length; j++) {
				if(cross[j] < crossPosition && cross[j + 1] >= crossPosition) {
					for(int i = 0; i < main.length; i++) {
						if(main[i] >= mainMin && main[i] <= mainMax) {
							perpendicularCosts[j][i] += CROSSING_COST;
						}
					}
				}
			}
		}

		private int getState(int i, int j, Direction direction) {
			return (i * m_y.length + j) * DIRECTIONS.length + direction.ordinal();
		}

		private Point getPoint(int state) {
			final int position = state / DIRECTIONS.length;
			return new Point(m_x[position / m_y.length], m_y[position % m_y.length]);
		}

		/** Never more than the real cost: this is what guarantees that the best path is found. */
		private double estimateRemainingCost(Point point) {
			return m_ends.stream().mapToDouble(end -> Math.abs(end.exit.x - point.x) + Math.abs(end.exit.y - point.y) + end.length_px)
					.min().orElseThrow();
		}

		private List<Point> findPath() {
			final int nbStates = m_x.length * m_y.length * DIRECTIONS.length;
			final double[] costs = new double[nbStates];
			Arrays.fill(costs, Double.POSITIVE_INFINITY);
			final int[] previous = new int[nbStates];
			Arrays.fill(previous, -1);
			final PriorityQueue<Step> queue = new PriorityQueue<>(Comparator.comparingDouble(Step::estimatedTotal)
					.thenComparingInt(Step::order));
			int order = 0;
			for(Gate start : m_starts) {
				final int state = getState(Arrays.binarySearch(m_x, start.exit.x), Arrays.binarySearch(m_y, start.exit.y),
						start.terminal.direction);
				costs[state] = start.length_px;
				queue.add(new Step(state, costs[state], costs[state] + estimateRemainingCost(start.exit), order++));
			}

			double bestCost = Double.POSITIVE_INFINITY;
			int bestState = -1;
			Gate bestEnd = null;
			while(!queue.isEmpty() && queue.peek().estimatedTotal < bestCost) {
				final Step step = queue.poll();
				if(step.cost > costs[step.state]) {
					continue; // A better way to get there has been found in the meantime
				}
				final Direction direction = DIRECTIONS[step.state % DIRECTIONS.length];
				final Point point = getPoint(step.state);
				for(Gate end : m_ends) {
					if(end.exit.equals(point) && end.terminal.direction != direction) {
						final double turnCost = direction == end.terminal.direction.getOpposite() ? 0.0 : TURN_COST;
						final double cost = step.cost + turnCost + end.length_px;
						if(cost < bestCost) {
							bestCost = cost;
							bestState = step.state;
							bestEnd = end;
						}
					}
				}

				final int i = step.state / DIRECTIONS.length / m_y.length;
				final int j = step.state / DIRECTIONS.length % m_y.length;
				for(Direction next : DIRECTIONS) {
					final int nextI = i + next.x;
					final int nextJ = j + next.y;
					if(next == direction.getOpposite() || nextI < 0 || nextI >= m_x.length || nextJ < 0 || nextJ >= m_y.length) {
						continue;
					}
					final double cost = step.cost + (next == direction ? 0.0 : TURN_COST)
							+ (next.x != 0 ? m_horizontalCosts[Math.min(i, nextI)][j] : m_verticalCosts[Math.min(j, nextJ)][i]);
					final int nextState = getState(nextI, nextJ, next);
					if(cost < costs[nextState]) {
						costs[nextState] = cost;
						previous[nextState] = step.state;
						queue.add(new Step(nextState, cost, cost + estimateRemainingCost(getPoint(nextState)), order++));
					}
				}
			}
			return bestEnd == null ? null : createPath(bestState, bestEnd, previous);
		}

		private List<Point> createPath(int lastState, Gate end, int[] previous) {
			final List<Point> result = new ArrayList<>();
			result.add(end.terminal.point);
			int state = lastState;
			int firstState = lastState;
			while(state >= 0) {
				result.add(getPoint(state));
				firstState = state;
				state = previous[state];
			}
			final Point exit = getPoint(firstState);
			final Direction direction = DIRECTIONS[firstState % DIRECTIONS.length];
			result.add(m_starts.stream().filter(start -> start.exit.equals(exit) && start.terminal.direction == direction)
					.findFirst().orElseThrow().terminal.point);
			Collections.reverse(result);
			return simplify(result);
		}
	}
}
