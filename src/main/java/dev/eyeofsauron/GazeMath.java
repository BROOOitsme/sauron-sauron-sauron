package dev.eyeofsauron;

/**
 * Whether someone is looking at an eye. Pure maths, shared by the client effect and the server's
 * vanilla fallback. The "cone" is the eye's apparent angular radius, but never smaller than
 * {@link #MIN_ANGLE_RAD}, so a far-away eye that is only a few pixels wide can still be met.
 */
public final class GazeMath {
    /** Radius of the drawn fireball in blocks (~3.75 blocks across). */
    public static final double EYE_RADIUS = 1.7;
    public static final double MIN_ANGLE_RAD = Math.toRadians(1.2);
    private static final double MIN_DISTANCE = 0.75;

    /**
     * @param fx,fy,fz viewer position
     * @param lx,ly,lz look direction (need not be normalised)
     * @param ex,ey,ez eye centre
     * @return angle off-centre divided by the cone: {@code <= 1} means gazing;
     *         {@link Double#POSITIVE_INFINITY} if the viewer is inside the eye.
     */
    public static double score(double fx, double fy, double fz, double lx, double ly, double lz,
                               double ex, double ey, double ez) {
        double tx = ex - fx, ty = ey - fy, tz = ez - fz;
        double dist = Math.sqrt(tx * tx + ty * ty + tz * tz);
        double lookLen = Math.sqrt(lx * lx + ly * ly + lz * lz);
        if (dist < MIN_DISTANCE || lookLen == 0) return Double.POSITIVE_INFINITY;
        double cos = (tx * lx + ty * ly + tz * lz) / (dist * lookLen);
        double angle = Math.acos(Math.max(-1.0, Math.min(1.0, cos)));
        double cone = Math.max(Math.atan(EYE_RADIUS / dist), MIN_ANGLE_RAD);
        return angle / cone;
    }

    private GazeMath() {}
}
