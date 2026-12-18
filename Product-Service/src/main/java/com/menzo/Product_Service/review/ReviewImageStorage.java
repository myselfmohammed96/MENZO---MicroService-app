package com.menzo.Product_Service.review;

import com.example.productservice.catalog.common.CatalogErrorCode;
import com.example.productservice.catalog.common.CatalogException;
import com.example.productservice.commerce.config.CommerceProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Review photos on disk (swap for S3/GCS later). Only JPEG / PNG / WEBP, recognised by their first bytes, size-limited, saved under a random name.
 * prepare() checks everything first; write() saves; nothing is written if any photo is bad.
 */
@Slf4j
@Component
public class ReviewImageStorage {

    public record Prepared(byte[] bytes, String ext) {
    }

    public record Stored(String filename, String url) {
    }

    private final CommerceProperties.Review cfg;
    private final Path root;

    public ReviewImageStorage(CommerceProperties props) {
        this.cfg = props.review();
        this.root = Path.of(cfg.storageDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create review upload directory " + root, e);
        }
    }

    public Path root() {
        return root;
    }

    public String publicPrefix() {
        return cfg.publicUrlPrefix();
    }

    public List<Prepared> prepare(List<MultipartFile> files, int maxAllowed) {
        List<MultipartFile> given = files == null ? List.of() : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (given.size() > maxAllowed) {
            throw CatalogException.invalid("files", "You can add up to " + cfg.maxImages() + " photos to a review.");
        }
        List<Prepared> out = new ArrayList<>();
        for (int i = 0; i < given.size(); i++) {
            MultipartFile f = given.get(i);
            if (f.getSize() > cfg.maxImageSize().toBytes()) {
                throw CatalogException.invalid("files", "Photo " + (i + 1) + " is too large (limit " + cfg.maxImageSize().toMegabytes() + " MB).");
            }
            byte[] bytes;
            try {
                bytes = f.getBytes();
            } catch (IOException e) {
                throw new CatalogException(CatalogErrorCode.STORAGE_FAILED, "We couldn't read photo " + (i + 1) + ".", e);
            }
            String ext = detect(bytes);
            if (ext == null) {
                throw CatalogException.invalid("files", "Photo " + (i + 1) + " must be a JPG, PNG or WEBP image.");
            }
            out.add(new Prepared(bytes, ext));
        }
        return out;
    }

    public List<Stored> write(List<Prepared> images) {
        List<Stored> stored = new ArrayList<>();
        try {
            for (Prepared p : images) {
                String name = UUID.randomUUID() + "." + p.ext();
                Path tmp = root.resolve(name + ".part");
                Files.write(tmp, p.bytes());
                Files.move(tmp, root.resolve(name).normalize(), StandardCopyOption.ATOMIC_MOVE);
                stored.add(new Stored(name, cfg.publicUrlPrefix() + "/" + name));
            }
            return stored;
        } catch (IOException e) {
            stored.forEach(s -> delete(s.filename()));
            throw new CatalogException(CatalogErrorCode.STORAGE_FAILED, "We couldn't save your photos. Please try again.", e);
        }
    }

    public void delete(String filename) {
        try {
            Path p = root.resolve(filename).normalize();
            if (root.equals(p.getParent())) {
                Files.deleteIfExists(p);
            }
        } catch (IOException e) {
            log.warn("Could not delete review photo {}: {}", filename, e.getMessage());
        }
    }

    static String detect(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G' && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }
}
