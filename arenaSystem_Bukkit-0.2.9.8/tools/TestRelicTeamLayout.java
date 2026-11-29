package id.hadziq.arenasystem;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class TestRelicTeamLayout {
    private TestRelicTeamLayout() {
    }

    public static void main(String[] args) {
        verifyThreeTeamTriangle();
        verifyTwoTeamLayoutUnchanged();
        verifyFourTeamLayoutUnchanged();
        verifyTacticalRouteNetworks();
        verifySanctumGateAlignment();
        verifyAltarGateAccess();
        verifyGateOpenings();
        verifySanctumGateWallCells();
        verifyOuterSideRoutes();
        verifyRouteInputBounds();
        System.out.println("Relic Rush team layout, secret links, and connected route geometry tests passed.");
    }

    private static void verifyThreeTeamTriangle() {
        int distance = 48;
        int[] red = RelicTeamLayout.offset("red", 3, distance);
        int[] blue = RelicTeamLayout.offset("blue", 3, distance);
        int[] green = RelicTeamLayout.offset("green", 3, distance);
        assertPoint("RED", red, -42, 24);
        assertPoint("BLUE", blue, 42, 24);
        assertPoint("GREEN", green, 0, -48);
        assertEquals("RED/BLUE mirror X", red[0], -blue[0]);
        assertEquals("RED/BLUE mirror Z", red[1], blue[1]);
        assertNear("RED radius", Math.hypot(red[0], red[1]), distance, 1.0);
        assertNear("BLUE radius", Math.hypot(blue[0], blue[1]), distance, 1.0);
        assertNear("GREEN radius", Math.hypot(green[0], green[1]), distance, 1.0);
    }

    private static void verifyTwoTeamLayoutUnchanged() {
        assertPoint("2-team RED", RelicTeamLayout.offset("red", 2, 48), -48, 0);
        assertPoint("2-team BLUE", RelicTeamLayout.offset("blue", 2, 48), 48, 0);
    }

    private static void verifyFourTeamLayoutUnchanged() {
        assertPoint("4-team RED", RelicTeamLayout.offset("red", 4, 48), -48, 0);
        assertPoint("4-team BLUE", RelicTeamLayout.offset("blue", 4, 48), 48, 0);
        assertPoint("4-team GREEN", RelicTeamLayout.offset("green", 4, 48), 0, -48);
        assertPoint("4-team YELLOW", RelicTeamLayout.offset("yellow", 4, 48), 0, 48);
    }

    private static void verifyTacticalRouteNetworks() {
        for (int teamCount = 2; teamCount <= 4; teamCount++) {
            List<RelicRushRouteLayout.Segment> segments =
                RelicRushRouteLayout.segments(teamCount, 48, 56);
            Set<Long> cells = rasterize(segments);
            int main = 0;
            int rotation = 0;
            int contestation = 0;
            int secret = 0;
            if (segments.size() < 100) {
                throw new AssertionError(teamCount + "-team route network is too small: " + segments.size());
            }

            for (RelicRushRouteLayout.Segment segment : segments) {
                if (segment.width() != 3) {
                    throw new AssertionError("all tactical corridors must be exactly 3 blocks wide");
                }
                assertInsideArena(segment.start(), 54);
                assertInsideArena(segment.end(), 54);
                switch (segment.type()) {
                    case MAIN -> main++;
                    case ROTATION -> rotation++;
                    case CONTESTATION -> contestation++;
                    case SECRET -> secret++;
                }
            }

            if (main < 20 || rotation < teamCount * 3 || contestation < 80 || secret < teamCount * 2) {
                throw new AssertionError(
                    teamCount + "-team network lacks main/rotation/contestation links: "
                        + main + "/" + rotation + "/" + contestation + "/" + secret
                );
            }
            if (cells.stream().anyMatch(TestRelicTeamLayout::insideAltarFootprint)) {
                throw new AssertionError(teamCount + "-team corridor overlaps the altar's 13x13 footprint");
            }
            assertFullyConnected(teamCount, cells);
        }

        List<RelicRushRouteLayout.Segment> twoTeam = RelicRushRouteLayout.segments(2, 48, 56);
        assertHasEndpoint("RED sanctum exit", twoTeam, RelicRushRouteLayout.Type.MAIN, -42, 0);
        assertHasEndpoint("BLUE sanctum exit", twoTeam, RelicRushRouteLayout.Type.MAIN, 42, 0);
        assertHasEndpoint("RED altar-side gate", twoTeam, RelicRushRouteLayout.Type.MAIN, -12, 0);
    }

    private static Set<Long> rasterize(List<RelicRushRouteLayout.Segment> segments) {
        Set<Long> cells = new HashSet<>();
        for (RelicRushRouteLayout.Segment segment : segments) {
            RelicRushRouteLayout.Point start = segment.start();
            RelicRushRouteLayout.Point end = segment.end();
            int steps = Math.max(Math.abs(end.x() - start.x()), Math.abs(end.z() - start.z()));
            steps = Math.max(1, steps);
            for (int step = 0; step <= steps; step++) {
                int x = (int)Math.round(start.x() + (end.x() - start.x()) * ((double)step / steps));
                int z = (int)Math.round(start.z() + (end.z() - start.z()) * ((double)step / steps));
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        cells.add(key(x + dx, z + dz));
                    }
                }
            }
        }
        return cells;
    }

    private static void assertFullyConnected(int teamCount, Set<Long> cells) {
        if (cells.isEmpty()) {
            throw new AssertionError(teamCount + "-team route graph is empty");
        }

        Set<Long> visited = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long first = cells.iterator().next();
        visited.add(first);
        queue.add(first);
        int[] dx = {1, -1, 0, 0};
        int[] dz = {0, 0, 1, -1};

        while (!queue.isEmpty()) {
            long current = queue.removeFirst();
            int x = (int)(current >> 32);
            int z = (int)current;
            for (int i = 0; i < 4; i++) {
                long next = key(x + dx[i], z + dz[i]);
                if (cells.contains(next) && visited.add(next)) {
                    queue.addLast(next);
                }
            }
        }

        if (visited.size() != cells.size()) {
            throw new AssertionError(
                teamCount + "-team route graph is disconnected: " + visited.size() + "/" + cells.size()
            );
        }
    }

    private static long key(int x, int z) {
        return ((long)x << 32) ^ (z & 0xffffffffL);
    }

    private static boolean insideAltarFootprint(long cell) {
        int x = (int)(cell >> 32);
        int z = (int)cell;
        return Math.abs(x) <= 6 && Math.abs(z) <= 6;
    }

    private static void assertInsideArena(RelicRushRouteLayout.Point point, int maxCoordinate) {
        if (Math.abs(point.x()) > maxCoordinate || Math.abs(point.z()) > maxCoordinate) {
            throw new AssertionError("route point outside safety margin: " + point);
        }
    }

    private static void verifySanctumGateAlignment() {
        assertPoint("2-team RED gate", RelicTeamLayout.sanctumGate("red", 2, 48), -42, 0);
        assertPoint("2-team BLUE gate", RelicTeamLayout.sanctumGate("blue", 2, 48), 42, 0);
        assertPoint("3-team RED gate", RelicTeamLayout.sanctumGate("red", 3, 48), -37, 21);
        assertPoint("3-team BLUE gate", RelicTeamLayout.sanctumGate("blue", 3, 48), 37, 21);
        assertPoint("3-team GREEN gate", RelicTeamLayout.sanctumGate("green", 3, 48), 0, -42);

        for (int teamCount = 2; teamCount <= 4; teamCount++) {
            Set<Long> cells = rasterize(RelicRushRouteLayout.segments(teamCount, 48, 56));
            for (String team : RelicTeamLayout.teamNames(teamCount)) {
                int[] gate = RelicTeamLayout.sanctumGate(team, teamCount, 48);
                if (!cells.contains(key(gate[0], gate[1]))) {
                    throw new AssertionError(
                        teamCount + "-team " + team + " sanctum gate does not connect to its route"
                    );
                }
            }
        }
    }

    private static void verifyAltarGateAccess() {
        List<RelicRushRouteLayout.Point> gates = RelicRushRouteLayout.altarAccessPoints();
        if (gates.size() != 4) {
            throw new AssertionError("altar must expose exactly four approach gates");
        }
        Set<Long> cells = rasterize(RelicRushRouteLayout.segments(2, 48, 56));
        Set<Long> multiTeamCells = rasterize(RelicRushRouteLayout.segments(3, 48, 56));
        for (RelicRushRouteLayout.Point gate : gates) {
            if (Math.max(Math.abs(gate.x()), Math.abs(gate.z())) != 7) {
                throw new AssertionError("altar access gate must sit immediately outside the 13x13 altar");
            }
            if (!cells.contains(key(gate.x(), gate.z()))
                || !multiTeamCells.contains(key(gate.x(), gate.z()))) {
                throw new AssertionError("main route network does not reach altar gate " + gate);
            }
        }
    }

    private static void verifyGateOpenings() {
        for (int teamCount = 2; teamCount <= 4; teamCount++) {
            for (String team : RelicTeamLayout.teamNames(teamCount)) {
                int[] gate = RelicTeamLayout.sanctumGate(team, teamCount, 48);
                if (!RelicRushRouteLayout.isGateOpening(gate[0], gate[1], teamCount, 48)
                    || !RelicRushRouteLayout.isGateOpening(gate[0] + 2, gate[1], teamCount, 48)
                    || !RelicRushRouteLayout.isGateOpening(gate[0], gate[1] - 2, teamCount, 48)) {
                    throw new AssertionError(teamCount + "-team " + team + " spawn gate aperture is closed");
                }
                if (RelicRushRouteLayout.isGateOpening(gate[0] + 3, gate[1], teamCount, 48)) {
                    throw new AssertionError("spawn gate aperture is wider than the intended 5 blocks");
                }
            }

            for (RelicRushRouteLayout.Point gate : RelicRushRouteLayout.altarAccessPoints()) {
                if (!RelicRushRouteLayout.isGateOpening(gate.x(), gate.z(), teamCount, 48)
                    || !RelicRushRouteLayout.isGateOpening(gate.x(), gate.z() + 2, teamCount, 48)) {
                    throw new AssertionError(teamCount + "-team altar gate aperture is closed");
                }
                if (RelicRushRouteLayout.isGateOpening(gate.x() + 3, gate.z(), teamCount, 48)) {
                    throw new AssertionError("altar gate aperture is wider than the intended 5 blocks");
                }
            }
        }
    }

    private static void verifySanctumGateWallCells() {
        assertPoints(
            "2-team RED gate cells",
            RelicRushRouteLayout.sanctumGateWallCells("red", 2, 48),
            new int[][]{{-42, -1}, {-42, 0}, {-42, 1}}
        );
        assertPoints(
            "3-team RED gate cells",
            RelicRushRouteLayout.sanctumGateWallCells("red", 3, 48),
            new int[][]{{-36, 20}, {-36, 21}, {-36, 22}}
        );
        assertPoints(
            "3-team GREEN gate cells",
            RelicRushRouteLayout.sanctumGateWallCells("green", 3, 48),
            new int[][]{{-1, -42}, {0, -42}, {1, -42}}
        );

        for (int teamCount = 2; teamCount <= 4; teamCount++) {
            for (String team : RelicTeamLayout.teamNames(teamCount)) {
                List<RelicRushRouteLayout.Point> cells =
                    RelicRushRouteLayout.sanctumGateWallCells(team, teamCount, 48);
                if (cells.size() != 3) {
                    throw new AssertionError(teamCount + "-team " + team + " gate must be three blocks wide");
                }
                for (RelicRushRouteLayout.Point cell : cells) {
                    int[] spawn = RelicTeamLayout.offset(team, teamCount, 48);
                    if (Math.max(Math.abs(cell.x() - spawn[0]), Math.abs(cell.z() - spawn[1])) != 6) {
                        throw new AssertionError(teamCount + "-team " + team + " gate is not on the sanctum wall");
                    }
                }
            }
        }
    }

    private static void verifyOuterSideRoutes() {
        for (int teamCount = 2; teamCount <= 4; teamCount++) {
            long outerRingSegments = RelicRushRouteLayout.segments(teamCount, 48, 56).stream()
                .filter(segment -> segment.type() == RelicRushRouteLayout.Type.CONTESTATION)
                .filter(segment -> Math.abs(Math.hypot(
                    segment.start().x(), segment.start().z()
                ) - 38.0) <= 0.6)
                .count();
            if (outerRingSegments < 100) {
                throw new AssertionError(
                    teamCount + "-team side route ring is incomplete: " + outerRingSegments + " segments"
                );
            }
        }
    }

    private static void assertPoints(
        String label, List<RelicRushRouteLayout.Point> actual, int[][] expected
    ) {
        if (actual.size() != expected.length) {
            throw new AssertionError(label + " expected " + expected.length + " cells but was " + actual.size());
        }
        for (int i = 0; i < expected.length; i++) {
            assertPoint(label + "[" + i + "]", new int[]{actual.get(i).x(), actual.get(i).z()},
                expected[i][0], expected[i][1]);
        }
    }

    private static void verifyRouteInputBounds() {
        assertThrows("too-small spawn offset", () -> RelicRushRouteLayout.segments(3, 20, 56));
        assertThrows("spawn beyond arena", () -> RelicRushRouteLayout.segments(4, 56, 56));
    }

    private static void assertHasEndpoint(
        String label, List<RelicRushRouteLayout.Segment> segments,
        RelicRushRouteLayout.Type type, int x, int z
    ) {
        for (RelicRushRouteLayout.Segment segment : segments) {
            if (segment.type() == type
                && (segment.start().equals(new RelicRushRouteLayout.Point(x, z))
                    || segment.end().equals(new RelicRushRouteLayout.Point(x, z)))) {
                return;
            }
        }
        throw new AssertionError(label + " was not connected to the route graph");
    }

    private static void assertThrows(String label, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError(label + " should have been rejected");
    }

    private static void assertPoint(String label, int[] actual, int expectedX, int expectedZ) {
        if (actual.length != 2 || actual[0] != expectedX || actual[1] != expectedZ) {
            throw new AssertionError(label + " expected (" + expectedX + "," + expectedZ
                + ") but was (" + actual[0] + "," + actual[1] + ")");
        }
    }

    private static void assertEquals(String label, int actual, int expected) {
        if (actual != expected) {
            throw new AssertionError(label + " expected " + expected + " but was " + actual);
        }
    }

    private static void assertNear(String label, double actual, double expected, double tolerance) {
        if (Math.abs(actual - expected) > tolerance) {
            throw new AssertionError(label + " expected " + expected + " ± " + tolerance + " but was " + actual);
        }
    }
}
