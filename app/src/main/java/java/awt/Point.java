package java.awt;

import java.io.Serializable;

/**
 * Stub class to satisfy Apache POI's dependency on java.awt.Point,
 * which is not available on Android.
 */
public class Point implements Serializable {

    private static final long serialVersionUID = -5276940640259749850L;

    public int x;
    public int y;

    public Point() {
        this(0, 0);
    }

    public Point(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getX() { return x; }
    public int getY() { return y; }

    public void setLocation(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public String toString() {
        return "Point[" + x + "," + y + "]";
    }
}
