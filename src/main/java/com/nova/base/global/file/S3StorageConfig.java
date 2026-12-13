package com.nova.base.global.file;

import java.net.URI;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

/** app.file.storage-type=s3 일 때 S3 저장소를 쓴다. 접근 키는 AWS 기본 방식(환경변수·IAM 역할)으로 읽는다. */
@Configuration
@ConditionalOnProperty(prefix = "app.file", name = "storage-type", havingValue = "s3")
public class S3StorageConfig {

    @Bean(destroyMethod = "close")
    public S3Client s3Client(S3StorageProperties properties) {
        if (!StringUtils.hasText(properties.bucket())) {
            throw new IllegalStateException("app.file.storage-type=s3 이면 app.file.s3.bucket 을 설정해야 합니다.");
        }
        S3ClientBuilder builder =
                S3Client.builder().region(Region.of(properties.region())).forcePathStyle(properties.pathStyleAccess());
        if (properties.endpoint() != null) {
            builder.endpointOverride(URI.create(properties.endpoint()));
        }
        return builder.build();
    }

    @Bean
    public FileStorage s3FileStorage(S3Client s3Client, S3StorageProperties properties, Clock clock) {
        return new S3FileStorage(s3Client, properties, clock);
    }
}
