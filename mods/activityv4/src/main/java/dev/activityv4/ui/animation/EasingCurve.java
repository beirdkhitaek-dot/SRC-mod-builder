package dev.activityv4.ui.animation;

@FunctionalInterface
public interface EasingCurve {
    public static final EasingCurve LINEAR = progress -> progress;
    public static final EasingCurve SMOOTHSTEP = progress -> progress * progress * (3.0 - 2.0 * progress);
    public static final EasingCurve EASE_OUT_QUAD = progress -> 1.0 - (1.0 - progress) * (1.0 - progress);
    public static final EasingCurve EASE_OUT_CUBIC = progress -> 1.0 - Math.pow(1.0 - progress, 3.0);
    public static final EasingCurve EASE_OUT_QUART = progress -> 1.0 - Math.pow(1.0 - progress, 4.0);
    public static final EasingCurve EASE_OUT_EXPO = progress -> progress >= 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * progress);
    public static final EasingCurve EASE_IN_CUBIC = progress -> progress * progress * progress;
    public static final EasingCurve EASE_IN_OUT_CUBIC = progress -> progress < 0.5 ? 4.0 * progress * progress * progress : 1.0 - Math.pow(-2.0 * progress + 2.0, 3.0) / 2.0;
    public static final EasingCurve EASE_IN_OUT_SINE = progress -> -(Math.cos(Math.PI * progress) - 1.0) / 2.0;
    public static final EasingCurve EMPHASIZED = EasingCurve.cubicBezier(0.2, 0.0, 0.0, 1.0);
    public static final EasingCurve EMPHASIZED_DECELERATE = EasingCurve.cubicBezier(0.05, 0.7, 0.1, 1.0);
    public static final EasingCurve EMPHASIZED_ACCELERATE = EasingCurve.cubicBezier(0.3, 0.0, 0.8, 0.15);
    public static final EasingCurve EASE_OUT_BACK = progress -> {
        double overshoot = 1.05;
        double shifted = progress - 1.0;
        return 1.0 + (overshoot + 1.0) * shifted * shifted * shifted + overshoot * shifted * shifted;
    };

    public double ease(double progress);

    public static EasingCurve cubicBezier(double firstControlX, double firstControlY, double secondControlX, double secondControlY) {
        double linearX = 3.0 * firstControlX;
        double quadraticX = 3.0 * (secondControlX - firstControlX) - linearX;
        double cubicX = 1.0 - linearX - quadraticX;
        double linearY = 3.0 * firstControlY;
        double quadraticY = 3.0 * (secondControlY - firstControlY) - linearY;
        double cubicY = 1.0 - linearY - quadraticY;
        return progress -> {
            double slope;
            double xError;
            if (progress <= 0.0) {
                return 0.0;
            }
            if (progress >= 1.0) {
                return 1.0;
            }
            double curveParameter = progress;
            for (int newtonStep = 0; newtonStep < 6 && !(Math.abs(xError = ((cubicX * curveParameter + quadraticX) * curveParameter + linearX) * curveParameter - progress) < 1.0E-5) && !(Math.abs(slope = (3.0 * cubicX * curveParameter + 2.0 * quadraticX) * curveParameter + linearX) < 1.0E-6); ++newtonStep) {
                curveParameter -= xError / slope;
            }
            if (curveParameter < 0.0 || curveParameter > 1.0 || Math.abs(((cubicX * curveParameter + quadraticX) * curveParameter + linearX) * curveParameter - progress) > 1.0E-4) {
                double sampledX;
                double lowerBound = 0.0;
                double upperBound = 1.0;
                curveParameter = progress;
                for (int bisectionStep = 0; bisectionStep < 24 && !(Math.abs((sampledX = ((cubicX * curveParameter + quadraticX) * curveParameter + linearX) * curveParameter) - progress) < 1.0E-5); ++bisectionStep) {
                    if (sampledX < progress) {
                        lowerBound = curveParameter;
                    } else {
                        upperBound = curveParameter;
                    }
                    curveParameter = (lowerBound + upperBound) / 2.0;
                }
            }
            return ((cubicY * curveParameter + quadraticY) * curveParameter + linearY) * curveParameter;
        };
    }
}
