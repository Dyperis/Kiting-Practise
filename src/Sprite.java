import java.awt.*;

/**
 * Interface Sprite
 * Default methods to implement 2d sprite objects
 *
 * @author Dang Phan
 * @version December 8, 2026
 */

public interface Sprite {

    /**
     * Draws this sprite at the given center position and frame size.
     *
     * @param g      the graphics context to draw into
     * @param x      the center x-coordinate at which to paint the sprite
     * @param y      the center y-coordinate at which to paint the sprite
     * @param frameW the width of the current animation frame
     * @param frameH the height of the current animation frame
     */
    void draw(Graphics2D g, double x, double y, int frameW, int frameH);

    /**
     * Returns the x-coordinate used when drawing this sprite.
     *
     * @return the current x-coordinate
     */
    double getX();

    /**
     * Returns the y-coordinate used when drawing this sprite.
     *
     * @return the current y-coordinate
     */
    double getY();
}
