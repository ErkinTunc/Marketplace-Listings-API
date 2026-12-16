
package com.app.listings.messaging;

import com.app.listings.application.service.UserService;
import com.app.listings.messaging.dto.MessageRequestDto;
import com.app.listings.messaging.dto.MessageResponseDto;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.app.listings.messaging.dto.MessageThreadDto;

import java.util.List;

/**
 * REST controller for listing conversations.
 * Delegates message processing to the messaging service.
 */
@RestController
@RequestMapping("/listings/{id}/messages")
public class MessageController {

    // --------------------- Attributes -----------------

    private final MessageService messageService;
    private final UserService userService;

    // --------------------- Constructor -----------------

    public MessageController(
            MessageService messageService,
            UserService userService) {

        this.messageService = messageService;
        this.userService = userService;
    }

    // --------------------- Message Submission -----------------

    /**
     * Accepts an opening or reply message from an
     * authenticated user.
     *
     * The sender identity is resolved from authentication
     * rather than client-provided information.
     *
     * @param id             the listing identifier
     * @param request        the validated message content
     * @param authentication the authenticated user identity
     * @return the accepted message with HTTP 202
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MessageResponseDto> send(
            @PathVariable Long id,
            @Valid @RequestBody MessageRequestDto request,
            Authentication authentication) {

        Long callerId = userService
                .findByEmail(authentication.getName())
                .getId();

        MessageResponseDto response = messageService.send(
                id,
                callerId,
                request.inReplyTo(),
                request.body());

        return ResponseEntity.accepted().body(response);
    }

    // --------------------- Conversation Retrieval -----------------

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<MessageThreadDto>> readThread(
            @PathVariable Long id,
            Authentication authentication) {

        Long callerId = userService
                .findByEmail(authentication.getName())
                .getId();

        List<MessageThreadDto> messages = messageService.readThread(id, callerId);

        return ResponseEntity.ok(messages);
    }

}
