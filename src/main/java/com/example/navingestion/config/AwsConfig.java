package com.example.navingestion.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sqs.SqsClient;

@Configuration
public class AwsConfig {
    
    @Value("${aws.region}")
    private String region;
    
    @Bean
    public SqsClient sqsClient() {
        // Uses default credential provider chain (AWS CLI credentials)
        return SqsClient.builder()
                .region(Region.of(region))
                .build();
    }
    
    @Bean
    public S3Client s3Client() {
        // Uses default credential provider chain (AWS CLI credentials)
        return S3Client.builder()
                .region(Region.of(region))
                .build();
    }
    
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}