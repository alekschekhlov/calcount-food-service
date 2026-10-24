package org.calcount.food.reply;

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
class ReplyController {

    private final ReplyRepository replies;

    ReplyController(ReplyRepository replies) {
        this.replies = replies;
    }

    @GetMapping("/replies/{requestId}")
    @Transactional(readOnly = true)
    ReplyStatus get(@PathVariable UUID requestId) {
        return replies.findById(requestId)
                .map(reply -> new ReplyStatus(requestId, true, reply.getSentAt()))
                .orElse(new ReplyStatus(requestId, false, null));
    }

    @PutMapping("/replies/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void mark(@PathVariable UUID requestId) {
        replies.mark(requestId);
    }
}
