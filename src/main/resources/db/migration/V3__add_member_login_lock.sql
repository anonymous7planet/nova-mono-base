-- 로그인 실패 횟수 제한: 연속 실패 횟수와 잠금 해제 시각
ALTER TABLE member ADD COLUMN login_fail_count INT NOT NULL DEFAULT 0;
ALTER TABLE member ADD COLUMN locked_until DATETIME(6);
