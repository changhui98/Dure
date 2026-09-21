package com.allme.back.provider.domain;

import com.allme.back.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ProviderErrorCode implements ErrorCode {

    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "P001", "신청 내역을 찾을 수 없습니다."),
    APPLICATION_ALREADY_PENDING(HttpStatus.CONFLICT, "P002", "이미 심사 중인 신청이 있습니다."),
    ALREADY_PROVIDER(HttpStatus.CONFLICT, "P003", "이미 업체 회원입니다."),
    APPLICATION_ALREADY_PROCESSED(HttpStatus.CONFLICT, "P004", "이미 처리된 신청입니다."),
    APPLICANT_NOT_AVAILABLE(HttpStatus.CONFLICT, "P005", "신청자가 탈퇴하여 처리할 수 없습니다."),
    NOT_ACTIVE_PROVIDER(HttpStatus.NOT_FOUND, "P006", "활동 중인 업체가 아닙니다."),
    BUSINESS_VERIFICATION_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "P007", "사업자 진위확인 서비스가 준비되지 않았습니다."),
    BUSINESS_VERIFICATION_PROVIDER_ERROR(HttpStatus.BAD_GATEWAY, "P008", "국세청 진위확인 서비스에 일시적인 문제가 있습니다. 잠시 후 다시 시도해주세요."),
    BUSINESS_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "P009", "사업자등록번호·대표자명·개업일자가 국세청 등록 정보와 일치하지 않습니다."),
    BUSINESS_NOT_ACTIVE(HttpStatus.BAD_REQUEST, "P010", "휴업 또는 폐업 상태의 사업자는 신청할 수 없습니다."),
    BUSINESS_NUMBER_IN_USE(HttpStatus.CONFLICT, "P011", "이미 다른 회원이 사용 중인 사업자등록번호입니다."),
    LICENSE_REQUIRED(HttpStatus.BAD_REQUEST, "P012", "사업자등록증 사본을 첨부해주세요."),
    PHOTO_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "P013", "사진은 최대 5장까지 첨부할 수 있습니다."),
    ATTACHMENT_INVALID(HttpStatus.BAD_REQUEST, "P014", "첨부 파일이 유효하지 않습니다. 다시 업로드해주세요."),
    ADDRESS_INVALID(HttpStatus.BAD_REQUEST, "P015", "사업장 주소를 다시 확인해주세요."),
    ATTACHMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "P016", "첨부 파일을 찾을 수 없습니다.")
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

}
