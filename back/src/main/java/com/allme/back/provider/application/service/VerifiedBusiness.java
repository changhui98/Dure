package com.allme.back.provider.application.service;

import java.time.LocalDate;

/**
 * 국세청 진위확인을 통과한 사업자 정보 — BusinessVerificationService만 만든다.
 * 신청서의 번호·대표자명·개업일자는 이 값에서만 채워, 검증한 값과 저장하는 값이 달라질 수 없게 한다.
 *
 * @param businessRegistrationNumber 하이픈 없는 숫자 10자리
 */
public record VerifiedBusiness(
    String businessRegistrationNumber, String representativeName, LocalDate openingDate
) {
}
