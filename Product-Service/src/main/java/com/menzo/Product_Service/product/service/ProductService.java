package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.product.dto.ImageDtos.AddImagesRequest;
import com.menzo.Product_Service.product.dto.ImageDtos.ReorderRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.CreateProductRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.UpdateProductRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.RejectRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.VariantInput;
import com.menzo.Product_Service.product.dto.product.ProductRequests.AddSizesRequest;
import com.menzo.Product_Service.product.dto.product.ProductRequests.ItemUpdateRequest;
import com.menzo.Product_Service.product.dto.product.response.admin.AdminProductDetail;
import com.menzo.Product_Service.product.service.transaction.ProductApprovalTxService;
import com.menzo.Product_Service.product.service.transaction.ProductElementTxService;
import com.menzo.Product_Service.product.service.transaction.ProductImageTxService;
import com.menzo.Product_Service.product.service.transaction.ProductWriteTxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Orchestrator: remote checks (country in user-service) happen first, outside any DB transaction; the write itself is one short
 * transaction in ProductWriteTxService; files of removed images are deleted only after that transaction committed.
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductWriteTxService writeTx;
    private final ProductImageTxService imageTx;
    private final ProductApprovalTxService approvalTx;
    private final ProductElementTxService elementTx;
    private final ProductViewService views;
    private final CountryGateway countries;
    private final ImageStorage storage;


    //  ---------------------------------------------------------- product write

    /**
     * Create new product
     */
    public AdminProductDetail create(UUID adminId, CreateProductRequest request) {
        countries.require(request.countryOfOriginId(), "countryOfOriginId");
        return done(writeTx.create(adminId, request));
    }


    /**
     * Update product
     */
    public AdminProductDetail update(UUID productId, UpdateProductRequest request) {
        countries.require(request.countryOfOriginId(), "countryOfOriginId");
        return done(writeTx.updateDetails(productId, request));
    }


    /**
     * Update product status (active/inactive)
     */
    public AdminProductDetail setActive(UUID productId, boolean active) {
        return done(writeTx.setActive(productId, active));
    }


    /**
     * Delete product (soft)
     */
    public void delete(UUID productId) {
        writeTx.delete(productId);
    }


    //  ---------------------------------------------------------- product approval

    /**
     * Submit product for approval (or re-approval)
     */
    public AdminProductDetail submit(UUID productId, UUID adminId) {
        return done(approvalTx.submit(productId, adminId));
    }


    /**
     * Approve product
     */
    public AdminProductDetail approve(UUID productId, UUID adminId) {
        return done(approvalTx.approve(productId, adminId));
    }


    /**
     * Reject product approval
     */
    public AdminProductDetail reject(UUID productId, UUID adminId, RejectRequest request) {
        return done(approvalTx.reject(productId, adminId, request.reason()));
    }


    //  ---------------------------------------------------------- product variants

    /**
     * Add product variant (color)
     */
    public AdminProductDetail addVariant(UUID productId, UUID adminId, VariantInput request) {
        return done(elementTx.addVariant(productId, adminId, request));
    }


    /**
     * Update product variant status (active/inactive)
     */
    public AdminProductDetail setVariantActive(UUID variantId, boolean active) {
        return done(elementTx.setVariantActive(variantId, active));
    }


    /**
     * Delete product variant
     */
    public AdminProductDetail deleteVariant(UUID variantId) {
        return done(elementTx.deleteVariant(variantId));
    }


    //  ---------------------------------------------------------- product items

    /**
     * Add product item (size)
     * TODO: add admin trace
     */
    public AdminProductDetail addSizes(UUID variantId, AddSizesRequest request) {
        return done(elementTx.addItems(variantId, request.sizes()));
    }


    /**
     * Update product item
     */
    public AdminProductDetail updateItem(UUID itemId, ItemUpdateRequest request) {
        return done(elementTx.updateItem(itemId, request));
    }


    /**
     * Update product item status (active/inactive)
     */
    public AdminProductDetail setItemActive(UUID itemId, boolean active) {
        return done(elementTx.setItemActive(itemId, active));
    }


    /**
     * Delete product item
     */
    public AdminProductDetail deleteItem(UUID itemId) {
        return done(elementTx.deleteItem(itemId));
    }


    //  ---------------------------------------------------------- product images

    /**
     * Add product images
     */
    public AdminProductDetail addImages(UUID variantId, UUID adminId, AddImagesRequest request) {
        return done(imageTx.addImages(variantId, adminId, request.images()));
    }


    /**
     * Re-order product images
     */
    public AdminProductDetail reorderImages(UUID variantId, ReorderRequest request) {
        return done(imageTx.reorderImages(variantId, request.orderedImageIds(), request.primaryImageId()));
    }


    /**
     * Set product primary image
     */
    public AdminProductDetail setPrimaryImage(UUID imageId) {
        return done(imageTx.setPrimaryImage(imageId));
    }


    /**
     * Delete product image
     */
    public AdminProductDetail deleteImage(UUID imageId) {
        return done(imageTx.deleteImage(imageId));
    }


    //  ------------------------------------------------------------------------------------- helper

    /**
     * finishes the API operation
     *  - return product details using the given product ID
     *  - remove the garbage images (files no longer referenced) if needed (optional)
     */
    private AdminProductDetail done(Written w) {
        w.filesToDelete()
                .forEach(f -> storage.deleteQuietly(f[0], f[1]));
        return views.adminDetail(w.productId());
    }
}
