-- 회원: 외부 ID(UUID), 인증 정보(비밀번호, 권한), 등록자·수정자
-- (내부 PK id 는 그대로 두고 조인·외래키에만 사용, API 에는 uuid 만 노출)
ALTER TABLE member ADD COLUMN uuid CHAR(36) NOT NULL;
ALTER TABLE member ADD COLUMN password VARCHAR(255) NOT NULL DEFAULT '';
ALTER TABLE member ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';
ALTER TABLE member ADD COLUMN created_by VARCHAR(36);
ALTER TABLE member ADD COLUMN updated_by VARCHAR(36);
ALTER TABLE member ADD CONSTRAINT uk_member_uuid UNIQUE (uuid);

-- Refresh Token (원문 대신 SHA-256 해시만 저장)
CREATE TABLE refresh_token
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    member_id  BIGINT      NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

CREATE INDEX idx_refresh_token_member ON refresh_token (member_id);
