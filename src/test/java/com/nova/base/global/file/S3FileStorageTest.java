package com.nova.base.global.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Iterable;

/** S3 저장소 단위 테스트 (S3Client 는 가짜) */
class S3FileStorageTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T03:00:00Z"), ZoneOffset.UTC);

    private final S3Client s3 = mock(S3Client.class);
    private final S3FileStorage storage =
            new S3FileStorage(s3, new S3StorageProperties("nova-bucket", null, null, null, "uploads"), CLOCK);

    @Test
    @DisplayName("저장: 키는 prefix + 날짜 폴더 + 이름, 반환 경로는 prefix 를 뺀 값")
    void store() {
        String path = storage.store(new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)), "abc.txt");

        assertThat(path).isEqualTo("2026/12/12/abc.txt");
        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3).putObject(request.capture(), body.capture());
        assertThat(request.getValue().bucket()).isEqualTo("nova-bucket");
        assertThat(request.getValue().key()).isEqualTo("uploads/2026/12/12/abc.txt");
        assertThat(body.getValue().optionalContentLength()).contains(5L);
    }

    @Test
    @DisplayName("저장: 이름에 경로 문자가 있으면 거부하고 S3 를 부르지 않는다")
    void storeRejectsPath() {
        assertThatThrownBy(() -> storage.store(new ByteArrayInputStream(new byte[0]), "../evil.txt"))
                .isInstanceOf(FileStorageException.class);
        verify(s3, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    @DisplayName("저장: S3 오류는 FileStorageException 으로 바꾼다")
    void storeError() {
        given(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .willThrow(S3Exception.builder().message("boom").build());

        assertThatThrownBy(() -> storage.store(new ByteArrayInputStream(new byte[] {1}), "a.txt"))
                .isInstanceOf(FileStorageException.class);
    }

    @Test
    @DisplayName("읽기: 없는 키면 FileStorageException")
    void loadMissing() {
        given(s3.getObject(any(GetObjectRequest.class)))
                .willThrow(NoSuchKeyException.builder().message("no").build());

        assertThatThrownBy(() -> storage.load("2026/12/12/none.txt"))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining("없습니다");
    }

    @Test
    @DisplayName("읽기·지우기: 상위 폴더(..)·절대 경로는 거부")
    void rejectsTraversal() {
        assertThatThrownBy(() -> storage.load("../../other-service/secret.txt"))
                .isInstanceOf(FileStorageException.class);
        assertThatThrownBy(() -> storage.delete("/etc/passwd")).isInstanceOf(FileStorageException.class);
        verify(s3, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    @DisplayName("지우기: prefix 붙은 키로 삭제")
    void delete() {
        storage.delete("2026/12/12/abc.txt");

        ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(request.capture());
        assertThat(request.getValue().key()).isEqualTo("uploads/2026/12/12/abc.txt");
    }

    @Test
    @DisplayName("목록: prefix 안의 파일만, 경로는 prefix 를 뺀 값, 폴더 표시 객체는 제외")
    void listAll() {
        Instant modified = Instant.parse("2026-12-01T00:00:00Z");
        given(s3.listObjectsV2Paginator(any(ListObjectsV2Request.class)))
                .willAnswer(inv -> new ListObjectsV2Iterable(s3, inv.getArgument(0)));
        given(s3.listObjectsV2(any(ListObjectsV2Request.class)))
                .willReturn(ListObjectsV2Response.builder()
                        .contents(
                                S3Object.builder()
                                        .key("uploads/2026/12/01/a.txt")
                                        .lastModified(modified)
                                        .build(),
                                S3Object.builder().key("uploads/2026/12/01/").build())
                        .isTruncated(false)
                        .build());

        try (Stream<FileStorage.StoredFile> files = storage.listAll()) {
            assertThat(files.toList()).containsExactly(new FileStorage.StoredFile("2026/12/01/a.txt", modified));
        }

        ArgumentCaptor<ListObjectsV2Request> request = ArgumentCaptor.forClass(ListObjectsV2Request.class);
        verify(s3).listObjectsV2(request.capture());
        assertThat(request.getValue().prefix()).isEqualTo("uploads/");
    }

    @Test
    @DisplayName("설정: 기본 리전·prefix 정리 (앞 / 제거, 끝 / 추가)")
    void properties() {
        S3StorageProperties defaults = new S3StorageProperties("b", null, " ", null, null);
        assertThat(defaults.region()).isEqualTo("ap-northeast-2");
        assertThat(defaults.endpoint()).isNull();
        assertThat(defaults.pathStyleAccess()).isFalse();
        assertThat(defaults.prefix()).isEmpty();

        assertThat(List.of("/files", "files/", "files").stream()
                        .map(p -> new S3StorageProperties("b", null, null, true, p).prefix())
                        .distinct()
                        .toList())
                .containsExactly("files/");
    }
}
