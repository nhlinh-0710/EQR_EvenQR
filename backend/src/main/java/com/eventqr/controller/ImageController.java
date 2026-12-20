package com.eventqr.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;

@RestController
@RequestMapping("/api/images")
public class ImageController {

    private static final Logger logger = LoggerFactory.getLogger(ImageController.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");

    private final Path baseDir;

    @Autowired
    public ImageController(@Value("${file.upload-dir:uploads/images/events}") String uploadDir) {
        this.baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @GetMapping("/view")
    public ResponseEntity<Resource> getImage(@RequestParam String path) {
        if (path == null || path.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        try {
            Path filePath = resolveSafePath(path);
            if (filePath == null) {
                logger.warn("Blocked unauthorized image path access: {}", path);
                return ResponseEntity.badRequest().build();
            }

            String filename = filePath.getFileName().toString();
            String lowerFilename = filename.toLowerCase();
            if (ALLOWED_EXTENSIONS.stream().noneMatch(lowerFilename::endsWith)) {
                logger.warn("Rejected disallowed image file extension: {}", filename);
                return ResponseEntity.badRequest().build();
            }

            if (!Files.exists(filePath) || !Files.isRegularFile(filePath) || !Files.isReadable(filePath)) {
                logger.warn("Requested image not found: {}", path);
                return ResponseEntity.notFound().build();
            }

            if (Files.exists(baseDir) && !filePath.toRealPath().startsWith(baseDir.toRealPath())) {
                logger.warn("Blocked symlink traversal attempt: {}", path);
                return ResponseEntity.badRequest().build();
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                return ResponseEntity.notFound().build();
            }

            String safeDispositionName = filename.replaceAll("[\r\n\"]", "");
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(determineContentType(lowerFilename)))
                    .header("X-Content-Type-Options", "nosniff")
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeDispositionName + "\"")
                    .body(resource);
        } catch (InvalidPathException | IOException e) {
            logger.warn("Failed to read image path {}: {}", path, e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    private Path resolveSafePath(String rawPath) {
        Path input = Paths.get(rawPath.trim());
        Path candidate;
        if (input.isAbsolute()) {
            candidate = input.normalize();
        } else {
            Path fromCwd = input.toAbsolutePath().normalize();
            candidate = fromCwd.startsWith(baseDir)
                    ? fromCwd
                    : baseDir.resolve(input).normalize();
        }
        return candidate.startsWith(baseDir) ? candidate : null;
    }

    private static String determineContentType(String lowerFilename) {
        if (lowerFilename.endsWith(".jpg") || lowerFilename.endsWith(".jpeg")) return "image/jpeg";
        if (lowerFilename.endsWith(".png")) return "image/png";
        if (lowerFilename.endsWith(".gif")) return "image/gif";
        if (lowerFilename.endsWith(".webp")) return "image/webp";
        return MediaType.APPLICATION_OCTET_STREAM_VALUE;
    }
}
