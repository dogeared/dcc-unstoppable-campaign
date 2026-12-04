package com.example.unstoppable.offline;

import com.example.unstoppable.service.CampaignNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * The offline page talks JSON, so errors must not be an HTML login redirect or
 * a stack trace. Permission failures stay vague on purpose.
 */
@RestControllerAdvice(assignableTypes = OfflineSyncController.class)
public class OfflineApiExceptionHandler {

    @ExceptionHandler({CampaignNotFoundException.class, AccessDeniedException.class})
    public ResponseEntity<Map<String, String>> notAvailable() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "That campaign is not available"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest()
                .body(Map.of("error", exception.getMessage() == null
                        ? "That request is not valid" : exception.getMessage()));
    }
}
