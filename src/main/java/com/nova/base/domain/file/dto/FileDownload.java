package com.nova.base.domain.file.dto;

import org.springframework.core.io.Resource;

/** 내려받을 파일 (내용 + 응답 헤더에 쓸 정보) */
public record FileDownload(Resource resource, String originalName, String contentType, long size) {}
