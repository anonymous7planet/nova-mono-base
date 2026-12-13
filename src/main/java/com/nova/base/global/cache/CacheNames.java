package com.nova.base.global.cache;

/** 캐시 이름 모음. 새 캐시는 여기에 상수를 추가하고 app.cache.specs 에 설정을 넣는다. */
public final class CacheNames {

    /** 파일 정보 (uuid → FileResponse). 업로드 후 바뀌지 않으므로 캐시하기 좋다 */
    public static final String FILE_INFO = "fileInfo";

    private CacheNames() {}
}
