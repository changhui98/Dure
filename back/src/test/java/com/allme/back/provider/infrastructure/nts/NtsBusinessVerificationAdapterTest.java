package com.allme.back.provider.infrastructure.nts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.allme.back.global.exception.AppException;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort.BusinessStatus;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort.BusinessVerificationResult;
import com.allme.back.provider.domain.ProviderErrorCode;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class NtsBusinessVerificationAdapterTest {

    private static final String BASE_URL = "https://nts.example/api/nts-businessman/v1";
    private static final LocalDate OPENING_DATE = LocalDate.of(2020, 1, 1);

    private MockRestServiceServer server;

    private NtsBusinessVerificationAdapter adapterWith(String serviceKey) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        return new NtsBusinessVerificationAdapter(builder, BASE_URL, serviceKey);
    }

    private static String matchedBody(String statusCode) {
        return """
            {"status_code":"OK","data":[{"b_no":"1234567890","valid":"01",
              "status":{"b_no":"1234567890","b_stt":"x","b_stt_cd":"%s"}}]}
            """.formatted(statusCode);
    }

    @Test
    @DisplayName("일치 + 계속사업자 — 요청 본문에 번호·개업일자(yyyyMMdd)·대표자명을 싣는다")
    void verify_matchedActive() {
        NtsBusinessVerificationAdapter adapter = adapterWith("plainkey");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=plainkey"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.businesses[0].b_no").value("1234567890"))
            .andExpect(jsonPath("$.businesses[0].start_dt").value("20200101"))
            .andExpect(jsonPath("$.businesses[0].p_nm").value("홍길동"))
            .andExpect(jsonPath("$.businesses[0].b_nm").value(""))
            .andRespond(withSuccess(matchedBody("01"), MediaType.APPLICATION_JSON));

        BusinessVerificationResult result = adapter.verify("1234567890", "홍길동", OPENING_DATE);

        assertThat(result.matched()).isTrue();
        assertThat(result.status()).isEqualTo(BusinessStatus.ACTIVE);
        server.verify();
    }

    @Test
    @DisplayName("휴업·폐업 상태 코드를 매핑한다")
    void verify_suspendedAndClosed() {
        NtsBusinessVerificationAdapter suspended = adapterWith("plainkey");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=plainkey"))
            .andRespond(withSuccess(matchedBody("02"), MediaType.APPLICATION_JSON));
        assertThat(suspended.verify("1234567890", "홍길동", OPENING_DATE).status())
            .isEqualTo(BusinessStatus.SUSPENDED);

        NtsBusinessVerificationAdapter closed = adapterWith("plainkey");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=plainkey"))
            .andRespond(withSuccess(matchedBody("03"), MediaType.APPLICATION_JSON));
        assertThat(closed.verify("1234567890", "홍길동", OPENING_DATE).status())
            .isEqualTo(BusinessStatus.CLOSED);
    }

    @Test
    @DisplayName("valid가 02면 불일치 — status가 없어도 예외 없이 matched=false")
    void verify_notMatched() {
        NtsBusinessVerificationAdapter adapter = adapterWith("plainkey");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=plainkey"))
            .andRespond(withSuccess("""
                {"data":[{"b_no":"1234567890","valid":"02","valid_msg":"확인할 수 없습니다."}]}
                """, MediaType.APPLICATION_JSON));

        BusinessVerificationResult result = adapter.verify("1234567890", "홍길동", OPENING_DATE);

        assertThat(result.matched()).isFalse();
        assertThat(result.status()).isEqualTo(BusinessStatus.UNKNOWN);
    }

    @Test
    @DisplayName("Decoding 키의 '+', '/', '='는 정확히 한 번만 인코딩된다")
    void verify_encodesDecodingKeyOnce() {
        NtsBusinessVerificationAdapter adapter = adapterWith("ab+c/d==");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=ab%2Bc%2Fd%3D%3D"))
            .andRespond(withSuccess(matchedBody("01"), MediaType.APPLICATION_JSON));

        adapter.verify("1234567890", "홍길동", OPENING_DATE);
        server.verify();
    }

    @Test
    @DisplayName("Encoding 키('%' 포함)를 넣어도 이중 인코딩되지 않는다")
    void verify_acceptsEncodedKey() {
        NtsBusinessVerificationAdapter adapter = adapterWith("ab%2Bc%2Fd%3D%3D");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=ab%2Bc%2Fd%3D%3D"))
            .andRespond(withSuccess(matchedBody("01"), MediaType.APPLICATION_JSON));

        adapter.verify("1234567890", "홍길동", OPENING_DATE);
        server.verify();
    }

    @Test
    @DisplayName("서비스 키가 없으면 호출 없이 P007")
    void verify_notConfigured() {
        NtsBusinessVerificationAdapter adapter = adapterWith(" ");

        assertThatThrownBy(() -> adapter.verify("1234567890", "홍길동", OPENING_DATE))
            .isInstanceOf(AppException.class)
            .extracting(e -> ((AppException) e).getErrorCode())
            .isEqualTo(ProviderErrorCode.BUSINESS_VERIFICATION_NOT_CONFIGURED);
        server.verify();
    }

    @Test
    @DisplayName("5xx·4xx·빈 data는 모두 P008")
    void verify_providerError() {
        NtsBusinessVerificationAdapter serverError = adapterWith("plainkey");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=plainkey")).andRespond(withServerError());
        assertProviderError(serverError);

        NtsBusinessVerificationAdapter unauthorized = adapterWith("plainkey");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=plainkey"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertProviderError(unauthorized);

        NtsBusinessVerificationAdapter emptyData = adapterWith("plainkey");
        server.expect(requestTo(BASE_URL + "/validate?serviceKey=plainkey"))
            .andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));
        assertProviderError(emptyData);
    }

    private static void assertProviderError(NtsBusinessVerificationAdapter adapter) {
        assertThatThrownBy(() -> adapter.verify("1234567890", "홍길동", OPENING_DATE))
            .isInstanceOf(AppException.class)
            .extracting(e -> ((AppException) e).getErrorCode())
            .isEqualTo(ProviderErrorCode.BUSINESS_VERIFICATION_PROVIDER_ERROR);
    }

}
