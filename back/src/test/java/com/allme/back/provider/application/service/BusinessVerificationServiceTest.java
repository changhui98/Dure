package com.allme.back.provider.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.allme.back.global.exception.AppException;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort.BusinessStatus;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort.BusinessVerificationResult;
import com.allme.back.provider.domain.ProviderErrorCode;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BusinessVerificationServiceTest {

    private static final LocalDate OPENING_DATE = LocalDate.of(2020, 1, 1);

    @Test
    @DisplayName("통과하면 하이픈 제거·공백 정리된 값으로 VerifiedBusiness를 만들고, 포트에도 그 값을 넘긴다")
    void verify_passes() {
        String[] sent = new String[2];
        BusinessVerificationService service = new BusinessVerificationService((number, name, date) -> {
            sent[0] = number;
            sent[1] = name;
            return new BusinessVerificationResult(true, BusinessStatus.ACTIVE);
        });

        VerifiedBusiness business = service.verify("123-45-67890", " 홍길동 ", OPENING_DATE);

        assertThat(sent).containsExactly("1234567890", "홍길동");
        assertThat(business).isEqualTo(new VerifiedBusiness("1234567890", "홍길동", OPENING_DATE));
    }

    @Test
    @DisplayName("불일치는 P009, 휴업·폐업·상태 불명은 P010")
    void verify_rejects() {
        BusinessVerificationService notMatched = new BusinessVerificationService(
            (number, name, date) -> new BusinessVerificationResult(false, BusinessStatus.UNKNOWN));
        assertThatThrownBy(() -> notMatched.verify("1234567890", "홍길동", OPENING_DATE))
            .isInstanceOf(AppException.class)
            .extracting(e -> ((AppException) e).getErrorCode())
            .isEqualTo(ProviderErrorCode.BUSINESS_NOT_VERIFIED);

        for (BusinessStatus status : new BusinessStatus[] {
            BusinessStatus.SUSPENDED, BusinessStatus.CLOSED, BusinessStatus.UNKNOWN}) {
            BusinessVerificationService inactive = new BusinessVerificationService(
                (number, name, date) -> new BusinessVerificationResult(true, status));
            assertThatThrownBy(() -> inactive.verify("1234567890", "홍길동", OPENING_DATE))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ProviderErrorCode.BUSINESS_NOT_ACTIVE);
        }
    }

}
