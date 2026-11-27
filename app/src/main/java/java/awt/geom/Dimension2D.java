package java.awt.geom;

/**
 * Stub class to satisfy Apache POI's dependency on java.awt.geom.Dimension2D,
 * which is not available on Android.
 */
public abstract class Dimension2D implements Cloneable {

    protected Dimension2D() {}

    public abstract double getWidth();

    public abstract double getHeight();

    public abstract void setSize(double width, double height);

    public void setSize(Dimension2D d) {
        setSize(d.getWidth(), d.getHeight());
    }

    @Override
    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            InternalError error = new InternalError();
            error.initCause(e);
            throw error;
        }
    }
}
