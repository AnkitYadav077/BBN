package D.A.P.ERP.payload.response;

/**
 * A file that came with an order mail.
 * <p>
 * Every file is listed, including the ones nothing was read out of. An admin looking at an order
 * that came out wrong needs to see that there was a second attachment nobody opened, and why.
 */
public record MailOrderAttachmentResponse(
        Long id,
        String uid,
        String fileName,
        String contentType,
        Long sizeBytes,

        /** Where to download the file itself, or null when it was not kept. */
        String downloadUrl,

        /** True for the one file the order was actually read from. */
        boolean orderSource,

        /** True when text came out of it. */
        boolean hasText,

        /** Why nothing was read out of it, when nothing was. */
        String skippedReason
) {
}
