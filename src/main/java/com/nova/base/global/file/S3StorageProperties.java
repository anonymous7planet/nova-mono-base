package com.nova.base.global.file;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * S3 파일 저장소 설정 (app.file.s3, app.file.storage-type=s3 일 때).
 * 접근 키는 설정 파일에 넣지 않는다. AWS 기본 방식(환경변수 AWS_ACCESS_KEY_ID·AWS_SECRET_ACCESS_KEY, IAM 역할 등)으로 읽는다.
 *
 * @param bucket          버킷 이름 (필수)
 * @param region          리전 (기본 ap-northeast-2, 서울)
 * @param endpoint        S3 호환 저장소 주소 (MinIO, S3Mock 등). AWS S3 면 비움
 * @param pathStyleAccess 주소 방식 (S3 호환 저장소는 보통 true)
 * @param prefix          버킷 안의 폴더 (예: "uploads/"). 여러 서비스가 버킷을 같이 쓸 때 구분용
 */
@ConfigurationProperties(prefix = "app.file.s3")
public record S3StorageProperties(
        String bucket, String region, String endpoint, Boolean pathStyleAccess, String prefix) {

    public S3StorageProperties {
        region = region == null || region.isBlank() ? "ap-northeast-2" : region;
        endpoint = endpoint == null || endpoint.isBlank() ? null : endpoint;
        pathStyleAccess = pathStyleAccess != null && pathStyleAccess;
        prefix = normalizePrefix(prefix);
    }

    private static String normalizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "";
        }
        String trimmed = prefix.strip().replaceAll("^/+", "");
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }
}
