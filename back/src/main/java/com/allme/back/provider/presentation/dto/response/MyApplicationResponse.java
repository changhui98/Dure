package com.allme.back.provider.presentation.dto.response;

import com.allme.back.provider.application.service.ProviderApplicationService.Attachments;
import com.allme.back.provider.domain.entity.ProviderApplication;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 신청자 본인에게 내려주는 신청 내역 — 처리자(관리자) 정보는 노출하지 않는다.
 * 첨부는 파일 id만 내리고 내용은 보호 엔드포인트(GET /attachments/{fileId})로 받는다.
 */
public record MyApplicationResponse(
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
    String status,
    String rejectReason,
    LocalDateTime createdDate,
    LocalDateTime processedDate
) {

    public static MyApplicationResponse from(ProviderApplication application, Attachments attachments) {
        return new MyApplicationResponse(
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
            application.getStatus().name(),
            application.getRejectReason(),
            application.getCreatedDate(),
            application.getProcessedDate()
        );
    }

}
