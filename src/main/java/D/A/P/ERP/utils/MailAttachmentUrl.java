package D.A.P.ERP.utils;

/**
 * The URL a stored order document is served from. Responses carry it so the frontend never has
 * to build a path out of the bucket prefix, which it knows nothing about.
 */
public final class MailAttachmentUrl {

    private static final String TEMPLATE = "/api/v1/mail-orders/%s/attachments/%s/file";

    private MailAttachmentUrl() {
    }

    public static String of(String mailOrderUid, String attachmentUid) {
        return mailOrderUid == null || attachmentUid == null
                ? null : String.format(TEMPLATE, mailOrderUid, attachmentUid);
    }
}
