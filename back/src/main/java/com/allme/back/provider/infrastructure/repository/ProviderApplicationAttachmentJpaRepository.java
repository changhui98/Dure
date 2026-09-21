package com.allme.back.provider.infrastructure.repository;

import com.allme.back.provider.domain.entity.ProviderApplicationAttachment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderApplicationAttachmentJpaRepository
    extends JpaRepository<ProviderApplicationAttachment, Long> {

    List<ProviderApplicationAttachment> findAllByApplicationIdOrderBySortOrderAsc(Long applicationId);

    Optional<ProviderApplicationAttachment> findTopByFileIdOrderByIdDesc(Long fileId);

}
