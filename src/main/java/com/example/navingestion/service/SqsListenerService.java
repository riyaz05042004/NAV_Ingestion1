package com.example.navingestion.service;

import com.example.navingestion.entity.Outbox;
import com.example.navingestion.entity.SafeStore;
import com.example.navingestion.repository.OutboxRepository;
import com.example.navingestion.repository.SafeStoreRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import java.time.LocalDateTime;

@Service
public class SqsListenerService {
    private static final Logger logger = LoggerFactory.getLogger(SqsListenerService.class);
    
    @Autowired
    private SqsClient sqsClient;
    
    @Autowired
    private S3Client s3Client;
        
    @Autowired
    private OutboxRepository outboxRepository;
    
    @Autowired
    private SafeStoreRepository safeStoreRepository;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    @Value("${aws.sqs.queue-url}")
    private String queueUrl;
    
    @Value("${aws.s3.bucket-name}")
    private String bucketName;
    
    @Scheduled(fixedDelay = 5000)
    public void pollMessages() {
        try {
            ReceiveMessageRequest request = ReceiveMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .maxNumberOfMessages(10)
                    .waitTimeSeconds(20)
                    .build();
            
            sqsClient.receiveMessage(request).messages().forEach(this::processMessage);
        } catch (Exception e) {
            logger.error("Error polling SQS messages", e);
        }
    }
    
    @Transactional
    private void processMessage(Message message) {
        try {
            logger.info("Processing SQS message: {}", message.body());
            JsonNode messageBody = objectMapper.readTree(message.body());
            
            if (messageBody.has("Event") && messageBody.get("Event").asText().equals("s3:TestEvent")) {
                logger.info("Received S3 test event, ignoring");
                deleteMessage(message);
                return;
            }
            
            String s3Key;
            long fileSize = 0;
            String eventTime;
            
            if (messageBody.has("Records")) {
                // S3 event notification format
                JsonNode s3Record = messageBody.get("Records").get(0).get("s3");
                s3Key = s3Record.get("object").get("key").asText();
                fileSize = s3Record.get("object").get("size").asLong();
                eventTime = messageBody.get("Records").get(0).get("eventTime").asText();
            } else if (messageBody.has("fileName")) {
                // Simple format from NavParse-MS: {"fileName":"...", "timestamp":"..."}
                String fileName = messageBody.get("fileName").asText();
                s3Key = "outbox/" + fileName;
                fileSize = messageBody.has("fileSize") ? messageBody.get("fileSize").asLong() : getS3FileSize(s3Key);
                eventTime = messageBody.get("timestamp").asText();
                logger.info("Processing simple message format for file: {}", fileName);
            } else {
                logger.warn("Message does not contain Records or fileName field, skipping. Message body: {}", message.body());
                deleteMessage(message);
                return;
            }
            
            // Check if file already processed
            if (safeStoreRepository.existsByS3Key(s3Key)) {
                logger.info("File {} already processed, skipping duplicate message", s3Key);
                deleteMessage(message);
                return;
            }
            
            String payload = createMetadata(s3Key, fileSize, eventTime);
            
            // Save to SafeStore
            SafeStore safeStore = new SafeStore();
            safeStore.setS3Key(s3Key);
            safeStore.setData(payload);
            safeStore.setCreatedAt(LocalDateTime.now());
            safeStoreRepository.save(safeStore);
            
            // Save to Outbox (without s3Key and createdAt)
            Outbox outbox = new Outbox();
            outbox.setStatus("PENDING");
            outbox.setPayload(payload);
            outboxRepository.save(outbox);
            
            deleteMessage(message);
            logger.info("Processed message for S3 key: {}", s3Key);
        } catch (Exception e) {
            logger.error("Error processing message: {}", message.body(), e);
        }
    }
    
    private String createMetadata(String s3Key, long fileSize, String eventTime) {
        try {
            return objectMapper.writeValueAsString(new java.util.HashMap<String, Object>() {{
                put("s3Key", s3Key);
                put("bucketName", bucketName);
                put("fileSize", fileSize);
                put("eventTime", eventTime);
                put("region", "us-east-2");
            }});
        } catch (Exception e) {
            logger.error("Error creating metadata", e);
            return "{}";
        }
    }
    
    private long getS3FileSize(String s3Key) {
        try {
            HeadObjectRequest headObjectRequest = HeadObjectRequest.builder()
                    .bucket(bucketName)
                    .key(s3Key)
                    .build();
            
            HeadObjectResponse headObjectResponse = s3Client.headObject(headObjectRequest);
            return headObjectResponse.contentLength();
        } catch (Exception e) {
            logger.error("Error getting file size from S3 for key: {}", s3Key, e);
            return 0;
        }
    }
    
    private void deleteMessage(Message message) {
        DeleteMessageRequest deleteRequest = DeleteMessageRequest.builder()
                .queueUrl(queueUrl)
                .receiptHandle(message.receiptHandle())
                .build();
        
        sqsClient.deleteMessage(deleteRequest);
    }
}