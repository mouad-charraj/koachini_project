package ma.kochini.coaching.message;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ma.kochini.common.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/messages")
public class MessageController {
    private final MessageService service;

    public MessageController(MessageService service) {
        this.service = service;
    }

    public record MessageDto(UUID id, UUID senderId, UUID recipientId, String body, Instant createdAt, Instant readAt, boolean mine) {
        static MessageDto of(Message m, UUID me) {
            return new MessageDto(m.getId(), m.getSenderId(), m.getRecipientId(), m.getBody(), m.getCreatedAt(), m.getReadAt(), m.getSenderId().equals(me));
        }
    }

    public record NewMessage(@NotBlank(message = "Write a message.") @Size(max = 2000, message = "Keep it under 2000 characters.") String body) {}

    @GetMapping("/conversations")
    public List<MessageService.Conversation> conversations(@AuthenticationPrincipal Jwt jwt) {
        return service.conversations(CurrentUser.from(jwt));
    }

    @GetMapping("/{partnerId}")
    public List<MessageDto> thread(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID partnerId) {
        CurrentUser me = CurrentUser.from(jwt);
        return service.thread(me, partnerId).stream().map(m -> MessageDto.of(m, me.id())).toList();
    }

    @PostMapping("/{partnerId}")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageDto send(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID partnerId, @Valid @RequestBody NewMessage body) {
        CurrentUser me = CurrentUser.from(jwt);
        return MessageDto.of(service.send(me, partnerId, body.body()), me.id());
    }

    @PostMapping("/{partnerId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID partnerId) {
        service.markRead(CurrentUser.from(jwt), partnerId);
    }
}
