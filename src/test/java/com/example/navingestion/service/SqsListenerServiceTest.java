package com.example.navingestion.service;

import com.example.navingestion.entity.Outbox;
import com.example.navingestion.entity.SafeStore;
import com.example.navingestion.repository.OutboxRepository;
import com.example.navingestion.repository.SafeStoreRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;
import software.amazon.awssdk.services.s3.S3Client;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SqsListenerServiceTest {

    @Mock
    private SqsClient sqsClient;
    
    @Mock
    private S3Client s3Client;
    
    @Mock
    private OutboxRepository outboxRepository;
    
    @Mock
    private SafeStoreRepository safeStoreRepository;
    
    @Mock
    private ObjectMapper objectMapper;
    
    @InjectMocks
    private SqsListenerService sqsListenerService;

    @BeforeEach
    void setUp() {
        // Set required fields using reflection
        setField(sqsListenerService, "queueUrl", "test-queue-url");
        setField(sqsListenerService, "bucketName", "test-bucket");
    }

    @Test
    void testPollMessages_Success() {
        // Given
        ReceiveMessageResponse response = ReceiveMessageResponse.builder()
                .messages(Collections.emptyList())
                .build();
        
        when(sqsClient.receiveMessage(any(ReceiveMessageRequest.class)))
                .thenReturn(response);

        // When
        sqsListenerService.pollMessages();

        // Then
        verify(sqsClient).receiveMessage(any(ReceiveMessageRequest.class));
    }

    @Test
    void testProcessMessage_TestEvent() throws Exception {
        // Given
        String testEventBody = "{\"Event\":\"s3:TestEvent\"}";
        Message message = Message.builder()
                .body(testEventBody)
                .receiptHandle("test-receipt")
                .build();

        ReceiveMessageResponse response = ReceiveMessageResponse.builder()
                .messages(Collections.singletonList(message))
                .build();
        
        when(sqsClient.receiveMessage(any(ReceiveMessageRequest.class)))
                .thenReturn(response);
        when(objectMapper.readTree(testEventBody))
                .thenReturn(new ObjectMapper().readTree(testEventBody));

        // When
        sqsListenerService.pollMessages();

        // Then
        verify(sqsClient).deleteMessage(any(DeleteMessageRequest.class));
    }

    @Test
    void testProcessMessage_DuplicateFile() throws Exception {
        // Given
        String s3EventBody = "{\"Records\":[{\"s3\":{\"object\":{\"key\":\"test.txt\",\"size\":100}},\"eventTime\":\"2023-01-01T00:00:00Z\"}]}";
        Message message = Message.builder()
                .body(s3EventBody)
                .receiptHandle("test-receipt")
                .build();

        when(objectMapper.readTree(s3EventBody))
                .thenReturn(new ObjectMapper().readTree(s3EventBody));
        when(safeStoreRepository.existsByS3Key("test.txt"))
                .thenReturn(true);

        ReceiveMessageResponse response = ReceiveMessageResponse.builder()
                .messages(Collections.singletonList(message))
                .build();
        
        when(sqsClient.receiveMessage(any(ReceiveMessageRequest.class)))
                .thenReturn(response);

        // When
        sqsListenerService.pollMessages();

        // Then
        verify(safeStoreRepository, never()).save(any(SafeStore.class));
        verify(outboxRepository, never()).save(any(Outbox.class));
        verify(sqsClient).deleteMessage(any(DeleteMessageRequest.class));
    }

    private void setField(Object target, String fieldName, Object value) {
        try {
            var field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}