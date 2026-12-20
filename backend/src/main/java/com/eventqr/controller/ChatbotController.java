package com.eventqr.controller;

import com.eventqr.dto.ChatbotRequest;
import com.eventqr.dto.ChatbotResponse;
import com.eventqr.service.ChatbotService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    private static final Logger logger = LoggerFactory.getLogger(ChatbotController.class);

    private final ChatbotService chatbotService;

    @Autowired
    public ChatbotController(ChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody ChatbotRequest request) {
        if (request == null || request.getMessage() == null || request.getMessage().trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "Vui lòng nhập câu hỏi"));
        }

        try {
            ChatbotResponse response = chatbotService.processMessage(request);
            if (response.isSuccess()) {
                return ResponseEntity.ok(Map.of(
                        "success", true,
                        "message", response.getMessage(),
                        "conversationId", response.getConversationId() != null ? response.getConversationId() : ""
                ));
            }
            return ResponseEntity.internalServerError().body(Map.of(
                    "success", false,
                    "message", response.getMessage(),
                    "error", response.getError() != null ? response.getError() : ""
            ));
        } catch (Exception e) {
            logger.error("Error processing chatbot request: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("success", false, "message", "Đã xảy ra lỗi khi xử lý yêu cầu chatbot. Vui lòng thử lại sau."));
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "ok", "service", "chatbot"));
    }
}

