package com.batchbeam.worker.outbox;

import com.batchbeam.common.campaign.recipient.CampaignRecipient;

public record BatchSendOutcome(
        CampaignRecipient recipient,
        String messageId,
        String errorMessage
) {
    boolean succeeded() {
        return messageId != null;
    }
    boolean suppressed() {
        return "SUPPRESSED".equals(errorMessage);
    }
}
