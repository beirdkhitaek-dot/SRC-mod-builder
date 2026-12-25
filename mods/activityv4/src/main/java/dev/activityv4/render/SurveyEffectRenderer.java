package dev.activityv4.render;

import dev.activityv4.finder.entityage.EntityAgePinpointer;

public final class SurveyEffectRenderer {
    private static final double TAU = Math.PI * 2;

    private static double timeSeconds() {
        return (double)System.nanoTime() * 1.0E-9;
    }

    private static double fractionalPart(double number) {
        return number - Math.floor(number);
    }

    private static double wave(double phase) {
        return 0.5 + 0.5 * Math.cos(Math.PI * 2 * phase);
    }

    private static int color(int rgb, int alpha) {
        return rgb & 0xFFFFFF | Math.clamp((long)alpha, 0, 255) << 24;
    }

    private static int blendRgb(int fromRgb, int toRgb, double ratio) {
        int red = (int)Math.round((double)(fromRgb >> 16 & 0xFF) * (1.0 - ratio) + (double)(toRgb >> 16 & 0xFF) * ratio);
        int green = (int)Math.round((double)(fromRgb >> 8 & 0xFF) * (1.0 - ratio) + (double)(toRgb >> 8 & 0xFF) * ratio);
        int blue = (int)Math.round((double)(fromRgb & 0xFF) * (1.0 - ratio) + (double)(toRgb & 0xFF) * ratio);
        return red << 16 | green << 8 | blue;
    }

    private static void flat(ThroughWallRenderer buffer, double minX, double minZ, double maxX, double maxZ, double y, int color) {
        buffer.addFlatRect(minX, minZ, maxX, maxZ, y, color);
    }

    private static void quad(ThroughWallRenderer buffer, double firstX, double firstY, double firstZ, double secondX, double secondY, double secondZ, double thirdX, double thirdY, double thirdZ, double fourthX, double fourthY, double fourthZ, int color) {
        buffer.addQuad(firstX, firstY, firstZ, secondX, secondY, secondZ, thirdX, thirdY, thirdZ, fourthX, fourthY, fourthZ, color);
    }

    private static void line(ThroughWallRenderer buffer, double startX, double startY, double startZ, double endX, double endY, double endZ, int color) {
        buffer.bypassRawLine(startX, startY, startZ, endX, endY, endZ, color);
    }

    private static void corner(ThroughWallRenderer buffer, double cornerX, double baseY, double cornerZ, int xDirection, int zDirection, double armLength, double finHeight, int color) {
        double armEndX = cornerX + (double)xDirection * armLength;
        double armEndZ = cornerZ + (double)zDirection * armLength;
        SurveyEffectRenderer.quad(buffer, cornerX, baseY, cornerZ, armEndX, baseY, cornerZ, armEndX, baseY + 0.34, cornerZ, cornerX, baseY + finHeight, cornerZ, color);
        SurveyEffectRenderer.quad(buffer, cornerX, baseY, cornerZ, cornerX, baseY, armEndZ, cornerX, baseY + 0.34, armEndZ, cornerX, baseY + finHeight, cornerZ, color);
        SurveyEffectRenderer.line(buffer, armEndX, baseY + 0.35, cornerZ, cornerX, baseY + finHeight, cornerZ, -19765);
        SurveyEffectRenderer.line(buffer, cornerX, baseY + finHeight, cornerZ, cornerX, baseY + 0.35, armEndZ, -19765);
    }

    private static void gate(ThroughWallRenderer buffer, EntityAgePinpointer.PinpointView survey, double baseY) {
        double headingZ;
        double headingX = survey.guideX() - survey.observerX();
        double distance = Math.hypot(headingX, headingZ = survey.guideZ() - survey.observerZ());
        if (distance < 0.01) {
            return;
        }
        double sideX = -headingZ / distance;
        double sideZ = headingX / distance;
        double gateX = survey.guideX();
        double gateZ = survey.guideZ();
        double time = SurveyEffectRenderer.timeSeconds();
        for (int segment = 0; segment < 32; ++segment) {
            double startAngle = Math.PI * (double)segment / 32.0;
            double endAngle = Math.PI * (double)(segment + 1) / 32.0;
            double startCos = Math.cos(startAngle);
            double endCos = Math.cos(endAngle);
            double startSin = Math.sin(startAngle);
            double endSin = Math.sin(endAngle);
            double startX = gateX + sideX * startCos * 6.0;
            double startZ = gateZ + sideZ * startCos * 6.0;
            double endX = gateX + sideX * endCos * 6.0;
            double endZ = gateZ + sideZ * endCos * 6.0;
            double startY = baseY + 6.0 * startSin;
            double endY = baseY + 6.0 * endSin;
            int shimmerRgb = SurveyEffectRenderer.blendRgb(1762004, 0xF0FFF1, Math.pow(SurveyEffectRenderer.wave((double)segment / 32.0 - time * 0.48), 5.0));
            SurveyEffectRenderer.quad(buffer, startX, startY, startZ, endX, endY, endZ, gateX + sideX * endCos * 5.4, baseY + endSin * 5.4, gateZ + sideZ * endCos * 5.4, gateX + sideX * startCos * 5.4, baseY + startSin * 5.4, gateZ + sideZ * startCos * 5.4, SurveyEffectRenderer.color(shimmerRgb, 235));
            SurveyEffectRenderer.line(buffer, startX, startY, startZ, endX, endY, endZ, SurveyEffectRenderer.color(shimmerRgb, 255));
        }
    }

    private static void drawDoubleHelix(ThroughWallRenderer buffer, double centreX, double baseY, double centreZ, double time) {
        for (int strand = 0; strand < 2; ++strand) {
            for (int step = 0; step < 72; ++step) {
                double startProgress = (double)step / 72.0;
                double endProgress = (double)(step + 1) / 72.0;
                double startAngle = startProgress * (Math.PI * 2) * 1.65 - time * 1.45 + (double)strand * Math.PI;
                double endAngle = endProgress * (Math.PI * 2) * 1.65 - time * 1.45 + (double)strand * Math.PI;
                double startRadius = 5.6 - 3.5 * startProgress;
                double endRadius = 5.6 - 3.5 * endProgress;
                double startX = centreX + startRadius * Math.cos(startAngle);
                double startZ = centreZ + startRadius * Math.sin(startAngle);
                double endX = centreX + endRadius * Math.cos(endAngle);
                double endZ = centreZ + endRadius * Math.sin(endAngle);
                double startY = baseY + startProgress * 43.0;
                double endY = baseY + endProgress * 43.0;
                int fadeAlpha = (int)(220.0 * Math.sin(Math.PI * startProgress));
                SurveyEffectRenderer.quad(buffer, startX, startY, startZ, endX, endY, endZ, endX, endY + 0.4, endZ, startX, startY + 0.4, startZ, SurveyEffectRenderer.color(16753479, fadeAlpha));
                SurveyEffectRenderer.line(buffer, startX, startY + 0.4, startZ, endX, endY + 0.4, endZ, SurveyEffectRenderer.color(0xFFFFBC, fadeAlpha));
            }
        }
    }

    public static void tile(ThroughWallRenderer buffer, double minX, double minZ, double maxX, double maxZ, double y, int color) {
        double time = SurveyEffectRenderer.timeSeconds();
        double sweepPhase = SurveyEffectRenderer.fractionalPart(time / 3.6 + minX * 0.0017 + minZ * 0.0031);
        int baseAlpha = color >>> 24;
        if (baseAlpha == 0) {
            return;
        }
        int tintRgb = SurveyEffectRenderer.blendRgb(color, 16721231, 0.48);
        SurveyEffectRenderer.flat(buffer, minX, minZ, maxX, maxZ, y, SurveyEffectRenderer.color(tintRgb, (int)((double)baseAlpha * (0.76 + 0.24 * SurveyEffectRenderer.wave(sweepPhase)))));
        double cornerLength = Math.min(3.4, Math.min(maxX - minX, maxZ - minZ) * 0.22);
        double cornerHeight = 2.6 + 0.9 * SurveyEffectRenderer.wave(time / 3.6);
        for (int corner = 0; corner < 4; ++corner) {
            SurveyEffectRenderer.corner(buffer, (corner & 1) == 0 ? minX : maxX, y + 0.07, (corner & 2) == 0 ? minZ : maxZ, (corner & 1) == 0 ? 1 : -1, (corner & 2) == 0 ? 1 : -1, cornerLength, cornerHeight, SurveyEffectRenderer.color(tintRgb, Math.min(245, baseAlpha + 60)));
        }
        double bandDepth = Math.min((maxZ - minZ) * 0.14, 2.6);
        double bandStart = minZ - bandDepth + (maxZ - minZ + bandDepth) * sweepPhase;
        double clippedStart = Math.max(minZ, bandStart);
        double clippedEnd = Math.min(maxZ, bandStart + bandDepth);
        if (clippedEnd > clippedStart) {
            SurveyEffectRenderer.flat(buffer, minX, clippedStart, maxX, clippedEnd, y + 0.035, SurveyEffectRenderer.color(SurveyEffectRenderer.blendRgb(tintRgb, 0xFFAFBB, 0.4), baseAlpha * 2 / 3));
            SurveyEffectRenderer.flat(buffer, minX, Math.max(clippedStart, clippedEnd - 0.28), maxX, clippedEnd, y + 0.046, SurveyEffectRenderer.color(16766684, baseAlpha));
        }
    }

    public static void rim(ThroughWallRenderer buffer, double startX, double startY, double startZ, double endX, double endY, double endZ, int color) {
        int baseAlpha = color >>> 24;
        if (baseAlpha == 0) {
            return;
        }
        double time = SurveyEffectRenderer.timeSeconds();
        double edgeLength = Math.hypot(endX - startX, endZ - startZ);
        int tintRgb = SurveyEffectRenderer.blendRgb(color, 16719441, 0.55);
        SurveyEffectRenderer.quad(buffer, startX, startY, startZ, endX, endY, endZ, endX, endY + 1.8, endZ, startX, startY + 1.8, startZ, SurveyEffectRenderer.color(tintRgb, baseAlpha * 30 / 100));
        SurveyEffectRenderer.line(buffer, startX, startY + 0.04, startZ, endX, endY + 0.04, endZ, SurveyEffectRenderer.color(tintRgb, baseAlpha));
        SurveyEffectRenderer.line(buffer, startX, startY + 1.8, startZ, endX, endY + 1.8, endZ, SurveyEffectRenderer.color(SurveyEffectRenderer.blendRgb(tintRgb, 0xFFFFFF, 0.42), baseAlpha * 2 / 3));
        if (edgeLength > 0.01) {
            double sparkStart = SurveyEffectRenderer.fractionalPart(time / 4.0 + (startX + startZ) * 0.003);
            double sparkEnd = Math.min(1.0, sparkStart + Math.min(0.22, 3.2 / edgeLength));
            SurveyEffectRenderer.line(buffer, startX + (endX - startX) * sparkStart, startY + 1.81, startZ + (endZ - startZ) * sparkStart, startX + (endX - startX) * sparkEnd, endY + 1.81, startZ + (endZ - startZ) * sparkEnd, SurveyEffectRenderer.color(16770024, baseAlpha));
        }
    }

    private static void drawRingSegment(ThroughWallRenderer buffer, double outerStartX, double y, double outerStartZ, double outerEndX, double outerEndZ, double centreX, double centreZ, double innerScale, int color) {
        SurveyEffectRenderer.quad(buffer, outerStartX, y, outerStartZ, outerEndX, y, outerEndZ, centreX + (outerEndX - centreX) * innerScale, y, centreZ + (outerEndZ - centreZ) * innerScale, centreX + (outerStartX - centreX) * innerScale, y, centreZ + (outerStartZ - centreZ) * innerScale, color);
    }

    public static void orbit(ThroughWallRenderer buffer, double startX, double y, double startZ, double endX, double endY, double endZ, int color, int segmentIndex, EntityAgePinpointer.PinpointView survey) {
        double time = SurveyEffectRenderer.timeSeconds();
        double segmentFraction = (double)segmentIndex / 96.0;
        int ringRgb = survey.narrowed() ? 0xFF8838 : SurveyEffectRenderer.blendRgb(9973478, survey.broad() ? 10700026 : 11162098, 0.58);
        double sweepGlow = Math.pow(SurveyEffectRenderer.wave(segmentFraction - time / 6.0), 12.0);
        double bandInnerScale = 1.0 - Math.min(0.15, 1.65 / Math.max(1.0, survey.ringRadius()));
        SurveyEffectRenderer.drawRingSegment(buffer, startX, y, startZ, endX, endZ, survey.centreX(), survey.centreZ(), bandInnerScale, SurveyEffectRenderer.color(ringRgb, (int)(85.0 + 95.0 * sweepGlow)));
        SurveyEffectRenderer.line(buffer, startX, y + 0.05, startZ, endX, endY + 0.05, endZ, SurveyEffectRenderer.color(SurveyEffectRenderer.blendRgb(ringRgb, 0xFFFFFF, 0.32 + 0.62 * sweepGlow), 235));
        if (!survey.narrowed()) {
            double radarPhase = SurveyEffectRenderer.fractionalPart(time / 6.0 - segmentFraction);
            if (radarPhase < 0.135) {
                double radarFade = 1.0 - radarPhase / 0.135;
                SurveyEffectRenderer.drawRingSegment(buffer, startX, y + 0.055, startZ, endX, endZ, survey.centreX(), survey.centreZ(), 0.09, SurveyEffectRenderer.color(10962669, (int)(125.0 * radarFade * radarFade)));
                if (radarPhase < 0.010416666666666666) {
                    SurveyEffectRenderer.line(buffer, survey.centreX(), y + 0.065, survey.centreZ(), startX, y + 0.065, startZ, -523266817);
                }
            }
            if (survey.broad()) {
                double centreX = survey.centreX();
                double centreZ = survey.centreZ();
                double startAngle = Math.atan2(startZ - centreZ, startX - centreX) - time * 0.32;
                double endAngle = startAngle + 0.06544984694978735;
                double dashProgress = (double)(segmentIndex % 32) / 32.0;
                if (dashProgress < 0.72) {
                    double outerRadius = survey.ringRadius() * 0.91;
                    double innerRadius = outerRadius - survey.ringRadius() * (0.014 + 0.049 * dashProgress / 0.72);
                    SurveyEffectRenderer.quad(buffer, centreX + outerRadius * Math.cos(startAngle), y + 0.35, centreZ + outerRadius * Math.sin(startAngle), centreX + outerRadius * Math.cos(endAngle), y + 0.35, centreZ + outerRadius * Math.sin(endAngle), centreX + innerRadius * Math.cos(endAngle), y + 0.35, centreZ + innerRadius * Math.sin(endAngle), centreX + innerRadius * Math.cos(startAngle), y + 0.35, centreZ + innerRadius * Math.sin(startAngle), SurveyEffectRenderer.color(SurveyEffectRenderer.blendRgb(9450470, 13206015, dashProgress / 0.72), 200));
                }
            }
        }
        if (segmentIndex % 4 == 0) {
            double tickInnerScale = 1.0 - Math.min(0.22, (segmentIndex % 12 == 0 ? 3.4 : 2.15) / Math.max(1.0, survey.ringRadius()));
            SurveyEffectRenderer.line(buffer, startX, y + 0.08, startZ, survey.centreX() + (startX - survey.centreX()) * tickInnerScale, y + 0.08, survey.centreZ() + (startZ - survey.centreZ()) * tickInnerScale, SurveyEffectRenderer.color(ringRgb, 175));
        }
    }

    public static void flight(ThroughWallRenderer buffer, double startX, double y, double startZ, double endX, double endY, double endZ, int color, int segmentIndex, EntityAgePinpointer.PinpointView survey) {
        if (segmentIndex == 0) {
            SurveyEffectRenderer.gate(buffer, survey, y);
        }
        double pulse = SurveyEffectRenderer.wave((double)segmentIndex / 32.0 - SurveyEffectRenderer.timeSeconds() / 3.2);
        int pulseRgb = SurveyEffectRenderer.blendRgb(0x5BDBDD, 0xEAFFFA, Math.pow(pulse, 5.0));
        SurveyEffectRenderer.drawRingSegment(buffer, startX, y + 0.08, startZ, endX, endZ, survey.guideX(), survey.guideZ(), 0.91, SurveyEffectRenderer.color(pulseRgb, 140));
        SurveyEffectRenderer.line(buffer, startX, y + 0.11, startZ, endX, endY + 0.11, endZ, SurveyEffectRenderer.color(pulseRgb, 240));
        if (segmentIndex % 4 < 2) {
            double innerDashScale = 0.81;
            SurveyEffectRenderer.line(buffer, survey.guideX() + (startX - survey.guideX()) * innerDashScale, y + 0.18, survey.guideZ() + (startZ - survey.guideZ()) * innerDashScale, survey.guideX() + (endX - survey.guideX()) * innerDashScale, y + 0.18, survey.guideZ() + (endZ - survey.guideZ()) * innerDashScale, SurveyEffectRenderer.color(pulseRgb, 174));
        }
    }

    public static void arrow(ThroughWallRenderer buffer, double startX, double startY, double startZ, double endX, double endY, double endZ, int color, int arrowIndex) {
        double deltaX = endX - startX;
        double deltaZ = endZ - startZ;
        double length = Math.hypot(deltaX, deltaZ);
        if (length < 0.01) {
            return;
        }
        double directionX = deltaX / length;
        double directionZ = deltaZ / length;
        double pulse = Math.pow(SurveyEffectRenderer.wave((double)arrowIndex * 0.17 - SurveyEffectRenderer.timeSeconds() / 2.2), 4.0);
        double travelFraction = 0.17 + 0.7 * SurveyEffectRenderer.fractionalPart(SurveyEffectRenderer.timeSeconds() / 1.8);
        double tipX = startX + deltaX * travelFraction;
        double tipZ = startZ + deltaZ * travelFraction;
        double headLength = Math.min(1.35, length * 0.36);
        double headHalfWidth = headLength * 0.78;
        double baseX = tipX - directionX * headLength;
        double baseZ = tipZ - directionZ * headLength;
        int headColor = SurveyEffectRenderer.color(SurveyEffectRenderer.blendRgb(6807264, 0xF0FFF4, pulse), 245);
        double lift = 0.48 + 0.62 * pulse;
        double arrowY = startY + lift;
        for (int chevron = 0; chevron < 2; ++chevron) {
            double trailOffset = (double)chevron * headLength * 0.87;
            double chevronX = tipX - directionX * trailOffset;
            double chevronZ = tipZ - directionZ * trailOffset;
            double leftX = chevronX - directionX * headLength - directionZ * headHalfWidth;
            double leftZ = chevronZ - directionZ * headLength + directionX * headHalfWidth;
            double rightX = chevronX - directionX * headLength + directionZ * headHalfWidth;
            double rightZ = chevronZ - directionZ * headLength - directionX * headHalfWidth;
            int chevronColor = chevron == 0 ? headColor : SurveyEffectRenderer.color(3659720, 160);
            SurveyEffectRenderer.quad(buffer, leftX, arrowY, leftZ, chevronX, arrowY, chevronZ, chevronX - directionX * 0.22, arrowY, chevronZ - directionZ * 0.22, leftX - directionX * 0.22, arrowY, leftZ - directionZ * 0.22, chevronColor);
            SurveyEffectRenderer.quad(buffer, chevronX, arrowY, chevronZ, rightX, arrowY, rightZ, rightX - directionX * 0.22, arrowY, rightZ - directionZ * 0.22, chevronX - directionX * 0.22, arrowY, chevronZ - directionZ * 0.22, chevronColor);
        }
        SurveyEffectRenderer.line(buffer, startX, startY + 0.12, startZ, endX, endY + 0.12, endZ, SurveyEffectRenderer.color(10020853, 88));
        SurveyEffectRenderer.quad(buffer, baseX - directionZ * headHalfWidth, startY + 0.2, baseZ + directionX * headHalfWidth, tipX, startY + 0.2, tipZ, baseX + directionZ * headHalfWidth, startY + 0.2, baseZ - directionX * headHalfWidth, baseX + directionX * headLength * 0.36, startY + 0.2, baseZ + directionZ * headLength * 0.36, headColor);
        SurveyEffectRenderer.line(buffer, baseX - directionZ * headHalfWidth, startY + 0.22, baseZ + directionX * headHalfWidth, tipX, startY + 0.22, tipZ, headColor);
        SurveyEffectRenderer.line(buffer, tipX, startY + 0.22, tipZ, baseX + directionZ * headHalfWidth, startY + 0.22, baseZ - directionX * headHalfWidth, headColor);
    }

    public static void finalGrid(ThroughWallRenderer buffer, double startX, double startY, double startZ, double endX, double endY, double endZ, int color) {
    }

    public static void lock(ThroughWallRenderer buffer, double minX, double minZ, double maxX, double maxZ, double y, int color) {
        double centreX = (minX + maxX) * 0.5;
        double centreZ = (minZ + maxZ) * 0.5;
        double radius = Math.min(maxX - minX, maxZ - minZ) * 0.5;
        double time = SurveyEffectRenderer.timeSeconds();
        double ripplePhase = SurveyEffectRenderer.fractionalPart(time / 2.8);
        for (int segment = 0; segment < 64; ++segment) {
            double startAngle = (double)segment * (Math.PI * 2) / 64.0;
            double endAngle = (double)(segment + 1) * (Math.PI * 2) / 64.0;
            double startCos = Math.cos(startAngle);
            double startSin = Math.sin(startAngle);
            double endCos = Math.cos(endAngle);
            double endSin = Math.sin(endAngle);
            double startX = centreX + startCos * radius;
            double startZ = centreZ + startSin * radius;
            double endX = centreX + endCos * radius;
            double endZ = centreZ + endSin * radius;
            SurveyEffectRenderer.quad(buffer, centreX, y, centreZ, startX, y, startZ, endX, y, endZ, centreX, y, centreZ, 654278697);
            int ringRgb = SurveyEffectRenderer.blendRgb(16741925, 0xFFEFAE, Math.pow(SurveyEffectRenderer.wave((double)segment / 64.0 - time / 4.0), 7.0));
            SurveyEffectRenderer.drawRingSegment(buffer, startX, y + 0.13, startZ, endX, endZ, centreX, centreZ, 0.94, SurveyEffectRenderer.color(ringRgb, 200));
            SurveyEffectRenderer.line(buffer, startX, y + 0.17, startZ, endX, y + 0.17, endZ, SurveyEffectRenderer.color(ringRgb, 255));
            double rippleRadius = radius * (0.12 + 0.82 * ripplePhase);
            SurveyEffectRenderer.line(buffer, centreX + startCos * rippleRadius, y + 0.1, centreZ + startSin * rippleRadius, centreX + endCos * rippleRadius, y + 0.1, centreZ + endSin * rippleRadius, SurveyEffectRenderer.color(16761451, (int)(165.0 * (1.0 - ripplePhase))));
        }
        for (int side = 0; side < 12; ++side) {
            double sideStartAngle = (double)side * (Math.PI * 2) / 12.0;
            double sideEndAngle = (double)(side + 1) * (Math.PI * 2) / 12.0;
            double sideStartCos = Math.cos(sideStartAngle);
            double sideStartSin = Math.sin(sideStartAngle);
            double sideEndCos = Math.cos(sideEndAngle);
            double sideEndSin = Math.sin(sideEndAngle);
            for (int layer = 0; layer < 2; ++layer) {
                double baseRadius = layer == 0 ? 1.35 : 0.34;
                double pillarHeight = layer == 0 ? 42.0 : 48.0;
                int pillarColor = layer == 0 ? SurveyEffectRenderer.color(0xFF7727, (int)(66.0 + 20.0 * SurveyEffectRenderer.wave(time / 3.0 + (double)side / 12.0))) : -1157636975;
                SurveyEffectRenderer.quad(buffer, centreX + sideStartCos * baseRadius, y, centreZ + sideStartSin * baseRadius, centreX + sideEndCos * baseRadius, y, centreZ + sideEndSin * baseRadius, centreX + sideEndCos * baseRadius * 0.22, y + pillarHeight, centreZ + sideEndSin * baseRadius * 0.22, centreX + sideStartCos * baseRadius * 0.22, y + pillarHeight, centreZ + sideStartSin * baseRadius * 0.22, pillarColor);
            }
        }
        SurveyEffectRenderer.drawDoubleHelix(buffer, centreX, y, centreZ, time);
        SurveyEffectRenderer.line(buffer, centreX, y + 0.15, centreZ, centreX, y + 48.0, centreZ, -4160);
    }
}
