-- 변경 이력 (Hibernate Envers)
-- 리비전: 트랜잭션 1개 = 1행 (누가, 언제, 어떤 요청에서)
CREATE TABLE audit_revision
(
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    revision_at DATETIME(6) NOT NULL,
    actor       VARCHAR(36),
    trace_id    VARCHAR(64),
    PRIMARY KEY (id)
);

CREATE INDEX idx_audit_revision_actor ON audit_revision (actor);

-- 회원 이력 (비밀번호·로그인 실패 기록 제외). revtype: 0 생성, 1 수정, 2 삭제
CREATE TABLE member_aud
(
    id            BIGINT   NOT NULL,
    rev           BIGINT   NOT NULL,
    revtype       TINYINT,
    uuid          CHAR(36),
    email         VARCHAR(100),
    name          VARCHAR(50),
    gender        VARCHAR(10),
    status        VARCHAR(20),
    role          VARCHAR(20),
    token_version INT,
    PRIMARY KEY (id, rev),
    CONSTRAINT fk_member_aud_rev FOREIGN KEY (rev) REFERENCES audit_revision (id)
);

CREATE INDEX idx_member_aud_uuid ON member_aud (uuid);

-- 업로드 파일 이력
CREATE TABLE upload_file_aud
(
    id            BIGINT   NOT NULL,
    rev           BIGINT   NOT NULL,
    revtype       TINYINT,
    uuid          CHAR(36),
    original_name VARCHAR(255),
    stored_path   VARCHAR(500),
    content_type  VARCHAR(100),
    size          BIGINT,
    PRIMARY KEY (id, rev),
    CONSTRAINT fk_upload_file_aud_rev FOREIGN KEY (rev) REFERENCES audit_revision (id)
);
