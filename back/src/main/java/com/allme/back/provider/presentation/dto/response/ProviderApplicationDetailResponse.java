package com.allme.back.provider.presentation.dto.response;

import com.allme.back.provider.application.service.ProviderApplicationService.Attachments;
import com.allme.back.provider.domain.entity.ProviderApplication;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 관리자 상세 — 신청자 실명은 노출하지 않는다(개인정보 최소화, loginId로 식별). */
public record ProviderApplicationDetailResponse(
    Long id,
    String businessName,
    String businessRegistrationNumber,
    String representativeName,
    LocalDate openingDate,
    String introduction,
    String contactPhone,
    String zipCode,
    String roadAddress,
    String addressDetail,
    Long licenseFileId,
    List<Long> photoFileIds,
    String applicantLoginId,
    String status,
    String rejectReason,
    String processedByLoginId,
    LocalDateTime createdDate,
    LocalDateTime processedDate
) {

    public static ProviderApplicationDetailResponse from(
        ProviderApplication application, String applicantLoginId, String processedByLoginId,
        Attachments attachments
    ) {
        return new ProviderApplicationDetailResponse(
            application.getId(),
            application.getBusinessName(),
            application.getBusinessRegistrationNumber(),
            application.getRepresentativeName(),
            application.getOpeningDate(),
            application.getIntroduction(),
            application.getContactPhone(),
            application.getZipCode(),
            application.getRoadAddress(),
            application.getAddressDetail(),
            attachments.licenseFileId(),
            attachments.photoFileIds(),
            applicantLoginId,
            application.getStatus().name(),
            application.getRejectReason(),
            processedByLoginId,
            application.getCreatedDate(),
            application.getProcessedDate()
        );
    }

}
