import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * PixelSprite class
 * An example sprite class that reads from a PNG file and has a default animation
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class PixelSprite implements Sprite {

    // x y coordinate
    private double x;
    private double y;
    // Fixed draw scale: every sprite is drawn at 2x its PNG size, regardless of window size
    private static final int SCALE = 2;
    // Image to be rendered
    private BufferedImage image;

    /*
     * PixelSprite constructor - takes an image filename, reads the image file and stores it.
     * Sets starting x and y values
     */
    public PixelSprite(String filename, int x, int y) {
        this.x = x;
        this.y = y;
        try {
            image = ImageIO.read(new File(filename));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /*
     * Overrides interface draw method
     * Updates x and y, calculates scale, and performs animation
     * You can set up scale such that all images are the same size if desired
     * You can also use multiple images to create animation loops!
     * You should try out multiple approaches
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        //update x and y
        this.x = xx;
        this.y = yy;


        // No self-driven bobbing/animation: the sprite is painted exactly at
        // the position it is given (synced to the Player's x/y by the panel).
        // Convert to int for draw image.
        // DrawImage draw at the corner so x/y has to be changed to sprite corner to match with
        // actual cordinate of the box
        int width = image.getWidth() * SCALE;
        int height = image.getHeight() * SCALE;

        int left = (int) Math.round(x - width / 2.0);
        int top = (int) Math.round(y - height / 2.0);

        //Draw the image at the correct location
        g.drawImage(image, left, top, width, height, null);

    }

    // Sets the location where this sprite is painted.
    // Purely for visualization: the panel syncs this with the Player's
    // x/y coordinates. PixelSprite holds no game state used for logic.
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
    }

    // Method to get x value for draw
    @Override
    public double getX() {
        return this.x;
    }

    // Method to get y value for draw
    @Override
    public double getY() {
        return this.y;
    }
}