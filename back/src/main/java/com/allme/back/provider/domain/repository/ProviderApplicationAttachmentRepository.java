package com.allme.back.provider.domain.repository;

import com.allme.back.provider.domain.entity.ProviderApplicationAttachment;
import java.util.List;
import java.util.Optional;

public interface ProviderApplicationAttachmentRepository {

    List<ProviderApplicationAttachment> saveAll(List<ProviderApplicationAttachment> attachments);

    /** 신청서의 첨부 전체 — sort_order 순(종류 구분은 호출자가 type으로) */
    List<ProviderApplicationAttachment> findAllByApplicationId(Long applicationId);

    /** 파일 id → 첨부 — 보호 서빙에서 파일이 어느 신청서에 속하는지 역추적한다. */
    Optional<ProviderApplicationAttachment> findByFileId(Long fileId);

}
