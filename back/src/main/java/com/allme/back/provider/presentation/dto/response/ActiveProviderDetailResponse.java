package com.allme.back.provider.presentation.dto.response;

import com.allme.back.provider.application.service.ProviderApplicationService.Attachments;
import com.allme.back.provider.domain.entity.ProviderApplication;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 활동 업체 상세 — application은 최신 승인 신청서(수동 역할 부여 회원은 null). */
public record ActiveProviderDetailResponse(
    Long userId,
    String loginId,
    ApprovedApplication application
) {

    public record ApprovedApplication(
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
        LocalDateTime createdDate,
        LocalDateTime approvedDate,
        String approvedByLoginId
    ) { }

    public static ActiveProviderDetailResponse from(
        Long userId, String loginId, ProviderApplication applicationOrNull, String approvedByLoginIdOrNull,
        Attachments attachmentsOrNull
    ) {
        ApprovedApplication application = applicationOrNull == null ? null : new ApprovedApplication(
            applicationOrNull.getId(),
            applicationOrNull.getBusinessName(),
            applicationOrNull.getBusinessRegistrationNumber(),
            applicationOrNull.getRepresentativeName(),
            applicationOrNull.getOpeningDate(),
            applicationOrNull.getIntroduction(),
            applicationOrNull.getContactPhone(),
            applicationOrNull.getZipCode(),
            applicationOrNull.getRoadAddress(),
            applicationOrNull.getAddressDetail(),
            attachmentsOrNull == null ? null : attachmentsOrNull.licenseFileId(),
            attachmentsOrNull == null ? List.of() : attachmentsOrNull.photoFileIds(),
            applicationOrNull.getCreatedDate(),
            applicationOrNull.getProcessedDate(),
            approvedByLoginIdOrNull
        );
        return new ActiveProviderDetailResponse(userId, loginId, application);
    }

}
