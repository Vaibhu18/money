package com.moneymanager.controller;

import com.moneymanager.dto.ChatRequestDTO;
import com.moneymanager.dto.ChatResponseDTO;
import com.moneymanager.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;

    @PostMapping
    public ResponseEntity<ChatResponseDTO> chat(@RequestBody ChatRequestDTO request) {
        return ResponseEntity.ok(chatService.processMessage(request.getMessage()));
    }
}