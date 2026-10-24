package org.calcount.food.user;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class UserController {

    private final UserService service;

    UserController(UserService service) {
        this.service = service;
    }

    /** Idempotent by method: the same account always maps to the same user. */
    @PutMapping("/identities/{provider}/{externalId}")
    UserResponse identity(@PathVariable String provider, @PathVariable String externalId,
            @RequestBody(required = false) IdentityRequest defaults) {
        return service.resolveIdentity(provider, externalId, defaults);
    }

    @PutMapping("/users/{id}")
    UserResponse update(@PathVariable long id, @Valid @RequestBody UserUpdateRequest request) {
        return service.update(id, request);
    }
}
