package id.hadziq.arenasystem;

import java.util.ArrayList;
import java.util.List;

// $VF: Compiled from RelicRushRouteLayout.java
final class RelicRushRouteLayout {
    private RelicRushRouteLayout() {
    }

    static List<RelicRushRouteLayout.Segment> segments(int teamCount, int spawnOffset, int arenaRadius) {
        int safeTeamCount = Math.max(2, Math.min(4, teamCount));
        if (spawnOffset >= 40 && spawnOffset <= arenaRadius - 2) {
            List<RelicRushRouteLayout.Segment> result = new ArrayList<>();
            if (safeTeamCount == 2) {
                addTwoTeamRoutes(result, spawnOffset);
            } else {
                addMultiTeamRoutes(result, safeTeamCount, spawnOffset);
            }

            addRing(result, Math.min(11, arenaRadius - 8), RelicRushRouteLayout.Type.ROTATION);
            addAltarGateSpurs(result);
            addRing(result, Math.min(38, arenaRadius - 8), RelicRushRouteLayout.Type.CONTESTATION);
            addContestationRing(result, Math.min((int)Math.round(spawnOffset * 2.0 / 3.0), arenaRadius - 8));
            return List.copyOf(result);
        } else {
            throw new IllegalArgumentException(
                "spawnOffset must be between 40 and arenaRadius - 2 for tactical Relic Rush routes"
            );
        }
    }

    private static void addTwoTeamRoutes(List<RelicRushRouteLayout.Segment> out, int spawnOffset) {
        double scale = spawnOffset / 48.0;
        int[][] north = new int[][]{
            {-42, 0}, {-42, -6}, {-37, -14}, {-31, -20}, {-23, -23}, {-17, -19}, {-13, -13}, {-9, -9}
        };
        int[][] middle = new int[][]{
            {-42, 0}, {-43, 4}, {-38, 8}, {-33, 3}, {-28, -3}, {-22, -3}, {-18, 5}, {-13, 8}, {-10, 3}, {-12, 0}
        };
        int[][] northToMiddle = new int[][]{{-31, -20}, {-30, -15}, {-29, -9}, {-28, -3}};
        int[][] upperContestation = new int[][]{
            {-23, -23}, {-16, -17}, {-8, -15}, {0, -16}, {8, -15}, {16, -17}, {23, -23}
        };

        for (int mirrorX : new int[]{1, -1}) {
            addPolyline(out, north, scale, mirrorX, 1, RelicRushRouteLayout.Type.MAIN);
            addPolyline(out, north, scale, mirrorX, -1, RelicRushRouteLayout.Type.MAIN);
            addPolyline(out, middle, scale, mirrorX, 1, RelicRushRouteLayout.Type.MAIN);
            addPolyline(out, northToMiddle, scale, mirrorX, 1, RelicRushRouteLayout.Type.ROTATION);
            addPolyline(out, northToMiddle, scale, mirrorX, -1, RelicRushRouteLayout.Type.ROTATION);
            addPolyline(out, upperContestation, scale, mirrorX, 1, RelicRushRouteLayout.Type.CONTESTATION);
            addPolyline(out, upperContestation, scale, mirrorX, -1, RelicRushRouteLayout.Type.CONTESTATION);
            addPolyline(
                out,
                new int[][]{{-31, -14}, {-27, -10}, {-23, -8}, {-19, -10}, {-16, -14}},
                scale,
                mirrorX,
                1,
                RelicRushRouteLayout.Type.SECRET
            );
            addPolyline(
                out,
                new int[][]{{-31, 14}, {-27, 10}, {-23, 8}, {-19, 10}, {-16, 14}},
                scale,
                mirrorX,
                1,
                RelicRushRouteLayout.Type.SECRET
            );
        }
    }

    private static void addMultiTeamRoutes(List<RelicRushRouteLayout.Segment> out, int teamCount, int spawnOffset) {
        double scale = spawnOffset / 48.0;
        double[] radial = new double[]{41.0, 36.0, 32.0, 27.0, 22.0, 17.0, 11.0, 8.5};
        double[] left = new double[]{0.0, -2.0, -7.0, -8.0, -4.0, -7.0, -8.0, -7.0};
        double[] right = new double[]{0.0, 2.0, 7.0, 8.0, 4.0, 7.0, 8.0, 7.0};
        double[][] connector = new double[][]{
            {-8.0, 27.0}, {-10.0, 24.0}, {-5.0, 22.0}, {0.0, 21.0}, {5.0, 22.0}, {10.0, 24.0}, {8.0, 27.0}
        };
        double[] connectorLateral = new double[connector.length];
        double[] connectorRadial = new double[connector.length];

        for (int i = 0; i < connector.length; i++) {
            connectorLateral[i] = connector[i][0];
            connectorRadial[i] = connector[i][1];
        }

        for (String team : RelicTeamLayout.teamNames(teamCount)) {
            int[] spawn = RelicTeamLayout.offset(team, teamCount, spawnOffset);
            double length = Math.hypot(spawn[0], spawn[1]);
            double outwardX = spawn[0] / length;
            double outwardZ = spawn[1] / length;
            double tangentX = -outwardZ;
            double tangentZ = outwardX;
            addLocalPolyline(
                out, radial, left, scale, outwardX, outwardZ, tangentX, tangentZ, RelicRushRouteLayout.Type.MAIN
            );
            addLocalPolyline(
                out, radial, right, scale, outwardX, outwardZ, tangentX, tangentZ, RelicRushRouteLayout.Type.MAIN
            );
            addLocalPolyline(
                out,
                connectorRadial,
                connectorLateral,
                scale,
                outwardX,
                outwardZ,
                tangentX,
                tangentZ,
                RelicRushRouteLayout.Type.ROTATION
            );
            addLocalPolyline(
                out,
                new double[]{24.0, 22.0, 20.0, 22.0, 24.0},
                new double[]{-6.0, -3.0, 0.0, 3.0, 6.0},
                scale,
                outwardX,
                outwardZ,
                tangentX,
                tangentZ,
                RelicRushRouteLayout.Type.SECRET
            );
        }
    }

    static List<RelicRushRouteLayout.Point> sanctumGateWallCells(String team, int teamCount, int spawnOffset) {
        int[] spawn = RelicTeamLayout.offset(team, teamCount, spawnOffset);
        double length = Math.hypot(spawn[0], spawn[1]);
        if (length == 0.0) {
            throw new IllegalArgumentException("unknown team has no sanctum position");
        }

        double inwardX = -spawn[0] / length;
        double inwardZ = -spawn[1] / length;
        int gateX = spawn[0] + (int)Math.round(inwardX * 6.0);
        int gateZ = spawn[1] + (int)Math.round(inwardZ * 6.0);
        List<RelicRushRouteLayout.Point> result = new ArrayList<>(3);
        if (Math.abs(inwardX) >= Math.abs(inwardZ)) {
            int wallX = spawn[0] + Integer.signum((int)Math.round(inwardX)) * 6;

            for (int offset = -1; offset <= 1; offset++) {
                result.add(new RelicRushRouteLayout.Point(wallX, gateZ + offset));
            }
        } else {
            int wallZ = spawn[1] + Integer.signum((int)Math.round(inwardZ)) * 6;

            for (int offset = -1; offset <= 1; offset++) {
                result.add(new RelicRushRouteLayout.Point(gateX + offset, wallZ));
            }
        }

        return List.copyOf(result);
    }

    static boolean isGateOpening(int x, int z, int teamCount, int spawnOffset) {
        for (String team : RelicTeamLayout.teamNames(teamCount)) {
            int[] gate = RelicTeamLayout.sanctumGate(team, teamCount, spawnOffset);
            if (withinOpening(x, z, gate[0], gate[1])) {
                return true;
            }
        }

        for (RelicRushRouteLayout.Point gate : altarAccessPoints()) {
            if (withinOpening(x, z, gate.x(), gate.z())) {
                return true;
            }
        }

        return false;
    }

    private static boolean withinOpening(int x, int z, int centerX, int centerZ) {
        return Math.abs(x - centerX) <= 2 && Math.abs(z - centerZ) <= 2;
    }

    static List<RelicRushRouteLayout.Point> altarAccessPoints() {
        return List.of(
            new RelicRushRouteLayout.Point(0, -7),
            new RelicRushRouteLayout.Point(7, 0),
            new RelicRushRouteLayout.Point(0, 7),
            new RelicRushRouteLayout.Point(-7, 0)
        );
    }

    private static void addAltarGateSpurs(List<RelicRushRouteLayout.Segment> out) {
        addPath(
            out,
            new RelicRushRouteLayout.Point(0, -11),
            new RelicRushRouteLayout.Point(0, -8),
            RelicRushRouteLayout.Type.MAIN
        );
        addPath(
            out,
            new RelicRushRouteLayout.Point(11, 0),
            new RelicRushRouteLayout.Point(8, 0),
            RelicRushRouteLayout.Type.MAIN
        );
        addPath(
            out,
            new RelicRushRouteLayout.Point(0, 11),
            new RelicRushRouteLayout.Point(0, 8),
            RelicRushRouteLayout.Type.MAIN
        );
        addPath(
            out,
            new RelicRushRouteLayout.Point(-11, 0),
            new RelicRushRouteLayout.Point(-8, 0),
            RelicRushRouteLayout.Type.MAIN
        );
    }

    private static void addPath(
        List<RelicRushRouteLayout.Segment> out,
        RelicRushRouteLayout.Point start,
        RelicRushRouteLayout.Point end,
        RelicRushRouteLayout.Type type
    ) {
        out.add(new RelicRushRouteLayout.Segment(start, end, 3, type));
    }

    private static void addContestationRing(List<RelicRushRouteLayout.Segment> out, int ringRadius) {
        addRing(out, ringRadius, RelicRushRouteLayout.Type.CONTESTATION);
    }

    private static void addRing(List<RelicRushRouteLayout.Segment> out, int ringRadius, RelicRushRouteLayout.Type type) {
        int steps = Math.max(64, ringRadius * 4);
        RelicRushRouteLayout.Point previous = null;
        RelicRushRouteLayout.Point first = null;

        for (int i = 0; i <= steps; i++) {
            double angle = (Math.PI * 2) * i / steps;
            RelicRushRouteLayout.Point current = new RelicRushRouteLayout.Point(
                (int)Math.round(Math.cos(angle) * ringRadius), (int)Math.round(Math.sin(angle) * ringRadius)
            );
            if (first == null) {
                first = current;
            }

            if (previous != null && !previous.equals(current)) {
                out.add(new RelicRushRouteLayout.Segment(previous, current, 3, type));
            }

            previous = current;
        }
    }

    private static void addPolyline(
        List<RelicRushRouteLayout.Segment> out,
        int[][] points,
        double scale,
        int mirrorX,
        int mirrorZ,
        RelicRushRouteLayout.Type type
    ) {
        RelicRushRouteLayout.Point previous = null;

        for (int[] point : points) {
            RelicRushRouteLayout.Point current = new RelicRushRouteLayout.Point(
                (int)Math.round(point[0] * scale * mirrorX), (int)Math.round(point[1] * scale * mirrorZ)
            );
            if (previous != null && !previous.equals(current)) {
                out.add(new RelicRushRouteLayout.Segment(previous, current, 3, type));
            }

            previous = current;
        }
    }

    private static void addLocalPolyline(
        List<RelicRushRouteLayout.Segment> out,
        double[] radial,
        double[] lateral,
        double scale,
        double outwardX,
        double outwardZ,
        double tangentX,
        double tangentZ,
        RelicRushRouteLayout.Type type
    ) {
        if (radial.length != lateral.length) {
            throw new IllegalArgumentException("radial and lateral route arrays must have equal length");
        }

        RelicRushRouteLayout.Point previous = null;

        for (int i = 0; i < radial.length; i++) {
            double r = radial[i] * scale;
            double l = lateral[i] * scale;
            RelicRushRouteLayout.Point current = new RelicRushRouteLayout.Point(
                (int)Math.round(outwardX * r + tangentX * l), (int)Math.round(outwardZ * r + tangentZ * l)
            );
            if (previous != null && !previous.equals(current)) {
                out.add(new RelicRushRouteLayout.Segment(previous, current, 3, type));
            }

            previous = current;
        }
    }

    // $VF: Compiled from RelicRushRouteLayout.java
    record Point(int x, int z) {
    }

    // $VF: Compiled from RelicRushRouteLayout.java
    record Segment(
        RelicRushRouteLayout.Point start, RelicRushRouteLayout.Point end, int width, RelicRushRouteLayout.Type type
    ) {
        Segment {
            if (start == null || end == null || type == null) {
                throw new IllegalArgumentException("route segment fields must not be null");
            }

            if (width != 3) {
                throw new IllegalArgumentException("Relic Rush route width must remain 3 blocks");
            }

            if (start.equals(end)) {
                throw new IllegalArgumentException("route segment must have non-zero length");
            }
        }
    }

    // $VF: Compiled from RelicRushRouteLayout.java
    enum Type {
        MAIN,
        ROTATION,
        CONTESTATION,
        SECRET;
    }
}
