package com.allme.back.provider.infrastructure.nts;

import com.allme.back.global.exception.AppException;
import com.allme.back.provider.application.port.BusinessRegistrationVerificationPort;
import com.allme.back.provider.domain.ProviderErrorCode;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * 국세청 사업자등록정보 진위확인 어댑터 (공공데이터포털, 무료).
 * POST {base-url}/validate?serviceKey=… + {"businesses":[{b_no, start_dt, p_nm, …}]}
 * 응답 data[0].valid "01"=일치/"02"=불일치, 일치 시 data[0].status.b_stt_cd "01"=계속/"02"=휴업/"03"=폐업.
 *
 * serviceKey 주의:
 * - 설정에는 포털의 Decoding 키(원문 — '+', '/', '=' 포함)를 넣고, 반드시 URI 변수로 넘긴다.
 *   템플릿 변수는 엄격 인코딩되어 '+' → %2B로 정확히 한 번만 인코딩된다. 문자열로 이어 붙이면 '+'가
 *   그대로 나가 서버가 공백으로 읽고 "등록되지 않은 키"가 된다.
 * - Encoding 키('%' 포함)를 넣어도 동작하도록 생성자에서 한 번 디코딩해 둔다(base64 원문엔 '%'가 없다).
 * - 요청 URL에 키가 들어가므로 예외 메시지(e.getMessage())를 로그에 남기지 않는다.
 */
@Slf4j
@Component
public class NtsBusinessVerificationAdapter implements BusinessRegistrationVerificationPort {

    private static final DateTimeFormatter START_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final String VALID = "01";

    private final RestClient restClient;
    private final String serviceKey;

    public NtsBusinessVerificationAdapter(
        RestClient.Builder restClientBuilder,
        @Value("${nts.base-url}") String baseUrl,
        @Value("${nts.service-key}") String serviceKey
    ) {
        // 본문을 버퍼링해 Content-Length를 붙여 보낸다 — 기본(JDK 클라이언트)은 chunked 전송이라
        // 길이를 요구하는 게이트웨이에서 거절될 수 있다. 요청이 작아 버퍼링 비용은 무시할 만하다.
        this.restClient = restClientBuilder
            .baseUrl(baseUrl)
            .bufferContent((uri, method) -> true)
            .build();
        this.serviceKey = normalizeKey(serviceKey);
    }

    @Override
    public BusinessVerificationResult verify(
        String businessRegistrationNumber, String representativeName, LocalDate openingDate
    ) {
        if (serviceKey == null || serviceKey.isBlank()) {
            throw new AppException(ProviderErrorCode.BUSINESS_VERIFICATION_NOT_CONFIGURED);
        }

        ValidateRequest request = new ValidateRequest(List.of(Business.of(
            businessRegistrationNumber, openingDate.format(START_DATE), representativeName)));

        ValidateResponse response;
        try {
            response = restClient.post()
                .uri("/validate?serviceKey={serviceKey}", serviceKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ValidateResponse.class);
        } catch (RestClientResponseException e) {
            // 요청은 서버가 조립하므로 4xx도 사용자 입력 문제가 아니라 키·연동 문제다
            log.error("[NTS] 진위확인 응답 오류: status={}", e.getStatusCode().value());
            throw new AppException(ProviderErrorCode.BUSINESS_VERIFICATION_PROVIDER_ERROR);
        } catch (RestClientException e) {
            log.warn("[NTS] 진위확인 호출 실패: {}", e.getClass().getSimpleName());
            throw new AppException(ProviderErrorCode.BUSINESS_VERIFICATION_PROVIDER_ERROR);
        }

        if (response == null || response.data() == null || response.data().isEmpty()) {
            throw new AppException(ProviderErrorCode.BUSINESS_VERIFICATION_PROVIDER_ERROR);
        }

        ValidateItem item = response.data().get(0);
        if (!VALID.equals(item.valid())) {
            return new BusinessVerificationResult(false, BusinessStatus.UNKNOWN);
        }
        return new BusinessVerificationResult(true, toStatus(item.status()));
    }

    private static BusinessStatus toStatus(StatusItem status) {
        if (status == null || status.statusCode() == null) {
            return BusinessStatus.UNKNOWN;
        }
        return switch (status.statusCode()) {
            case "01" -> BusinessStatus.ACTIVE;
            case "02" -> BusinessStatus.SUSPENDED;
            case "03" -> BusinessStatus.CLOSED;
            default -> BusinessStatus.UNKNOWN;
        };
    }

    private static String normalizeKey(String key) {
        if (key == null) {
            return null;
        }
        String trimmed = key.trim();
        return trimmed.contains("%") ? URLDecoder.decode(trimmed, StandardCharsets.UTF_8) : trimmed;
    }

    record ValidateRequest(List<Business> businesses) {}

    /** 진위확인 필수값은 b_no·start_dt·p_nm — 나머지는 빈 문자열로 보내면 비교에서 제외된다. */
    record Business(
        @JsonProperty("b_no") String businessNumber,
        @JsonProperty("start_dt") String startDate,
        @JsonProperty("p_nm") String representativeName,
        @JsonProperty("p_nm2") String representativeName2,
        @JsonProperty("b_nm") String businessName,
        @JsonProperty("corp_no") String corporationNumber,
        @JsonProperty("b_sector") String sector,
        @JsonProperty("b_type") String type,
        @JsonProperty("b_adr") String address
    ) {
        static Business of(String businessNumber, String startDate, String representativeName) {
            return new Business(businessNumber, startDate, representativeName, "", "", "", "", "", "");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ValidateResponse(List<ValidateItem> data) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ValidateItem(String valid, StatusItem status) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record StatusItem(@JsonProperty("b_stt_cd") String statusCode) {}

}
