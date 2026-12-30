package com.paisa.receipts;

import com.paisa.common.ApiException;
import com.paisa.config.PaisaProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Keeps receipt photos in the uploads folder. Swap this class for S3 when the app goes live. */
@Service
public class FileStorage {

    private static final Logger log = LoggerFactory.getLogger(FileStorage.class);

    private final Path root;

    public FileStorage(PaisaProperties props) {
        this.root = Path.of(props.uploadDir()).toAbsolutePath().normalize();
    }

    /** Looks at the first bytes instead of trusting the file name. Returns "jpg", "png", "webp" or null. */
    public static String imageType(byte[] b) {
        if (b.length > 12) {
            if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) {
                return "jpg";
            }
            if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
                return "png";
            }
            if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
                return "webp";
            }
        }
        return null;
    }

    public String save(Long userId, byte[] data, String type) {
        String name = UUID.randomUUID() + "." + type;
        try {
            Path dir = root.resolve(String.valueOf(userId));
            Files.createDirectories(dir);
            Files.write(dir.resolve(name), data);
            return name;
        } catch (IOException e) {
            log.error("Receipt could not be saved", e);
            throw new ApiException(500, "The photo could not be saved.");
        }
    }

    public byte[] read(Long userId, String name) {
        if (!name.matches("[0-9a-f-]{36}\\.(jpg|png|webp)")) {
            throw ApiException.notFound("The receipt");
        }
        try {
            return Files.readAllBytes(root.resolve(String.valueOf(userId)).resolve(name));
        } catch (IOException e) {
            throw ApiException.notFound("The receipt");
        }
    }

    public void deleteAll(Long userId) {
        Path dir = root.resolve(String.valueOf(userId));
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            List<Path> all = files.sorted(Comparator.reverseOrder()).toList();
            for (Path p : all) {
                Files.delete(p);
            }
        } catch (IOException e) {
            log.warn("Some receipts of user {} could not be deleted", userId, e);
        }
    }
}
