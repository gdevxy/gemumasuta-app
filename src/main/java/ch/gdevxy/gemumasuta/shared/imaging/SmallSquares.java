package ch.gdevxy.gemumasuta.shared.imaging;

import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/** What game masters look like. Drawn anew, which leaves nothing hidden in the file. */
public final class SmallSquares {

	/** Twice what the profile shows, for dense screens. */
	private static final int SIDE = 384;

	private SmallSquares() {
	}

	/** The middle of a picture, which is never blown up. */
	public static byte[] of(byte[] content) throws IOException {
		var original = Jpegs.canBeOpened(content) ? ImageIO.read(new ByteArrayInputStream(content)) : null;
		if (original == null) {
			throw new IOException("It is no picture that can be opened");
		}
		int middle = Math.min(original.getWidth(), original.getHeight());
		int left = (original.getWidth() - middle) / 2;
		int top = (original.getHeight() - middle) / 2;
		int side = Math.min(middle, SIDE);
		var square = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
		var brush = square.createGraphics();
		brush.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		brush.drawImage(original, 0, 0, side, side, left, top, left + middle, top + middle, Color.BLACK, null);
		brush.dispose();
		return Jpegs.write(square);
	}
}
