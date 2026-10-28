package D.A.P.ERP.utils;

/**
 * The URL a stored SKU image is served from. Responses carry it so the frontend never has to
 * build a path out of the storage folder, which it knows nothing about.
 */
public final class SkuImageUrl {

    private static final String TEMPLATE = "/api/v1/skus/%s/image/file";

    private SkuImageUrl() {
    }

    public static String of(String skuUid) {
        return skuUid == null ? null : String.format(TEMPLATE, skuUid);
    }
}
