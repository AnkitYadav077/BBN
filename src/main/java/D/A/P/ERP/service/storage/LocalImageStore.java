package D.A.P.ERP.service.storage;

import D.A.P.ERP.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Keeps files in a folder next to the app. This is the local development backend; production
 * runs on {@link S3ImageStore} instead.
 * <p>
 * The folder is given to it rather than read from the settings, because there is more than one
 * of these: SKU images have theirs and order documents have theirs, side by side. A store that
 * knew its own folder could only ever be one of them.
 */
@Slf4j
public class LocalImageStore implements ImageStore {

    private final Path root;

    public LocalImageStore(String folder) {
        this.root = Path.of(folder).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create the storage folder at " + root, e);
        }
    }

    @Override
    public void put(String path, byte[] bytes, String contentType) {
        Path target = resolve(path);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the image to " + target, e);
        }
    }

    @Override
    public byte[] get(String path) {
        Path file = resolve(path);
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the image at " + file, e);
        }
    }

    @Override
    public void delete(String path) {
        Path file = resolve(path);
        try {
            boolean deleted = Files.deleteIfExists(file);
            deleteFolderIfEmpty(file.getParent());
            log.info("Image {}: path={}", deleted ? "deleted" : "already gone", path);
        } catch (IOException e) {
            // the row is gone whatever happens here, so a leftover file is logged, not thrown
            log.warn("Could not delete the image at {}: {}", file, e.getMessage());
        }
    }

    @Override
    public boolean exists(String path) {
        return Files.isRegularFile(resolve(path));
    }

    @Override
    public String describe() {
        return "the folder " + root;
    }

    /**
     * Turns a stored path into a real file, refusing anything that would climb out of the folder.
     */
    private Path resolve(String path) {
        Path file = root.resolve(path).normalize();
        if (!file.startsWith(root)) {
            throw new BadRequestException("Image path is outside the storage folder: " + path);
        }
        return file;
    }

    /**
     * A subfolder goes once the last file in it does, so the storage folder does not fill up
     * with empty directories.
     */
    private void deleteFolderIfEmpty(Path folder) throws IOException {
        if (folder == null || folder.equals(root) || !Files.isDirectory(folder)) {
            return;
        }
        try (var entries = Files.list(folder)) {
            if (entries.findAny().isEmpty()) {
                Files.deleteIfExists(folder);
            }
        }
    }
}
