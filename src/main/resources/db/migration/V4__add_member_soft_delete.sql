-- 회원 Soft Delete: 실제로 지우지 않고 삭제 시각만 기록 (NULL 이면 살아 있는 회원)
ALTER TABLE member ADD COLUMN deleted_at DATETIME(6);
CREATE INDEX idx_member_deleted_at ON member (deleted_at);
