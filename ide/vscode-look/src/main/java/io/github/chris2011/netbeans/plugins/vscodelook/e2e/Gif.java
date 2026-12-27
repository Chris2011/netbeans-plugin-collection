package io.github.chris2011.netbeans.plugins.vscodelook.e2e;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/** Pictures one after the other, for the README. Only of the JDK: the Quick Editor uses it without NetBeans. */
public final class Gif {

    private static final int GIF_WIDTH = 1200;

    private final List<BufferedImage> frames = new ArrayList<>();
    private final List<Integer> holds = new ArrayList<>();

    public void add(BufferedImage picture, int holdMs) {
        frames.add(picture);
        holds.add(holdMs);
    }

    /** Writes the pictures so far and forgets them. */
    public void write(File file) throws java.io.IOException {
        ImageWriter w = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(file)) {
            w.setOutput(ios);
            w.prepareWriteSequence(null);
            for (int i = 0; i < frames.size(); i++) {
                BufferedImage img = scale(frames.get(i));
                IIOMetadata md = w.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(img), null);
                String format = md.getNativeMetadataFormatName();
                IIOMetadataNode root = (IIOMetadataNode) md.getAsTree(format);
                IIOMetadataNode gce = child(root, "GraphicControlExtension");
                gce.setAttribute("disposalMethod", "none");
                gce.setAttribute("userInputFlag", "FALSE");
                gce.setAttribute("transparentColorFlag", "FALSE");
                gce.setAttribute("transparentColorIndex", "0");
                gce.setAttribute("delayTime", Integer.toString(holds.get(i) / 10));
                if (i == 0) { // loop forever
                    IIOMetadataNode app = new IIOMetadataNode("ApplicationExtension");
                    app.setAttribute("applicationID", "NETSCAPE");
                    app.setAttribute("authenticationCode", "2.0");
                    app.setUserObject(new byte[] {1, 0, 0});
                    child(root, "ApplicationExtensions").appendChild(app);
                }
                md.setFromTree(format, root);
                w.writeToSequence(new IIOImage(img, null, md), null);
            }
            w.endWriteSequence();
        } finally {
            w.dispose();
        }
        clear();
    }

    void clear() {
        frames.clear();
        holds.clear();
    }

    private static IIOMetadataNode child(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++) {
            if (root.item(i).getNodeName().equals(name)) {
                return (IIOMetadataNode) root.item(i);
            }
        }
        IIOMetadataNode n = new IIOMetadataNode(name);
        root.appendChild(n);
        return n;
    }

    private static BufferedImage scale(BufferedImage src) {
        if (src.getWidth() <= GIF_WIDTH) {
            return src;
        }
        int h = Math.round(src.getHeight() * (GIF_WIDTH / (float) src.getWidth()));
        BufferedImage dst = new BufferedImage(GIF_WIDTH, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, GIF_WIDTH, h, null);
        g.dispose();
        return dst;
    }
}
