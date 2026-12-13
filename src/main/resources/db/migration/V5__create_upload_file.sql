-- 업로드 파일 정보 (실제 파일은 저장소(로컬 디스크 등)에, 여기에는 정보만)
CREATE TABLE upload_file
(
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    uuid          CHAR(36)     NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    stored_path   VARCHAR(500) NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    size          BIGINT       NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    created_by    VARCHAR(36),
    updated_by    VARCHAR(36),
    PRIMARY KEY (id),
    CONSTRAINT uk_upload_file_uuid UNIQUE (uuid)
);
