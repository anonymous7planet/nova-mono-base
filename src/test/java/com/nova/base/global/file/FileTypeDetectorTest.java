package com.nova.base.global.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FileTypeDetectorTest {

    private static final String PNG = "89504E470D0A1A0A0000000D49484452";
    private static final String EXE = "4D5A90000300000004000000FFFF0000";
    private static final String ZIP = "504B03041400000008000000000000000000";
    private static final String OLE = "D0CF11E0A1B11AE10000000000000000"; // hwp, 옛 Office 문서

    private final FileTypeDetector detector = new FileTypeDetector();

    private String verify(String hex, String name) throws Exception {
        return detector.verify(new ByteArrayInputStream(HexFormat.of().parseHex(hex)), name);
    }

    @ParameterizedTest(name = "{1} → {2}")
    @CsvSource({
        PNG + ", photo.png, image/png",
        ZIP + ", report.docx, application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        ZIP + ", data.xlsx, application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        ZIP + ", archive.zip, application/zip",
        OLE + ", 문서.hwp, application/octet-stream"
    })
    @DisplayName("내용과 확장자가 맞으면 확장자 기준 Content-Type 을 돌려준다")
    void matches(String hex, String name, String expected) throws Exception {
        assertThat(verify(hex, name)).isEqualTo(expected);
    }

    @Test
    @DisplayName("텍스트·CSV 는 내용이 글자면 통과")
    void text() throws Exception {
        byte[] csv = "이름,나이\n홍길동,30\n".getBytes(StandardCharsets.UTF_8);
        assertThat(detector.verify(new ByteArrayInputStream(csv), "list.csv")).isEqualTo("text/csv");
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource({
        EXE + ", photo.png", // 실행 파일을 이미지로 위장
        EXE + ", memo.txt",
        PNG + ", report.pdf", // 다른 형식
        EXE + ", 문서.hwp" // Tika 가 모르는 확장자여도 실행 파일은 차단
    })
    @DisplayName("내용이 확장자와 다르거나 실행 파일이면 거부")
    void mismatch(String hex, String name) {
        assertThatThrownBy(() -> verify(hex, name)).isInstanceOf(FileTypeDetector.FileTypeMismatchException.class);
    }
}
