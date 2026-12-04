package com.example.unstoppable.offline;

import com.example.unstoppable.service.CampaignService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class OfflineSyncService {

    private final CampaignService campaignService;
    private final OfflineOperationApplier applier;

    public OfflineSyncService(CampaignService campaignService,
            OfflineOperationApplier applier) {
        this.campaignService = campaignService;
        this.applier = applier;
    }

    public OfflineSheet sheet(UUID campaignId, String subject) {
        return OfflineSheet.from(campaignService.load(campaignId, subject));
    }

    public OfflineSyncResponse sync(UUID campaignId, String subject,
            List<OfflineOperation> operations) {
        List<OfflineSyncResult> results = new ArrayList<>();
        if (operations != null) {
            for (OfflineOperation operation : operations) {
                if (operation == null) {
                    results.add(OfflineSyncResult.failed(null,
                            "Offline operation is empty"));
                    continue;
                }
                try {
                    results.add(applier.apply(campaignId, subject, operation));
                } catch (RuntimeException exception) {
                    results.add(OfflineSyncResult.failed(operation.id(),
                            message(exception)));
                }
            }
        }
        return new OfflineSyncResponse(results, sheet(campaignId, subject));
    }

    private static String message(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank()
                ? "That change could not be saved"
                : message;
    }
}
