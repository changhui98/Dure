package com.allme.back.provider.application.service;

import com.allme.back.global.exception.AppException;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort.BusinessStatus;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort.BusinessVerificationResult;
import com.allme.back.provider.domain.ProviderErrorCode;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 사업자 진위확인 유스케이스 — 번호·대표자명·개업일자가 일치하고(P009) 계속사업자여야(P010) 통과한다.
 * 외부 HTTP 호출이라 트랜잭션을 걸지 않는다 — 컨트롤러가 이 서비스를 먼저 부르고, 통과한
 * VerifiedBusiness를 트랜잭션 서비스(ProviderApplicationService.submit)에 넘긴다(호출 중 DB 커넥션 미점유).
 * 국세청 API는 무료라 폼의 "진위확인" 버튼과 제출에서 각각 호출한다 — 세션에 결과를 캐시하지 않는다.
 */
@Service
@RequiredArgsConstructor
public class BusinessVerificationService {

    private final BusinessRegistrationVerificationPort verificationPort;

    public VerifiedBusiness verify(
        String businessRegistrationNumber, String representativeName, LocalDate openingDate
    ) {
        String number = businessRegistrationNumber.replace("-", "");
        String name = representativeName.trim();

        BusinessVerificationResult result = verificationPort.verify(number, name, openingDate);
        if (!result.matched()) {
            throw new AppException(ProviderErrorCode.BUSINESS_NOT_VERIFIED);
        }
        if (result.status() != BusinessStatus.ACTIVE) {
            throw new AppException(ProviderErrorCode.BUSINESS_NOT_ACTIVE);
        }
        return new VerifiedBusiness(number, name, openingDate);
    }

}
