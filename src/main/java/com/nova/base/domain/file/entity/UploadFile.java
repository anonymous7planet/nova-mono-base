package com.nova.base.domain.file.entity;

import com.nova.base.global.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.envers.Audited;
import org.hibernate.type.SqlTypes;

/** 업로드 파일 정보. 업로드한 사람은 createdBy(회원 UUID) 에 자동 기록된다. */
@Getter
@Entity
@Audited // 변경 이력 기록 (upload_file_aud): 누가 올리고 지웠는지
@Table(name = "upload_file")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UploadFile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 36, unique = true, updatable = false)
    private UUID uuid;

    @Column(name = "original_name", nullable = false)
    private String originalName;

    /** 저장소 안의 상대 경로 (외부에 노출하지 않음) */
    @Column(name = "stored_path", nullable = false, length = 500)
    private String storedPath;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false)
    private long size;

    public UploadFile(UUID uuid, String originalName, String storedPath, String contentType, long size) {
        this.uuid = uuid;
        this.originalName = originalName;
        this.storedPath = storedPath;
        this.contentType = contentType;
        this.size = size;
    }

    public boolean isUploadedBy(UUID memberUuid) {
        return memberUuid != null && memberUuid.toString().equals(getCreatedBy());
    }
}
