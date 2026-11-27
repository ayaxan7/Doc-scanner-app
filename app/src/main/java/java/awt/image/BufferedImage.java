package java.awt.image;

/**
 * Stub class to satisfy Apache POI's dependency on java.awt.image.BufferedImage,
 * which is not available on Android.
 */
public class BufferedImage {

    public static final int TYPE_INT_ARGB = 2;
    public static final int TYPE_INT_RGB = 1;

    private final int width;
    private final int height;
    private final int type;

    public BufferedImage(int width, int height, int type) {
        this.width = width;
        this.height = height;
        this.type = type;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getType() { return type; }
}
