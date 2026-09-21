package com.allme.back.provider.infrastructure.repository;

import com.allme.back.provider.domain.entity.ProviderApplicationAttachment;
import com.allme.back.provider.domain.repository.ProviderApplicationAttachmentRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ProviderApplicationAttachmentRepositoryImpl implements ProviderApplicationAttachmentRepository {

    private final ProviderApplicationAttachmentJpaRepository jpaRepository;

    @Override
    public List<ProviderApplicationAttachment> saveAll(List<ProviderApplicationAttachment> attachments) {
        return jpaRepository.saveAll(attachments);
    }

    @Override
    public List<ProviderApplicationAttachment> findAllByApplicationId(Long applicationId) {
        return jpaRepository.findAllByApplicationIdOrderBySortOrderAsc(applicationId);
    }

    @Override
    public Optional<ProviderApplicationAttachment> findByFileId(Long fileId) {
        return jpaRepository.findTopByFileIdOrderByIdDesc(fileId);
    }

}
