package com.batchbeam.worker.outbox;


import com.batchbeam.common.campaign.recipient.CampaignRecipient;

public record SendResult(
        String messageId, CampaignRecipient recipient
) {
}
