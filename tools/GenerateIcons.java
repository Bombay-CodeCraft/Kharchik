import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Generates exact Kharchik PNG, Windows ICO, and macOS ICNS icons from the
 * Icons.java wallet path.
 */
public class GenerateIcons {
    private static final Color BG = Color.decode("#193c2d");
    private static final Color STROKE = Color.decode("#deedb4");

    /**
     * Usage: java GenerateIcons.java [resourcesDir] [outDir]
     * resourcesDir gets icon.png and icon-32.png (default: src/main/resources if it exists, else ./resources).
     * outDir gets icon.ico and icon.icns (default: ./icons-out).
     */
    public static void main(String[] args) throws IOException {
        Path maven = Path.of("src", "main", "resources");
        Path resources = args.length > 0 ? Path.of(args[0])
                : Files.isDirectory(maven) ? maven : Path.of("resources");
        Path outIcons = args.length > 1 ? Path.of(args[1]) : Path.of("icons-out");
        Files.createDirectories(resources);
        Files.createDirectories(outIcons);

        // Runtime icons loaded by App.java
        Files.write(resources.resolve("icon.png"), renderPng(512, 0.02));
        Files.write(resources.resolve("icon-32.png"), renderPng(32, 0.0));

        // Installer / executable icons (Windows + macOS)
        writeIco(outIcons.resolve("icon.ico"), new int[] { 16, 24, 32, 48, 64, 128, 256 });
        writeIcns(outIcons.resolve("icon.icns"));

        System.out.println("Updated: " + resources.resolve("icon.png") + ", " + resources.resolve("icon-32.png"));
        System.out.println("Created: " + outIcons.resolve("icon.ico") + ", " + outIcons.resolve("icon.icns"));
    }

    private static byte[] renderPng(int size, double marginFrac) throws IOException {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        double margin = size * marginFrac;
        double tileSize = size - 2.0 * margin;
        double radius = tileSize * 0.30; // matches 12px radius on 40px tile in app.css

        g.setColor(BG);
        g.fill(new RoundRectangle2D.Double(margin, margin, tileSize, tileSize, radius * 2.0, radius * 2.0));

        double walletRatio = size <= 32 ? 0.68 : 0.60;
        double strokeWidth = size <= 24 ? 2.2 : (size <= 48 ? 1.9 : 1.75);
        double scale = (tileSize * walletRatio) / 24.0;

        g.translate(size / 2.0 - 12.0 * scale, size / 2.0 - 12.0 * scale);
        g.scale(scale, scale);
        g.setColor(STROKE);
        g.setStroke(new BasicStroke((float) strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(walletPath());
        g.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    private static Path2D walletPath() {
        Path2D p = new Path2D.Double();
        // M20 8V6a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h13a2 2 0 0 0 2-2v-2
        p.moveTo(20, 8);
        p.lineTo(20, 6);
        p.append(new Arc2D.Double(16, 4, 4, 4, 0, 90, Arc2D.OPEN), true);
        p.lineTo(5, 4);
        p.append(new Arc2D.Double(3, 4, 4, 4, 90, 90, Arc2D.OPEN), true);
        p.lineTo(3, 18);
        p.append(new Arc2D.Double(3, 16, 4, 4, 180, 90, Arc2D.OPEN), true);
        p.lineTo(18, 20);
        p.append(new Arc2D.Double(16, 16, 4, 4, 270, 90, Arc2D.OPEN), true);
        p.lineTo(20, 16);

        // m-3-8h4v8h-4a4 4 0 0 1 0-8Z
        p.moveTo(17, 8);
        p.lineTo(21, 8);
        p.lineTo(21, 16);
        p.lineTo(17, 16);
        p.append(new Arc2D.Double(13, 8, 8, 8, 270, -180, Arc2D.OPEN), true);
        p.closePath();
        return p;
    }

    private static void writeIco(Path out, int[] sizes) throws IOException {
        byte[][] pngs = new byte[sizes.length][];
        for (int i = 0; i < sizes.length; i++) {
            double margin = sizes[i] <= 32 ? 0.0 : 0.03;
            pngs[i] = renderPng(sizes[i], margin);
        }

        ByteBuffer header = ByteBuffer.allocate(6 + 16 * sizes.length).order(ByteOrder.LITTLE_ENDIAN);
        header.putShort((short) 0);
        header.putShort((short) 1);
        header.putShort((short) sizes.length);

        int offset = 6 + 16 * sizes.length;
        for (int i = 0; i < sizes.length; i++) {
            byte dim = (byte) (sizes[i] >= 256 ? 0 : sizes[i]);
            header.put(dim).put(dim).put((byte) 0).put((byte) 0);
            header.putShort((short) 1).putShort((short) 32);
            header.putInt(pngs[i].length).putInt(offset);
            offset += pngs[i].length;
        }

        try (var os = Files.newOutputStream(out)) {
            os.write(header.array());
            for (byte[] png : pngs)
                os.write(png);
        }
    }

    private static void writeIcns(Path out) throws IOException {
        Map<Integer, byte[]> cache = new HashMap<>();
        int[] specSizes = { 16, 32, 64, 128, 256, 512, 1024 };
        for (int s : specSizes)
            cache.put(s, renderPng(s, 0.09)); // macOS Dock-friendly padding

        Map<String, byte[]> chunks = new LinkedHashMap<>();
        chunks.put("icp4", cache.get(16));
        chunks.put("icp5", cache.get(32));
        chunks.put("icp6", cache.get(64));
        chunks.put("ic07", cache.get(128));
        chunks.put("ic08", cache.get(256));
        chunks.put("ic09", cache.get(512));
        chunks.put("ic10", cache.get(1024));
        chunks.put("ic11", cache.get(32)); // 16x16@2x
        chunks.put("ic12", cache.get(64)); // 32x32@2x
        chunks.put("ic13", cache.get(256)); // 128x128@2x
        chunks.put("ic14", cache.get(512)); // 256x256@2x

        int total = 8;
        for (byte[] data : chunks.values())
            total += 8 + data.length;

        try (DataOutputStream dos = new DataOutputStream(Files.newOutputStream(out))) {
            dos.write("icns".getBytes(StandardCharsets.US_ASCII));
            dos.writeInt(total);
            for (var entry : chunks.entrySet()) {
                byte[] data = entry.getValue();
                dos.write(entry.getKey().getBytes(StandardCharsets.US_ASCII));
                dos.writeInt(8 + data.length);
                dos.write(data);
            }
        }
    }
}