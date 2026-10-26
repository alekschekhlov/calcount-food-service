package org.calcount.food.reply;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Telegram's sendMessage has no idempotency key. The gateway checks GET before sending and PUTs
 * after: at-least-once, a duplicate only if the pod dies between send and mark.
 */
@RestController
@Tag(name = "Replies")
class ReplyController {

    private final ReplyRepository replies;

    ReplyController(ReplyRepository replies) {
        this.replies = replies;
    }

    @Operation(summary = "Has the reply for this request been sent?")
    @GetMapping("/replies/{requestId}")
    @Transactional(readOnly = true)
    ReplyStatus get(@Parameter(description = "request_id of the meal request") @PathVariable UUID requestId) {
        return replies.findById(requestId)
                .map(reply -> new ReplyStatus(requestId, true, reply.getSentAt()))
                .orElse(new ReplyStatus(requestId, false, null));
    }

    @Operation(summary = "Mark the reply for this request as sent",
            description = "Idempotent: marking twice keeps the first sent_at.")
    @ApiResponse(responseCode = "204", description = "Marked")
    @PutMapping("/replies/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void mark(@Parameter(description = "request_id of the meal request") @PathVariable UUID requestId) {
        replies.mark(requestId);
    }
}
