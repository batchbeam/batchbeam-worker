package com.batchbeam.worker.outbox;


import com.batchbeam.common.account.Account;
import com.batchbeam.common.account.AccountRepository;
import com.batchbeam.common.connection.Connection;
import com.batchbeam.common.connection.ConnectionRepository;
import com.batchbeam.worker.IntegrationTest;
import com.batchbeam.worker.TestContainersConfiguration;
import com.batchbeam.common.campaign.Campaign;
import com.batchbeam.common.campaign.CampaignRepository;
import com.batchbeam.common.campaign.CampaignStatus;
import com.batchbeam.common.campaign.recipient.CampaignRecipient;
import com.batchbeam.common.campaign.recipient.CampaignRecipientRepository;
import com.batchbeam.common.campaign.recipient.RecipientStatus;
import com.batchbeam.common.emailprovider.EmailProvider;
import com.batchbeam.common.emailprovider.EmailProviderRepository;
import com.batchbeam.common.outbox.OutboxEntry;
import com.batchbeam.common.outbox.OutboxEntryRepository;
import com.batchbeam.common.outbox.OutboxStatus;
import com.batchbeam.worker.common.SecurityUtil;
import com.batchbeam.worker.resend.ResendClient;
import com.batchbeam.worker.support.CampaignTestFixtures;
import com.resend.services.batch.model.BatchEmail;
import com.resend.services.batch.model.CreateBatchEmailsResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest
@Import(TestContainersConfiguration.class)
class FanOutWorkerIntegrationTest extends IntegrationTest {

    @Autowired
    private FanOutWorker fanOutWorker;

    @Autowired
    private OutboxEntryRepository outboxEntryRepository;

    @Autowired
    private CampaignRecipientRepository campaignRecipientRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private EmailProviderRepository emailProviderRepository;

    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private ConnectionRepository connectionRepository;

    @MockitoSpyBean
    private ResendClient resendClient;

    private UUID accountId;
    private Campaign campaign;
    private CampaignRecipient recipient;
    private OutboxEntry outboxEntry;

    @Value("${app.encryption.key}")
    private String encryptionKey;

    @BeforeEach
    void setUp() {
        Account account = accountRepository.save(CampaignTestFixtures.account().build());
        accountId = account.getId();

        Connection connection = connectionRepository.save(
                CampaignTestFixtures.connection(accountId)
                        .encryptedCreds(SecurityUtil.encrypt("testpassword", CampaignTestFixtures.TEST_ENCRYPTION_KEY))
                        .build());
        UUID connectionId = connection.getId();

        emailProviderRepository.save(EmailProvider.builder()
                .accountId(accountId)
                .type("resend")
                .encryptedApiKey(SecurityUtil.encrypt("re_testkey123", encryptionKey))
                .fromAddress("hello@example.com")
                .build());

        campaign = campaignRepository.save(Campaign.builder()
                .accountId(accountId)
                .connectionId(connectionId)
                .name("Test Campaign")
                .subject("Hello")
                .bodyHtml("<p>Hi</p>")
                .filterRootLogic("AND")
                .status(CampaignStatus.SENDING)
                .build());

        recipient = campaignRecipientRepository.save(CampaignRecipient.builder()
                .campaignId(campaign.getId())
                .externalUserId("user-id-1")
                .email("user@example.com")
                .status(RecipientStatus.QUEUED)
                .idempotencyKey(campaign.getId() + ":user-id-1")
                .build());

        outboxEntry = outboxEntryRepository.save(OutboxEntry.builder()
                .campaignRecipientId(recipient.getId())
                .status(OutboxStatus.PENDING)
                .attempts(0)
                .nextAttemptAt(OffsetDateTime.now(ZoneId.systemDefault()))
                .build());
    }

    @AfterEach
    void tearDown() {
        outboxEntryRepository.deleteAll();
        campaignRecipientRepository.deleteAll();
        campaignRepository.deleteAll();
        emailProviderRepository.deleteAll();
        connectionRepository.deleteAll();
        accountRepository.deleteAll();
    }

    @Test
    void shouldProcessAllPendingOutboxRowsOnPoll() {
        // Given
        doReturn(batchSuccess("msg-123")).when(resendClient).sendEmailBatch(anyString(), any());

        // When
        fanOutWorker.poll();

        // Then
        OutboxEntry processed = outboxEntryRepository.findById(outboxEntry.getId()).orElseThrow();
        CampaignRecipient processedRecipient = campaignRecipientRepository.findById(recipient.getId()).orElseThrow();

        assertThat(processed.getStatus()).isEqualTo(OutboxStatus.DONE);
        assertThat(processedRecipient.getStatus()).isEqualTo(RecipientStatus.SENT);
        assertThat(processedRecipient.getResendMessageId()).isEqualTo("msg-123");
    }

    @Test
    void shouldNotSendDuplicateEmailsWhenPolledConcurrently() throws Exception {
        doReturn(batchSuccess("msg-123")).when(resendClient).sendEmailBatch(anyString(), any());
        try (ExecutorService executorService = Executors.newFixedThreadPool(2)) {
            CountDownLatch latch = new CountDownLatch(1);

            Future<?> task1 = executorService.submit(() -> {
                try {
                    latch.await();
                    fanOutWorker.poll();
                } catch (InterruptedException _) {
                    Thread.currentThread().interrupt();
                }
            });

            Future<?> task2 = executorService.submit(() -> {
                try {
                    latch.await();
                    fanOutWorker.poll();
                } catch (InterruptedException _) {
                    Thread.currentThread().interrupt();
                }
            });

            latch.countDown();
            task1.get();
            task2.get();
        }

        verify(resendClient, times(1)).sendEmailBatch(anyString(), any());
    }

    @Test
    void shouldNotProcessOutboxEntriesForFutureScheduledCampaign() {
        // Given
        campaign.setScheduledAt(OffsetDateTime.now(ZoneId.systemDefault()).plusHours(1));
        campaignRepository.save(campaign);

        // When
        fanOutWorker.poll();

        // Then
        OutboxEntry entry = outboxEntryRepository.findById(outboxEntry.getId()).orElseThrow();
        assertThat(entry.getStatus()).isEqualTo(OutboxStatus.PENDING);
        verifyNoInteractions(resendClient);
    }

    @ParameterizedTest
    @EnumSource(value = CampaignStatus.class, names = {"RESOLVING", "FAILED"})
    void shouldNotSendOutboxEntriesOfACampaignThatIsNotSending(CampaignStatus status) {
        // Given: rows queued while resolving, or left behind when resolution failed on the plan limit
        campaign.setStatus(status);
        campaignRepository.save(campaign);

        // When
        fanOutWorker.poll();

        // Then
        OutboxEntry entry = outboxEntryRepository.findById(outboxEntry.getId()).orElseThrow();
        assertThat(entry.getStatus()).isEqualTo(OutboxStatus.PENDING);
        verifyNoInteractions(resendClient);
    }

    @Test
    void shouldUpdateCampaignStatusToSentAfterAllRowsProcessed() {
        // Given
        doReturn(batchSuccess("msg-123")).when(resendClient).sendEmailBatch(anyString(), any());

        // When
        fanOutWorker.poll();

        // Then
        Campaign processed = campaignRepository.findById(campaign.getId()).orElseThrow();
        assertThat(processed.getStatus()).isEqualTo(CampaignStatus.SENT);
    }

    private static CreateBatchEmailsResponse batchSuccess(String messageId) {
        return new CreateBatchEmailsResponse(List.of(new BatchEmail(messageId)), List.of());
    }
}
