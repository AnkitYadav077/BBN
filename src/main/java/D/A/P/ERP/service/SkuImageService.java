package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SkuImage;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SkuImageMapper;
import D.A.P.ERP.payload.response.SkuImageResponse;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SkuImageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * The one picture of a SKU: uploading it, reading it back and taking it off again.
 * <p>
 * A SKU holds at most one image, so an upload onto a SKU that already has one replaces it. The
 * row and the file are kept in step by tying every file deletion to the transaction: the old file
 * goes only once the new row is committed, and a file written by a transaction that rolls back is
 * cleaned up instead of being left behind.
 * <p>
 * Changes are audited against the SKU, not against the image, so one SKU's trail shows its
 * picture coming and going alongside everything else about it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SkuImageService extends BaseService {

    private static final String RESOURCE = "SKU";

    private final SkuImageRepository skuImageRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final ImageStorageService imageStorageService;
    private final SkuImageMapper skuImageMapper;
    private final AuditService auditService;

    /**
     * A stored image ready to be sent back over HTTP.
     */
    public record ImageFile(byte[] bytes, String fileName) {
    }

    /**
     * Uploads the picture of a SKU that was created without one, or replaces the one it has.
     */
    @Transactional
    public SkuImageResponse upload(String skuUid, MultipartFile file) {
        SKUMaster sku = findSku(skuUid);
        SkuImage image = attach(sku, file);
        log.info("SKU image uploaded: skuUid={}, itemCode={}, path={}", skuUid, sku.getItemCode(),
                image.getImagePath());

        return skuImageMapper.toResponse(image);
    }

    /**
     * Converts the upload, writes it and puts it on the SKU, replacing any image already there.
     * The SKU must already be saved, because the file is filed under its uid.
     * <p>
     * Called while creating a SKU as well as from {@link #upload}.
     * <p>
     * The row is saved here rather than left to the cascade from the SKU, so that the uid and the
     * dates are on the object the caller gets back: cascading a brand new row through a merge
     * saves a copy of it and leaves the original without them.
     * <p>
     * Replacing writes over the row the SKU already has rather than swapping in a new one. The
     * {@code sku_id} column is unique, and an insert that waited for the old row to be deleted
     * would collide with it.
     */
    @Transactional
    public SkuImage attach(SKUMaster sku, MultipartFile file) {
        SkuImage image = sku.getImage();
        boolean replacing = image != null;
        String previousPath = replacing ? image.getImagePath() : null;

        ImageStorageService.StoredImage stored = imageStorageService.store(file, sku.getUid());
        // the row is not committed yet; if anything later fails, the file would be an orphan
        deleteFileOnRollback(stored.imagePath());

        if (!replacing) {
            image = new SkuImage();
            sku.setImage(image);
        }
        image.setOriginalFileName(stored.originalFileName());
        image.setOriginalFormat(stored.originalFormat());
        image.setConvertedFileName(stored.convertedFileName());
        image.setConvertedFormat(stored.convertedFormat());
        image.setImagePath(stored.imagePath());
        image.setOriginalSizeBytes(stored.originalSizeBytes());
        image.setConvertedSizeBytes(stored.convertedSizeBytes());

        // an upload under the same name has already overwritten the old file in place
        if (previousPath != null && !previousPath.equals(stored.imagePath())) {
            deleteFileOnCommit(previousPath);
        }

        auditService.recordUpdate(RESOURCE, sku.getUid(), sku.getItemCode(),
                List.of(new AuditChange(replacing ? "image" : "imageAdded", previousPath, stored.imagePath())));

        // flushed so @PrePersist and @PreUpdate have run before the response is built
        return skuImageRepository.saveAndFlush(image);
    }

    public SkuImageResponse getBySkuUid(String skuUid) {
        SkuImage image = findImage(skuUid);
        log.info("SKU image fetched: skuUid={}, path={}", skuUid, image.getImagePath());

        return skuImageMapper.toResponse(image);
    }

    /**
     * The WebP bytes of a SKU's picture.
     */
    public ImageFile download(String skuUid) {
        SkuImage image = findImage(skuUid);
        if (!imageStorageService.exists(image.getImagePath())) {
            // the row says there is a file but the folder disagrees - a wiped volume, usually
            throw new ResourceNotFoundException("SKU image file", "path", image.getImagePath());
        }
        log.info("SKU image downloaded: skuUid={}, path={}", skuUid, image.getImagePath());

        return new ImageFile(imageStorageService.read(image.getImagePath()), image.getConvertedFileName());
    }

    /**
     * Takes the picture off a SKU and deletes its file once that is committed.
     */
    @Transactional
    public void delete(String skuUid) {
        SKUMaster sku = findSku(skuUid);
        SkuImage image = sku.getImage();
        if (image == null) {
            throw new ResourceNotFoundException("SKU image", "skuUid", skuUid);
        }
        String path = image.getImagePath();

        auditService.recordUpdate(RESOURCE, skuUid, sku.getItemCode(),
                List.of(new AuditChange("imageRemoved", path, null)));

        // unlinked and deleted outright rather than left to orphanRemoval, so the row is gone
        // by the time this returns
        sku.setImage(null);
        skuImageRepository.delete(image);
        skuImageRepository.flush();
        deleteFileOnCommit(path);
        log.info("SKU image deleted: skuUid={}, itemCode={}, path={}", skuUid, sku.getItemCode(), path);
    }

    /**
     * Deletes the file behind a SKU's image, used when the SKU itself is deleted. The row goes
     * with the SKU, so only the file is dealt with here.
     */
    public void deleteFileOf(SKUMaster sku) {
        SkuImage image = sku.getImage();
        if (image != null) {
            deleteFileOnCommit(image.getImagePath());
        }
    }

    private SkuImage findImage(String skuUid) {
        return skuImageRepository.findBySkuUid(skuUid)
                .orElseThrow(() -> {
                    // tell them which of the two is missing
                    findSku(skuUid);
                    return new ResourceNotFoundException("SKU image", "skuUid", skuUid);
                });
    }

    private SKUMaster findSku(String skuUid) {
        return skuMasterRepository.findByUid(skuUid)
                .orElseThrow(() -> new ResourceNotFoundException("SKU", "uid", skuUid));
    }

    private void deleteFileOnCommit(String imagePath) {
        afterCompletion(imagePath, TransactionSynchronization.STATUS_COMMITTED);
    }

    private void deleteFileOnRollback(String imagePath) {
        afterCompletion(imagePath, TransactionSynchronization.STATUS_ROLLED_BACK);
    }

    /**
     * Deletes the file once the transaction has finished, and only if it finished the way the
     * caller is waiting for. Outside a transaction the file goes straight away.
     */
    private void afterCompletion(String imagePath, int wantedStatus) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            if (wantedStatus == TransactionSynchronization.STATUS_COMMITTED) {
                imageStorageService.delete(imagePath);
            }
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == wantedStatus) {
                    imageStorageService.delete(imagePath);
                }
            }
        });
    }
}
