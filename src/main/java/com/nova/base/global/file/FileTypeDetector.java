package com.nova.base.global.file;

import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

/**
 * 파일의 실제 형식 판별 (Apache Tika).
 * <p>
 * 파일 앞부분의 고유한 바이트(매직 넘버, 예: PNG 는 89 50 4E 47)를 읽어 형식을 알아낸다.
 * 확장자만 바꾼 파일(예: virus.exe → virus.png)을 막는 데 쓴다.
 */
@Component
public class FileTypeDetector {

    /** Tika 가 확장자를 모를 때도 막아야 하는 형식 (실행 파일·스크립트) */
    private static final Set<String> DANGEROUS_TYPES = Set.of(
            "application/x-msdownload",
            "application/x-dosexec",
            "application/x-executable",
            "application/x-elf",
            "application/x-mach-o-executable",
            "application/x-sh",
            "application/x-bat",
            "application/x-msi");

    private static final String UNKNOWN = "application/octet-stream";

    private final Tika tika = new Tika();

    /**
     * 내용과 확장자가 맞는지 검사하고, 저장할 Content-Type 을 돌려준다.
     *
     * @return 확장자 기준 Content-Type (Tika 가 모르는 확장자면 application/octet-stream)
     * @throws FileTypeMismatchException 내용이 확장자와 다르거나, 실행 파일인 경우
     */
    public String verify(InputStream content, String fileName) throws IOException {
        String byName = tika.detect(fileName);
        String byContent;
        try (content) {
            byContent = tika.detect(content, fileName);
        }

        if (UNKNOWN.equals(byName)) {
            if (DANGEROUS_TYPES.contains(byContent)) {
                throw new FileTypeMismatchException(fileName, byContent);
            }
            return UNKNOWN;
        }
        // Tika 는 내용과 이름이 같은 계열이면 이름 쪽(더 구체적인 형식)을 돌려준다 → 다르면 불일치
        if (!byName.equals(byContent)) {
            throw new FileTypeMismatchException(fileName, byContent);
        }
        return byName;
    }

    /** 내용이 확장자와 맞지 않을 때 */
    public static class FileTypeMismatchException extends RuntimeException {

        public FileTypeMismatchException(String fileName, String detected) {
            super("파일 내용이 확장자와 맞지 않습니다: " + fileName + " (실제 형식: " + detected + ")");
        }
    }
}
