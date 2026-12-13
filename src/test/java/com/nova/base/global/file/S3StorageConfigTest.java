package com.nova.base.global.file;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

/** app.file.storage-type 에 따라 저장소가 바뀌는지 */
class S3StorageConfigTest {

    @TempDir
    static java.nio.file.Path storage;

    @Configuration
    @EnableConfigurationProperties({FileProperties.class, S3StorageProperties.class})
    static class Props {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(Props.class, LocalFileStorage.class, S3StorageConfig.class)
            .withBean(Clock.class, Clock::systemUTC)
            .withPropertyValues("app.file.storage-path=" + storage, "aws.region=ap-northeast-2");

    @Test
    @DisplayName("기본값은 로컬 저장소, S3 빈은 없다")
    void localByDefault() {
        runner.run(ctx -> {
            assertThat(ctx.getBeansOfType(FileStorage.class).values())
                    .singleElement()
                    .isInstanceOf(LocalFileStorage.class);
            assertThat(ctx.getBeansOfType(S3Client.class)).isEmpty();
        });
    }

    @Test
    @DisplayName("storage-type=s3 면 S3 저장소 하나만 쓴다")
    void s3() {
        runner.withPropertyValues(
                        "app.file.storage-type=s3",
                        "app.file.s3.bucket=nova",
                        "app.file.s3.endpoint=http://localhost:9090",
                        "app.file.s3.path-style-access=true")
                .withSystemProperties("aws.accessKeyId=test", "aws.secretAccessKey=test")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    List<FileStorage> storages =
                            List.copyOf(ctx.getBeansOfType(FileStorage.class).values());
                    assertThat(storages).singleElement().isInstanceOf(S3FileStorage.class);
                });
    }

    @Test
    @DisplayName("storage-type=s3 인데 버킷이 없으면 시작 실패")
    void s3WithoutBucket() {
        runner.withPropertyValues("app.file.storage-type=s3")
                .run(ctx -> assertThat(ctx)
                        .hasFailed()
                        .getFailure()
                        .rootCause()
                        .hasMessageContaining("app.file.s3.bucket"));
    }
}
