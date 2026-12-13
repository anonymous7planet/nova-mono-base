-- Access Token 즉시 무효화용 토큰 버전 (비밀번호 변경·탈퇴·권한/상태 변경 시 1 증가)
ALTER TABLE member ADD COLUMN token_version INT NOT NULL DEFAULT 0;
