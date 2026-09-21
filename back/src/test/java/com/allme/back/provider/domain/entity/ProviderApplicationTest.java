package com.allme.back.provider.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.allme.back.global.exception.AppException;
import com.allme.back.provider.domain.ProviderErrorCode;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProviderApplicationTest {

    private static ProviderApplication create(String zipCode, String roadAddress, String addressDetail) {
        return ProviderApplication.create(
            1L, "클린하우스", "1234567890", "홍길동", LocalDate.of(2020, 1, 1), "소개", "01000000000",
            zipCode, roadAddress, addressDetail);
    }

    @Test
    @DisplayName("사업장 주소는 선택 — 없으면 세 컬럼 모두 null, 빈 문자열도 null로 정규화한다")
    void create_addressOptional() {
        ProviderApplication none = create(null, " ", "");
        assertThat(none.getZipCode()).isNull();
        assertThat(none.getRoadAddress()).isNull();
        assertThat(none.getAddressDetail()).isNull();

        ProviderApplication full = create("06236", "서울 강남구 테헤란로 1", " 2층 ");
        assertThat(full.getZipCode()).isEqualTo("06236");
        assertThat(full.getAddressDetail()).isEqualTo("2층");
    }

    @Test
    @DisplayName("우편번호·도로명이 짝이 안 맞거나 주소 없이 상세주소만 있으면 P015")
    void create_addressInvalid() {
        assertAddressInvalid("06236", null, null);
        assertAddressInvalid(null, "서울 강남구 테헤란로 1", null);
        assertAddressInvalid(null, null, "2층");
    }

    private static void assertAddressInvalid(String zipCode, String roadAddress, String addressDetail) {
        assertThatThrownBy(() -> create(zipCode, roadAddress, addressDetail))
            .isInstanceOf(AppException.class)
            .extracting(e -> ((AppException) e).getErrorCode())
            .isEqualTo(ProviderErrorCode.ADDRESS_INVALID);
    }

}
