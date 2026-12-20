package com.eventqr.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.*;

class ImageControllerTest {

    private Path tempDir;
    private Path baseDir;
    private ImageController controller;

    @BeforeEach
    void setUp() throws Exception {
        tempDir = Files.createTempDirectory("img-test");
        baseDir = tempDir.resolve("uploads");
        Files.createDirectories(baseDir);

        controller = new ImageController(baseDir.toString());
    }

    @AfterEach
    void tearDown() throws Exception {
        Files.walk(tempDir)
                .sorted(Comparator.reverseOrder())
                .map(Path::toFile)
                .forEach(File::delete);
    }

    @Test
    void getImage_withValidAbsolutePath_shouldReturnResourceWithNosniff() throws Exception {
        Path file = baseDir.resolve("test.jpg");
        Files.write(file, new byte[]{1, 2, 3});

        ResponseEntity<Resource> response = controller.getImage(file.toString());

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("image/jpeg", response.getHeaders().getContentType().toString());
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
    }

    @Test
    void getImage_withValidRelativeFilename_shouldReturnResource() throws Exception {
        Path file = baseDir.resolve("banner.png");
        Files.write(file, new byte[]{1, 2, 3});

        ResponseEntity<Resource> response = controller.getImage("banner.png");

        assertEquals(200, response.getStatusCode().value());
        assertEquals("image/png", response.getHeaders().getContentType().toString());
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
    }

    @Test
    void getImage_withGifAndWebp_shouldReturnMatchingContentType() throws Exception {
        Path gif = baseDir.resolve("anim.gif");
        Path webp = baseDir.resolve("photo.webp");
        Files.write(gif, new byte[]{1});
        Files.write(webp, new byte[]{1});

        assertEquals("image/gif", controller.getImage("anim.gif").getHeaders().getContentType().toString());
        assertEquals("image/webp", controller.getImage("photo.webp").getHeaders().getContentType().toString());
    }

    @Test
    void getImage_withSvgFile_shouldRejectWithBadRequest() throws Exception {
        Path svgFile = baseDir.resolve("xss.svg");
        Files.writeString(svgFile, "<svg onload=\"alert(1)\"></svg>");

        ResponseEntity<Resource> response = controller.getImage("xss.svg");

        assertEquals(400, response.getStatusCode().value());
        assertNull(response.getBody());
    }

    @Test
    void getImage_withPathTraversal_shouldReturnBadRequest() throws Exception {
        Path outside = tempDir.resolve("outside.jpg");
        Files.write(outside, new byte[]{1});

        assertEquals(400, controller.getImage(outside.toString()).getStatusCode().value());
        assertEquals(400, controller.getImage("../outside.jpg").getStatusCode().value());
    }

    @Test
    void getImage_whenFileNotFound_shouldReturnNotFound() {
        ResponseEntity<Resource> response = controller.getImage("nonexistent.jpg");

        assertEquals(404, response.getStatusCode().value());
    }

    @Test
    void getImage_withDisallowedExtension_shouldReturnBadRequest() throws Exception {
        Path file = baseDir.resolve("secret.txt");
        Files.writeString(file, "secret");

        ResponseEntity<Resource> response = controller.getImage("secret.txt");

        assertEquals(400, response.getStatusCode().value());
    }

    @Test
    void getImage_whenNullOrBlank_shouldReturnBadRequest() {
        assertEquals(400, controller.getImage(null).getStatusCode().value());
        assertEquals(400, controller.getImage("   ").getStatusCode().value());
    }
}
