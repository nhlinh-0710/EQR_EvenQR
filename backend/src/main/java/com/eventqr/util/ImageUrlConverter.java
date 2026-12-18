package com.eventqr.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Converts stored image paths into clean, web-accessible URLs without leaking server filesystem layout.
 */
public class ImageUrlConverter {

    public static String convertToAccessibleUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isEmpty()) {
            return null;
        }

        if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
            return imageUrl;
        }

        if (imageUrl.startsWith("/")) {
            return imageUrl;
        }

        String normalized = imageUrl.replace('\\', '/');
        if (normalized.startsWith("uploads/images/")) {
            return "/images/" + normalized.substring("uploads/images/".length());
        }
        if (normalized.startsWith("uploads/")) {
            return "/" + normalized;
        }

        String encodedPath = URLEncoder.encode(imageUrl, StandardCharsets.UTF_8);
        return "/api/images/view?path=" + encodedPath;
    }
}
