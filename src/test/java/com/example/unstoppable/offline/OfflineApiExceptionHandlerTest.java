package com.example.unstoppable.offline;

import com.example.unstoppable.service.CampaignNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OfflineApiExceptionHandlerTest {

    private final OfflineApiExceptionHandler handler = new OfflineApiExceptionHandler();

    @Test
    void hidesMissingCampaignsAndPermissionFailures() {
        assertNotFound(handler.notAvailable());
    }

    @Test
    void mapsValidationFailuresToBadRequest() {
        ResponseEntity<Map<String, String>> response = handler.badRequest(
                new IllegalArgumentException("Boss and quest XP cannot be negative"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("error",
                "Boss and quest XP cannot be negative");
    }

    @Test
    void fallsBackToAGenericValidationMessage() {
        ResponseEntity<Map<String, String>> response = handler.badRequest(
                new IllegalArgumentException());

        assertThat(response.getBody()).containsEntry("error",
                "That request is not valid");
    }

    private static void assertNotFound(ResponseEntity<Map<String, String>> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).containsEntry("error",
                "That campaign is not available");
    }

    @Test
    void declaresTheCampaignAndAccessExceptions() throws NoSuchMethodException {
        var annotation = OfflineApiExceptionHandler.class
                .getMethod("notAvailable")
                .getAnnotation(org.springframework.web.bind.annotation.ExceptionHandler.class);

        assertThat(annotation.value()).contains(CampaignNotFoundException.class,
                AccessDeniedException.class);
    }
}
