package dev.activityv4.ui.widget;

import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

public final class PetalShapes {
    public static Shape shape(int petalIndex) {
        if (petalIndex == 4) {
            return new Ellipse2D.Double(102.0, 102.0, 52.0, 52.0);
        }
        Path2D.Double petalPath = new Path2D.Double();
        petalPath.moveTo(137.0, 24.0);
        petalPath.curveTo(137.0, 13.0, 145.0, 9.0, 155.0, 12.0);
        petalPath.curveTo(197.0, 20.0, 231.0, 54.0, 244.0, 98.0);
        petalPath.curveTo(247.0, 110.0, 242.0, 117.0, 232.0, 118.0);
        petalPath.lineTo(177.0, 120.0);
        petalPath.curveTo(165.0, 121.0, 161.0, 117.0, 156.0, 109.0);
        petalPath.curveTo(152.0, 103.0, 148.0, 99.0, 142.0, 96.0);
        petalPath.curveTo(136.0, 91.0, 135.0, 86.0, 135.0, 77.0);
        petalPath.closePath();
        return AffineTransform.getRotateInstance((double)petalIndex * Math.PI / 2.0, 128.0, 128.0).createTransformedShape(petalPath);
    }

    private PetalShapes() {
    }
}
