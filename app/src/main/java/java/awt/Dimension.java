package java.awt;

import java.awt.geom.Dimension2D;
import java.io.Serializable;

/**
 * Stub class to satisfy Apache POI's dependency on java.awt.Dimension,
 * which is not available on Android.
 */
public class Dimension extends Dimension2D implements Serializable {

    private static final long serialVersionUID = 4723952579491349524L;

    public int width;
    public int height;

    public Dimension() {
        this(0, 0);
    }

    public Dimension(Dimension d) {
        this(d.width, d.height);
    }

    public Dimension(int width, int height) {
        this.width = width;
        this.height = height;
    }

    @Override
    public double getWidth() {
        return width;
    }

    @Override
    public double getHeight() {
        return height;
    }

    @Override
    public void setSize(double width, double height) {
        this.width = (int) Math.ceil(width);
        this.height = (int) Math.ceil(height);
    }

    public void setSize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int getWidth(int def) {
        return width == 0 ? def : width;
    }

    public int getHeight(int def) {
        return height == 0 ? def : height;
    }

    @Override
    public String toString() {
        return "Dimension[" + width + "x" + height + "]";
    }
}
