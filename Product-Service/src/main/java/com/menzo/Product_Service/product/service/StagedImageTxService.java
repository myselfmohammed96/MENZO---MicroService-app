package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.dto.ImageDtos.StagedImageResponse;
import com.menzo.Product_Service.product.entity.product.StagedImage;
import com.menzo.Product_Service.repository.product.StagedImageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Transaction access to the Staged Images
 * Staged imaged -> private to every admin ID
 */
@Service
@RequiredArgsConstructor
public class StagedImageTxService {

    private final StagedImageRepository stagedImageRepo;
    private final CatalogProperties props;
    private final Clock clock;


    /**
     * Check if there is enough room for more images to stage
     * throws if no enough room left
     */
    @Transactional(readOnly = true)
    public void requireRoom(UUID adminId, int incoming) {
        long active = stagedImageRepo.countActive(adminId, LocalDateTime.now(clock));
        if (active + incoming > props.maxStagedImagesPerAdmin()) {
            throw new CatalogException(ErrorCode.LIMIT_REACHED,
                    "You have too many unused uploaded images (" + active + "). Attach or delete some first.");
        }
    }


    /**
     * Record Staged images to DB
     * staged images already stored by the caller
     */
    @Transactional
    public List<StagedImageResponse> record(UUID adminId,
                                            List<ProcessedImage> images,
                                            List<ImageStorage.Stored> stored) {
        LocalDateTime expires = LocalDateTime.now(clock).plus(props.stagedImageTtl());
        List<StagedImageResponse> out = new ArrayList<>();
        for (int i = 0; i < images.size(); i++) {
            ProcessedImage p = images.get(i);
            ImageStorage.Stored s = stored.get(i);

            StagedImage e = new StagedImage();
            e.setAdminId(adminId);
            e.setFilename(s.filename());
            e.setUrl(s.url());
            e.setThumbUrl(s.thumbUrl());
            e.setSha256(p.sha256());
            e.setWidth(p.width());
            e.setHeight(p.height());
            e.setSizeBytes((long) p.main().length);
            e.setExpiresAt(expires);

            stagedImageRepo.save(e);

            out.add(new StagedImageResponse(
                    e.getStagedImageId(),
                    e.getUrl(),
                    e.getThumbUrl(),
                    e.getWidth(),
                    e.getHeight()
            ));
        }
        return out;
    }


    /**
     * Delete staged image by ID, owned by admin
     */
    @Transactional
    public StagedImage delete(UUID adminId, UUID sImageId) {
        StagedImage image = stagedImageRepo.findOwned(List.of(sImageId), adminId).stream()
                .findFirst()
                .orElseThrow(() -> new CatalogException(ErrorCode.STAGED_IMAGE_NOT_FOUND, "Image not found (it may already be attached or expired)."));
        stagedImageRepo.delete(image);
        return image;
    }


    /**
     * Find & Delete expired staged images
     * return the list after deleting
     */
    @Transactional
    public List<StagedImage> deleteExpired(LocalDateTime now, int batch) {
        List<StagedImage> expired = stagedImageRepo.findExpired(now, PageRequest.of(0, batch));
        stagedImageRepo.deleteAll(expired);
        return expired;
    }
}
