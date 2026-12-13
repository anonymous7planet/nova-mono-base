package com.nova.base.global.mail;

/**
 * 보낼 메일 (일반 텍스트).
 *
 * @param to      받는 사람
 * @param subject 제목
 * @param text    본문
 */
public record EmailMessage(String to, String subject, String text) {

    /** 본문에 링크·토큰이 들어갈 수 있으므로 로그에 찍히지 않게 */
    @Override
    public String toString() {
        return "EmailMessage[to=" + to + ", subject=" + subject + ", text=****]";
    }
}
