package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Files on disk
 * (swap this class for S3/GCS later; nothing else touches the file system).
 */
@Slf4j
@Component
public class ImageStorage {

    private final CatalogProperties props;
    private final Path root;

    public ImageStorage(CatalogProperties props) {
        this.props = props;
        this.root = props.storageDir().toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create upload directory " + root, e);
        }
    }


    /**
     * Save processed image (main & thumb)
     */
    public Stored store(ProcessedImage image) {
        //  build random name for main image file
        String base = UUID.randomUUID().toString();
        String filename = base + "." + image.extension();
        //  save main image
        write(filename, image.main());

        //  build name for thumb image file: if there is no thumb image, then main image is used as thumb
        String thumbName = filename;
        if (image.thumb() != null) {
            thumbName = base + "_t." + image.extension();
            try {
                //  save thumb image
                write(thumbName, image.thumb());
            } catch (CatalogException ex) {
                deleteFile(filename);
                throw ex;
            }
        }
        //  return image stored image URLs
        return new Stored(
                filename,
                props.publicUrlPrefix() + "/" + filename,
                props.publicUrlPrefix() + "/" + thumbName
        );
    }


    /**
     * Delete full-size image file & its thumbnail (when different)
     * quiet -> exception tolerance
     */
    public void deleteQuietly(String url, String thumbUrl) {
        deleteByUrl(url);
        if (thumbUrl != null && !thumbUrl.equals(url)) {
            deleteByUrl(thumbUrl);
        }
    }


    //  ------------------------------------------------------------- helpers

    /**
     * save image
     * (both main & thumb images are saved together)
     */
    private void write(String filename, byte[] bytes) {
        Path target = root.resolve(filename).normalize();
        if (!root.equals(target.getParent())) {
            throw new CatalogException(ErrorCode.STORAGE_FAILED, "We couldn't save the image. Please try again.");
        }
        Path tmp = root.resolve(filename + ".part");
        try {
            Files.write(tmp, bytes);
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
                // no action
            }
            throw new CatalogException(ErrorCode.STORAGE_FAILED, "We couldn't save the image. Please try again.", e);
        }
    }


    /**
     * delete image by URL
     */
    private void deleteByUrl(String url) {
        if (url != null && !url.isBlank()) {
            deleteFile(url.substring(url.lastIndexOf('/') + 1));
        }
    }


    /**
     * delete image file by file name (safe)
     */
    private void deleteFile(String filename) {
        try {
            Path target = root.resolve(filename).normalize();
            if (root.equals(target.getParent())) {
                Files.deleteIfExists(target);
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Could not delete image file {}", filename, e);
        }
    }


    //  --------------------------------------------------------------- DTOs

    public record Stored(String filename, String url, String thumbUrl) {
    }
}
