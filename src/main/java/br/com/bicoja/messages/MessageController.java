package br.com.bicoja.messages;

import br.com.bicoja.jobs.JobRole;
import br.com.bicoja.messages.dto.ConversationView;
import br.com.bicoja.messages.dto.MessageResponse;
import br.com.bicoja.messages.dto.SendMessageRequest;
import br.com.bicoja.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/conversations")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    public List<ConversationView> list(@RequestParam(required = false) JobRole role) {
        return messageService.list(CurrentUser.id(), role);
    }

    @GetMapping("/{id}/messages")
    public List<MessageResponse> messages(@PathVariable UUID id, @RequestParam(required = false) Instant after) {
        UUID userId = CurrentUser.id();

        return messageService.messages(userId, id, after).stream()
                .map(message -> MessageResponse.from(message, userId))
                .toList();
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@PathVariable UUID id, @Valid @RequestBody SendMessageRequest request) {
        UUID userId = CurrentUser.id();

        return MessageResponse.from(messageService.send(userId, id, request.text()), userId);
    }
}
