package com.eventqr.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger logger = LoggerFactory.getLogger(FileStorageService.class);
    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");

    @Value("${file.upload-dir:uploads/images/events}")
    private String uploadDir;

    private Path uploadPath;

    @PostConstruct
    public void init() {
        try {
            this.uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            if (!Files.exists(this.uploadPath)) {
                Files.createDirectories(this.uploadPath);
                logger.info("Initialized upload directory: {}", this.uploadPath);
            }
        } catch (IOException e) {
            throw new RuntimeException("Không thể khởi tạo thư mục lưu trữ file: " + uploadDir, e);
        }
    }

    public String saveFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }

        if (!isValidImageFile(file)) {
            throw new IllegalArgumentException("Chỉ chấp nhận file ảnh (jpg, png, gif, webp)");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Kích thước file không được vượt quá 10MB");
        }

        String originalFilename = file.getOriginalFilename();
        String fileExtension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            String candidateExt = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
            if (!ALLOWED_EXTENSIONS.contains(candidateExt)) {
                throw new IllegalArgumentException("Định dạng phần mở rộng file không được hỗ trợ: " + candidateExt);
            }
            fileExtension = candidateExt;
        }

        String uniqueFilename = UUID.randomUUID() + fileExtension;
        Path targetLocation = this.uploadPath.resolve(uniqueFilename).normalize();
        if (!targetLocation.startsWith(this.uploadPath)) {
            throw new IllegalArgumentException("Tên file không hợp lệ");
        }

        Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);

        // Prefer portable relative path if inside current working directory
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        if (targetLocation.startsWith(cwd)) {
            String relativePath = cwd.relativize(targetLocation).toString().replace('\\', '/');
            logger.info("Saved uploaded image to portable path: {}", relativePath);
            return relativePath;
        }

        String savedPath = targetLocation.toString();
        logger.info("Saved uploaded image: {}", savedPath);
        return savedPath;
    }

    public void deleteFile(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return;
        }
        if (filePath.startsWith("http://") || filePath.startsWith("https://")) {
            return;
        }

        try {
            Path candidate = resolveStoredPath(filePath).toAbsolutePath().normalize();
            Path uploadsRoot = Paths.get("uploads").toAbsolutePath().normalize();
            boolean insideAllowedRoot = candidate.startsWith(uploadsRoot)
                    || (this.uploadPath != null && candidate.startsWith(this.uploadPath));
            if (!insideAllowedRoot) {
                logger.warn("Blocked deletion outside upload directory: {}", filePath);
                return;
            }
            if (Files.exists(candidate) && Files.isRegularFile(candidate)) {
                Files.delete(candidate);
                logger.info("Deleted file: {}", candidate);
            }
        } catch (IOException e) {
            logger.warn("Unable to delete file {}: {}", filePath, e.getMessage());
        }
    }

    private Path resolveStoredPath(String storedPath) {
        if (storedPath.startsWith("/images/")) {
            return Paths.get("uploads", storedPath.substring(1)).normalize();
        }
        if (storedPath.startsWith("/uploads/")) {
            return Paths.get(storedPath.substring(1)).normalize();
        }
        return Paths.get(storedPath).normalize();
    }

    public boolean isValidImageFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return false;
        }
        String contentType = file.getContentType();
        if (contentType == null) {
            return false;
        }
        return contentType.equals("image/jpeg")
                || contentType.equals("image/jpg")
                || contentType.equals("image/png")
                || contentType.equals("image/gif")
                || contentType.equals("image/webp");
    }

    public String getUploadPath() {
        return this.uploadPath != null ? this.uploadPath.toString() : uploadDir;
    }
}
