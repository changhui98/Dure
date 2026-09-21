package com.allme.back.provider.domain.entity;

import com.allme.back.provider.domain.ProviderApplicationAttachmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 업체 신청 첨부 — 사업자등록증 사본(LICENSE)과 업체 사진(PHOTO)을 한 테이블에 둔다.
 * 신청서·파일 모두 JPA 연관 없이 id로만 참조한다(service_request_attachments와 같은 관례).
 * type은 enum을 도메인 API로만 쓰고 컬럼은 문자열로 둔다 — @Enumerated면 Hibernate가 CHECK 제약을
 * 만들고, ddl-auto: update가 이를 갱신하지 못해 종류 추가 시 INSERT가 깨진다(FilePurpose와 같은 사고).
 */
@Entity
@Table(
    name = "provider_application_attachments",
    indexes = {
        @Index(name = "idx_provider_application_attachments_application_id", columnList = "application_id"),
        @Index(name = "idx_provider_application_attachments_file_id", columnList = "file_id")
    }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProviderApplicationAttachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    /** upload_files.id */
    @Column(name = "file_id", nullable = false)
    private Long fileId;

    @Getter(AccessLevel.NONE)
    @Column(nullable = false, length = 20)
    private String type;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    private ProviderApplicationAttachment(
        Long applicationId, Long fileId, ProviderApplicationAttachmentType type, int sortOrder
    ) {
        this.applicationId = applicationId;
        this.fileId = fileId;
        this.type = type.name();
        this.sortOrder = sortOrder;
    }

    public static ProviderApplicationAttachment create(
        Long applicationId, Long fileId, ProviderApplicationAttachmentType type, int sortOrder
    ) {
        return new ProviderApplicationAttachment(applicationId, fileId, type, sortOrder);
    }

    public ProviderApplicationAttachmentType getType() {
        return ProviderApplicationAttachmentType.valueOf(type);
    }

}
