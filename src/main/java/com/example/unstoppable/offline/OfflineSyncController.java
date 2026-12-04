package com.example.unstoppable.offline;

import com.example.unstoppable.service.CurrentUser;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/offline")
public class OfflineSyncController {

    private final OfflineSyncService offlineSyncService;
    private final CurrentUser currentUser;

    public OfflineSyncController(OfflineSyncService offlineSyncService,
            CurrentUser currentUser) {
        this.offlineSyncService = offlineSyncService;
        this.currentUser = currentUser;
    }

    /**
     * Handing the deferred token to a controller is what makes Spring Security
     * write the XSRF-TOKEN cookie, so the cached offline page has a token to
     * echo when it syncs.
     */
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @GetMapping("/sheet/{campaignId}")
    public OfflineSheet sheet(@PathVariable UUID campaignId) {
        return offlineSyncService.sheet(campaignId, currentUser.id());
    }

    @PostMapping("/sync")
    public OfflineSyncResponse sync(@RequestBody OfflineSyncRequest request) {
        if (request == null || request.campaignId() == null) {
            throw new IllegalArgumentException("A campaign is required");
        }
        List<OfflineOperation> operations = request.operations() == null
                ? List.of() : request.operations();
        return offlineSyncService.sync(request.campaignId(), currentUser.id(),
                operations);
    }
}
