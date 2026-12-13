package com.nova.base.global.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * 실제 S3 API 로 저장·읽기·목록·삭제 확인. S3 호환 가짜 서버(Adobe S3Mock)를 Docker 로 띄운다.
 * Docker 가 없으면 건너뛴다 (CI 에서는 실행).
 */
@Testcontainers(disabledWithoutDocker = true)
class S3FileStorageIntegrationTest {

    private static final String BUCKET = "nova-test";

    @Container
    static final GenericContainer<?> S3_MOCK =
            new GenericContainer<>("adobe/s3mock:5.2.3").withExposedPorts(9090).waitingFor(Wait.forListeningPort());

    private static S3Client s3Client;
    private static S3FileStorage storage;

    @BeforeAll
    static void setUp() {
        s3Client = S3Client.builder()
                .endpointOverride(URI.create("http://" + S3_MOCK.getHost() + ":" + S3_MOCK.getMappedPort(9090)))
                .region(Region.AP_NORTHEAST_2)
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
                .build();
        s3Client.createBucket(r -> r.bucket(BUCKET));
        storage = new S3FileStorage(
                s3Client, new S3StorageProperties(BUCKET, null, null, true, "uploads/"), Clock.systemUTC());
    }

    @Test
    @DisplayName("저장 → 읽기 → 목록 → 삭제 → 다시 읽으면 FileStorageException")
    void roundTrip() throws Exception {
        String path = storage.store(new ByteArrayInputStream("안녕 S3".getBytes(StandardCharsets.UTF_8)), "hello.txt");

        try (InputStream in = storage.load(path).getInputStream()) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("안녕 S3");
        }
        try (Stream<FileStorage.StoredFile> files = storage.listAll()) {
            assertThat(files.map(FileStorage.StoredFile::path)).contains(path);
        }
        assertThat(s3Client.headObject(r -> r.bucket(BUCKET).key("uploads/" + path))
                        .contentLength())
                .isEqualTo("안녕 S3".getBytes(StandardCharsets.UTF_8).length);

        storage.delete(path);
        storage.delete(path); // 두 번 지워도 오류 없음

        assertThatThrownBy(() -> storage.load(path)).isInstanceOf(FileStorageException.class);
    }
}
