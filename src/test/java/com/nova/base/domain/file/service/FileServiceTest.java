package com.nova.base.domain.file.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.nova.base.domain.file.entity.UploadFile;
import com.nova.base.domain.file.exception.FileErrorCode;
import com.nova.base.domain.file.repository.UploadFileRepository;
import com.nova.base.global.exception.BusinessException;
import com.nova.base.global.file.FileProperties;
import com.nova.base.global.file.FileStorage;
import com.nova.base.global.file.FileTypeDetector;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class FileServiceTest {

    @Mock
    private UploadFileRepository uploadFileRepository;

    @Mock
    private FileStorage fileStorage;

    private FileService fileService;

    @BeforeEach
    void setUp() {
        fileService = new FileService(
                uploadFileRepository,
                fileStorage,
                new FileProperties("./uploads", List.of("txt"), null),
                new FileTypeDetector());
    }

    private static FileErrorCode errorCodeOf(Throwable e) {
        return (FileErrorCode) ((BusinessException) e).getErrorCode();
    }

    @Test
    @DisplayName("파일 이름: 경로는 떼고 이름만 남긴다 (윈도우 경로 포함)")
    void cleanFileName() {
        assertThat(FileService.cleanFileName("보고서.txt")).isEqualTo("보고서.txt");
        assertThat(FileService.cleanFileName("C:\\Users\\me\\보고서.txt")).isEqualTo("보고서.txt");
        assertThat(FileService.cleanFileName("../../etc/passwd.txt")).isEqualTo("passwd.txt");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "..", "dir/", "a\u0000b.txt"})
    @DisplayName("파일 이름: 비었거나 이상한 이름은 F003")
    void invalidFileName(String name) {
        assertThatThrownBy(() -> FileService.cleanFileName(name))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(FileErrorCode.INVALID_FILE_NAME));
    }

    @Test
    @DisplayName("삭제: 다른 사람이 올린 파일은 F006, 파일·정보를 지우지 않음")
    void deleteOthersFile() {
        UploadFile file = file("00000000-0000-0000-0000-000000000001");
        given(uploadFileRepository.findByUuid(file.getUuid())).willReturn(Optional.of(file));

        assertThatThrownBy(() -> fileService.delete(file.getUuid(), UUID.randomUUID(), false))
                .satisfies(e -> assertThat(errorCodeOf(e)).isEqualTo(FileErrorCode.NOT_FILE_OWNER));
        then(uploadFileRepository).should(never()).delete(file);
        then(fileStorage).should(never()).delete(file.getStoredPath());
    }

    @Test
    @DisplayName("삭제: 관리자는 남의 파일도 지울 수 있다 (트랜잭션 밖이면 바로 파일 삭제)")
    void adminDeletes() {
        UploadFile file = file("00000000-0000-0000-0000-000000000001");
        given(uploadFileRepository.findByUuid(file.getUuid())).willReturn(Optional.of(file));

        fileService.delete(file.getUuid(), UUID.randomUUID(), true);

        then(uploadFileRepository).should().delete(file);
        then(fileStorage).should().delete("2026/12/13/x.txt");
    }

    private static UploadFile file(String uploader) {
        UploadFile file = new UploadFile(UUID.randomUUID(), "x.txt", "2026/12/13/x.txt", "text/plain", 1);
        ReflectionTestUtils.setField(file, "createdBy", uploader);
        return file;
    }
}
