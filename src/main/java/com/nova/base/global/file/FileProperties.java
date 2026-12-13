package com.nova.base.global.file;

import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 파일 업로드 설정 (app.file).
 *
 * @param storagePath       로컬 저장 폴더 (기본 ./uploads)
 * @param allowedExtensions 업로드를 허용할 확장자 (소문자, 점 없이)
 */
@ConfigurationProperties(prefix = "app.file")
public record FileProperties(String storagePath, List<String> allowedExtensions) {

    public FileProperties {
        if (storagePath == null || storagePath.isBlank()) {
            storagePath = "./uploads";
        }
        allowedExtensions = allowedExtensions == null
                ? List.of()
                : allowedExtensions.stream()
                        .map(ext -> ext.toLowerCase(Locale.ROOT))
                        .toList();
    }

    public boolean isAllowed(String extension) {
        return extension != null && allowedExtensions.contains(extension.toLowerCase(Locale.ROOT));
    }
}
