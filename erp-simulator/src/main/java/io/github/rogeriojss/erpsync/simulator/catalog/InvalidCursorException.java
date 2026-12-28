package io.github.rogeriojss.erpsync.simulator.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class InvalidCursorException extends ResponseStatusException {

    InvalidCursorException(String token) {
        super(HttpStatus.BAD_REQUEST, "Invalid cursor: " + token);
    }
}
