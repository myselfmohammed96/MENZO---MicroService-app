package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.config.CatalogProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Iterator;
import java.security.NoSuchAlgorithmException;

@Slf4j
@Component
@RequiredArgsConstructor
public class ImageProcessor {

    private final CatalogProperties props;


    /**
     * Process & normalize product image file
     * provide thumb for jpg & png, not for webp
     */
    public ProcessedImage process(MultipartFile file, String label) {
        if (file == null || file.isEmpty()) {
            throw new CatalogException(ErrorCode.INVALID_IMAGE, label + ": the file is empty.");
        }
        //  throw if file too large
        if (file.getSize() > props.maxImageSize().toBytes()) {
            throw new CatalogException(ErrorCode.IMAGE_TOO_LARGE, label + ": image must be at most " + props.maxImageSize().toMegabytes() + " MB.");
        }
        //  convert image file to byte[]
        byte[] byteData;
        try {
            byteData = file.getBytes();
        } catch (IOException e) {
            throw new CatalogException(ErrorCode.STORAGE_FAILED, "We couldn't read " + label + ". Please try again.", e);
        }
        //  check image type (jpg | png | webp)
        String type = detectType(byteData);
        if (type == null) {
            throw new CatalogException(ErrorCode.INVALID_IMAGE, label + ": please upload a JPEG, PNG or WebP image.");
        }
        //  get & validate image dimensions
        int[] dimensions = "webp".equals(type) ? webpSize(byteData) : imageIoSize(byteData, type);
        if (dimensions == null) {
            throw new CatalogException(ErrorCode.INVALID_IMAGE, label + " is not a valid image.");
        }
        check(dimensions[0], dimensions[1], label);
        //  return without thumb image for webp
        if ("webp".equals(type)) {
            return new ProcessedImage(
                    byteData,
                    null,
                    "webp",
                    dimensions[0],
                    dimensions[1],
                    sha256(byteData)
            );
        }
        //  return with thumb image for png & jpg
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(byteData));
            if (src == null) {
                throw new CatalogException(ErrorCode.INVALID_IMAGE, label + " is not a valid image.");
            }
            boolean png = "png".equals(type);
            BufferedImage main = fit(src, props.imageMaxSide(), png);
            BufferedImage thumb = fit(main, props.thumbMaxSide(), png);
            byte[] mainBytes = png ? writePng(main) : writeJpeg(main);
            byte[] thumbBytes = png ? writePng(thumb) : writeJpeg(thumb);
            return new ProcessedImage(
                    mainBytes,
                    thumbBytes,
                    png ? "png" : "jpg",
                    main.getWidth(),
                    main.getHeight(),
                    sha256(mainBytes)
            );
        } catch (CatalogException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            log.warn("Rejected undecodable product image: {}", ex.toString());
            throw new CatalogException(ErrorCode.INVALID_IMAGE, label + " is not a valid image.");
        }
    }


    //  ----------------------------------------------------------------------------- helpers

    /**
     * validates image's width, height, total pixel count, and aspect ratio
     * to ensure the image meets configured requirements
     */
    private void check(int w, int h, String label) {
        //  throw if width or height is less than min requirement (in px)
        if (w < props.minImageSide() || h < props.minImageSide()) {
            throw new CatalogException(ErrorCode.IMAGE_DIMENSIONS_INVALID,
                    label + " is too small. Each side must be at least " + props.minImageSide() + " px.");
        }
        //  throw if width or height or total px count is greater than max requirement (in px)
        if (w > props.maxImageSide() || h > props.maxImageSide() || (long) w * h > props.maxImagePixels()) {
            throw new CatalogException(ErrorCode.IMAGE_DIMENSIONS_INVALID,
                    label + " is too large. Each side must be at most " + props.maxImageSide() + " px.");
        }
        //  throw if image has no valid aspect ratio
        double ratio = (double) w / h;
        if (ratio < 0.5 || ratio > 2.0) {
            throw new CatalogException(ErrorCode.IMAGE_DIMENSIONS_INVALID, label + " has an unusual shape. Use a photo between 1:2 and 2:1.");
        }
    }


    /**
     * resizes image to fit within maxSide, while maintaining aspect ratio.
     * shrinks the image if large, never enlarges the image
     *  - alpha = true -> Background stays transparent (ARGB) for PNG
     *  - alpha = false -> Background becomes white (RGB)
     */
    private BufferedImage fit(BufferedImage src, int maxSide, boolean alpha) {
        double ratio = Math.min(1.0, (double) maxSide / Math.max(src.getWidth(), src.getHeight()));
        int nw = Math.max(1, (int) Math.round(src.getWidth() * ratio));
        int nh = Math.max(1, (int) Math.round(src.getHeight() * ratio));
        int wanted = alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        if (ratio >= 1.0 && src.getType() == wanted) {
            return src;
        }
        BufferedImage dst = new BufferedImage(nw, nh, wanted);
        Graphics2D g = dst.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            if (!alpha) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, nw, nh);
            }
            g.drawImage(src, 0, 0, nw, nh, null);
        } finally {
            g.dispose();
        }
        return dst;
    }


    /**
     * converts BufferedImage into PNG format
     * return it as byte array
     */
    private byte[] writePng(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(img, "png", out)) {
            throw new IOException("no PNG writer");
        }
        return out.toByteArray();
    }


    /**
     * converts BufferedImage into JPEG format
     * return it as byte array
     */
    private byte[] writeJpeg(BufferedImage img) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("no JPEG writer");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(props.jpegQuality());
            writer.setOutput(ios);
            writer.write(null, new IIOImage(img, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }


    /**
     * detect image file type by checking file signature or magic numbers (first few bytes).
     * (works for jpg, png, webp)
     */
    private String detectType(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G'
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) {
            return "png";
        }
        if (h.length >= 30 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
            return "webp";
        }
        return null;
    }


    /**
     * extracts width and height of JPG or PNG image
     */
    private int[] imageIoSize(byte[] data, String type) {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("jpg".equals(type) ? "jpeg" : "png");
        if (!readers.hasNext()) {
            return null;
        }
        ImageReader reader = readers.next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            reader.setInput(in, true, true);
            return new int[]{reader.getWidth(0), reader.getHeight(0)};
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            reader.dispose();
        }
    }


    /**
     * extract the WIDTH and HEIGHT (dimensions) of a WEBP image by reading its binary data
     * checks which type of WEBP image is present by reading the chunk name
     *  - VP8X: Extended WEBP format. Reads width and height using le24().
     *  - VP8L: Lossless WEBP format. Extracts width and height using bitwise operations.
     *  - VP8: Standard lossy WEBP format. Checks the image signature and extracts width and height.
     */
    private int[] webpSize(byte[] data) {
        //  reading the chunk name at byte position 12
        String chunk = new String(data, 12, 4, StandardCharsets.US_ASCII);
        switch (chunk) {
            case "VP8X":
                return new int[]{1 + le24(data, 24), 1 + le24(data, 27)};
            case "VP8L":
                if ((data[20] & 0xFF) != 0x2F) {
                    return null;
                }
                int b0 = data[21] & 0xFF, b1 = data[22] & 0xFF, b2 = data[23] & 0xFF, b3 = data[24] & 0xFF;
                return new int[]{1 + (((b1 & 0x3F) << 8) | b0), 1 + (((b3 & 0x0F) << 10) | (b2 << 2) | ((b1 & 0xC0) >> 6))};
            case "VP8 ":
                if ((data[23] & 0xFF) != 0x9D || (data[24] & 0xFF) != 0x01 || (data[25] & 0xFF) != 0x2A) {
                    return null;
                }
                return new int[]{((data[27] & 0x3F) << 8) | (data[26] & 0xFF), ((data[29] & 0x3F) << 8) | (data[28] & 0xFF)};
            default:
                return null;
        }
    }


    /**
     * converts 3 bytes into a single integer
     * le -> little endian (the least significant byte comes first)
     */
    private int le24(byte[] d, int o) {
        return (d[o] & 0xFF) | ((d[o + 1] & 0xFF) << 8) | ((d[o + 2] & 0xFF) << 16);
    }


    /**
     * generate SHA-256 hash of given byte[]
     * return it as hexadecimal string
     */
    private String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest
                    .getInstance("SHA-256")
                    .digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
