package com.allme.back.provider.presentation.dto.request;

import com.allme.back.provider.application.service.ProviderApplicationSubmitCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record ProviderApplicationSubmitRequest(

    @NotBlank(message = "업체명을 입력해주세요.")
    @Size(max = 100, message = "업체명은 100자 이하로 입력해주세요.")
    String businessName,

    /** 하이픈 유무 모두 허용(123-45-67890 / 1234567890) — 저장 시 서비스가 하이픈을 제거한다 */
    @NotBlank(message = "사업자등록번호를 입력해주세요.")
    @Pattern(regexp = "^\\d{3}-?\\d{2}-?\\d{5}$", message = "사업자등록번호 형식이 올바르지 않습니다.")
    String businessRegistrationNumber,

    /** 사업자등록증에 적힌 대표자명 — 국세청 진위확인에 그대로 쓴다 */
    @NotBlank(message = "대표자명을 입력해주세요.")
    @Size(max = 50, message = "대표자명은 50자 이하로 입력해주세요.")
    String representativeName,

    @NotNull(message = "개업일자를 입력해주세요.")
    @PastOrPresent(message = "개업일자는 오늘 이전이어야 합니다.")
    LocalDate openingDate,

    @NotBlank(message = "업체 소개를 입력해주세요.")
    @Size(max = 1000, message = "업체 소개는 1000자 이하로 입력해주세요.")
    String introduction,

    @NotBlank(message = "연락처를 입력해주세요.")
    @Pattern(regexp = "^[0-9-]{9,20}$", message = "연락처 형식이 올바르지 않습니다.")
    String contactPhone,

    /** 사업장 주소(선택) — 없으면 세 필드 모두 null. 우편번호·도로명의 짝 검증은 엔티티(P015) */
    @Pattern(regexp = "^\\d{5}$", message = "우편번호 형식이 올바르지 않습니다.")
    String zipCode,

    @Size(max = 200, message = "주소는 200자 이하로 입력해주세요.")
    String roadAddress,

    @Size(max = 100, message = "상세주소는 100자 이하로 입력해주세요.")
    String addressDetail,

    /** 사업자등록증 사본 임시 파일 id (POST /attachments 응답) */
    @NotNull(message = "사업자등록증 사본을 첨부해주세요.")
    Long licenseTempFileId,

    @Size(max = 5, message = "사진은 최대 5장까지 첨부할 수 있습니다.")
    List<@NotNull Long> photoTempFileIds

) {

    public ProviderApplicationSubmitCommand toCommand() {
        return new ProviderApplicationSubmitCommand(
            businessName, introduction, contactPhone,
            zipCode, roadAddress, addressDetail,
            licenseTempFileId, photoTempFileIds);
    }

}
