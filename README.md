# NAV Ingestion Service

A Spring Boot application that processes NAV (Net Asset Value) data from SQS messages and stores them in PostgreSQL database using the Outbox pattern.

## Features

- 📥 **SQS Message Processing**: Listens to SQS queue for NAV file notifications
- 🗄️ **Dual Storage**: Saves data to both SafeStore and Outbox tables
- 🔄 **Outbox Pattern**: Ensures reliable message processing
- 🏦 **PostgreSQL**: Uses PostgreSQL database for persistence
- ☁️ **AWS Integration**: Works with S3 and SQS services

## Architecture

```
SQS Queue → NAV_Ingestion → PostgreSQL
                ↓
        [SafeStore] + [Outbox]
```

## Database Schema

### SafeStore Table
- `id` (BIGINT) - Primary key
- `s3_key` (VARCHAR) - S3 object key
- `data` (TEXT) - JSON payload with metadata
- `created_at` (TIMESTAMP) - Creation timestamp

### Outbox Table
- `id` (UUID) - Primary key
- `status` (VARCHAR) - Processing status (PENDING, PROCESSED, etc.)
- `payload` (TEXT) - JSON payload with metadata
- `nav_id` (UUID) - Navigation ID

## Configuration

### Database (application.properties)
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/nav_ingestion
spring.datasource.username=postgres
spring.datasource.password=your_password
```

### AWS Configuration
```properties
aws.region=us-east-2
aws.sqs.queue-url=https://sqs.us-east-2.amazonaws.com/account/queue-name
aws.s3.bucket-name=your-bucket-name
```

## Prerequisites

- Java 21+
- PostgreSQL 12+
- AWS CLI configured with credentials
- Maven 3.6+

## Setup

1. **Clone the repository**
   ```bash
   git clone <repository-url>
   cd NAV_Ingestion
   ```

2. **Setup PostgreSQL Database**
   ```sql
   CREATE DATABASE nav_ingestion;
   ```

3. **Configure AWS Credentials**
   ```bash
   aws configure
   ```

4. **Update application.properties**
   - Set database credentials
   - Set AWS SQS queue URL
   - Set S3 bucket name

5. **Run the application**
   ```bash
   mvn spring-boot:run
   ```

## Message Format

The service processes SQS messages in two formats:

### S3 Event Notification
```json
{
  "Records": [{
    "eventTime": "2025-12-10T10:30:00Z",
    "s3": {
      "object": {
        "key": "outbox/nav-data-20251210-103000.json",
        "size": 1024
      }
    }
  }]
}
```

### Simple Format (from NAV Simulator)
```json
{
  "fileName": "nav-data-20251210-103000.json",
  "timestamp": "20251210-103000"
}
```

## Payload Structure

The service creates metadata payload:
```json
{
  "s3Key": "outbox/nav-data-20251210-103000.json",
  "bucketName": "fund-sim-outbox-palanikalyan-2025",
  "fileSize": 1024,
  "eventTime": "20251210-103000",
  "region": "us-east-2"
}
```

## API Endpoints

- **Health Check**: `GET /actuator/health`
- **Database**: Accessible via JPA repositories

## Monitoring

- SQS polling runs every 5 seconds
- Logs are available at DEBUG level
- Database transactions ensure atomicity

## Troubleshooting

1. **SQS Connection Issues**: Check AWS credentials and region
2. **Database Errors**: Verify PostgreSQL connection and schema
3. **Message Processing**: Check SQS message format

## Development

```bash
# Run tests
mvn test

# Build JAR
mvn clean package

# Run with profile
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```