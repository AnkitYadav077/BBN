package D.A.P.ERP.service.storage;

/**
 * Where converted images are kept. One implementation writes to a folder on disk, the other to
 * an S3 bucket; {@code erp.storage.type} picks which one the app runs with.
 * <p>
 * Every path is relative to the storage root - the folder on disk, the key prefix in the bucket -
 * and that is exactly what the database holds. A row written against one backend therefore still
 * reads against the other, so moving from a local folder to a bucket is a config change and a
 * file copy, not a migration.
 */
public interface ImageStore {

    void put(String path, byte[] bytes, String contentType);

    byte[] get(String path);

    /**
     * Deletes the file. A path that is already gone is not an error.
     */
    void delete(String path);

    boolean exists(String path);

    /**
     * Where this store puts things, for the line it logs at startup.
     */
    String describe();
}
