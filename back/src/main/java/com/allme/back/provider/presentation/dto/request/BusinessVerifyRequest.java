package com.allme.back.provider.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 신청 폼의 "진위확인" 버튼 입력 — 제출 요청의 같은 세 필드와 규칙을 맞춘다. */
public record BusinessVerifyRequest(

    @NotBlank(message = "사업자등록번호를 입력해주세요.")
    @Pattern(regexp = "^\\d{3}-?\\d{2}-?\\d{5}$", message = "사업자등록번호 형식이 올바르지 않습니다.")
    String businessRegistrationNumber,

    @NotBlank(message = "대표자명을 입력해주세요.")
    @Size(max = 50, message = "대표자명은 50자 이하로 입력해주세요.")
    String representativeName,

    @NotNull(message = "개업일자를 입력해주세요.")
    @PastOrPresent(message = "개업일자는 오늘 이전이어야 합니다.")
    LocalDate openingDate

) { }
