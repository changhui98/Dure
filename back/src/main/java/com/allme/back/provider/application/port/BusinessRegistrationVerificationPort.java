package com.allme.back.provider.application.port;

import java.time.LocalDate;

/**
 * 사업자등록정보 진위확인 포트 — 국세청(공공데이터포털) API 어댑터가 구현한다.
 * 미설정은 P007(503), 외부 서비스 오류는 P008(502)로 던진다 — 확인이 안 되면 신청을 막는 방침.
 */
public interface BusinessRegistrationVerificationPort {

    /**
     * @param businessRegistrationNumber 하이픈 없는 숫자 10자리
     */
    BusinessVerificationResult verify(
        String businessRegistrationNumber, String representativeName, LocalDate openingDate);

    /**
     * @param matched 번호·대표자명·개업일자가 국세청 등록 정보와 일치하는지
     * @param status  일치할 때의 사업 상태 — 불일치면 UNKNOWN
     */
    record BusinessVerificationResult(boolean matched, BusinessStatus status) {
    }

    enum BusinessStatus {
        /** 계속사업자 */
        ACTIVE,
        /** 휴업자 */
        SUSPENDED,
        /** 폐업자 */
        CLOSED,
        UNKNOWN
    }

}
