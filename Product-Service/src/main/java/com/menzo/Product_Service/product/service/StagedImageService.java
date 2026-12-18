package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.product.dto.ImageDtos.StagedImageResponse;
import com.menzo.Product_Service.product.entity.product.StagedImage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Upload step of the wizard.
 * NOT transactional as a whole: all files are,
 *  - checked first,
 *  - then written,
 *  - then one short transaction records them.
 * Files are removed again if that transaction fails.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StagedImageService {

    private final ImageProcessor processor;
    private final ImageStorage storage;
    private final StagedImageTxService tx;
    private final CatalogProperties props;
    private final Clock clock;


    /**
     * Upload staged images.
     * Images processed, stored & recorded in DB
     */
    public List<StagedImageResponse> upload(UUID adminId, List<MultipartFile> files) {
        List<MultipartFile> given = files == null
                ? List.of()
                : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (given.isEmpty()) {
            throw CatalogException.invalid("files", "Choose at least one image.");
        }
        if (given.size() > props.maxImagesPerVariant()) {
            throw CatalogException.invalid("files", "Upload at most " + props.maxImagesPerVariant() + " images at a time.");
        }
        //  check storage space availability for staged image for given admin
        tx.requireRoom(adminId, given.size());

        //  process images
        List<ProcessedImage> processed = new ArrayList<>();
        for (int i = 0; i < given.size(); i++) {
            processed.add(processor.process(given.get(i), "Image " + (i + 1)));      // everything is validated before anything is written
        }

        //  store files & record in DB
        List<ImageStorage.Stored> stored = new ArrayList<>();
        try {
            for (ProcessedImage p : processed) {
                stored.add(storage.store(p));
            }
            return tx.record(adminId, processed, stored);
        } catch (RuntimeException ex) {
            stored.forEach(s -> storage.deleteQuietly(s.url(), s.thumbUrl()));
            throw ex;
        }
    }


    /**
     * Delete staged image owned by admin
     * both db record & stored file
     */
    public void delete(UUID adminId, UUID sImageId) {
        StagedImage removed = tx.delete(adminId, sImageId);
        storage.deleteQuietly(removed.getUrl(), removed.getThumbUrl());
    }


    /**
     * Purge expired staged images: both db records & stored files
     * called by cleanup scheduler
     */
    public int purgeExpired(int batch) {
        List<StagedImage> expired = tx.deleteExpired(LocalDateTime.now(clock), batch);
        expired.forEach(s -> storage.deleteQuietly(s.getUrl(), s.getThumbUrl()));
        return expired.size();
    }
}
