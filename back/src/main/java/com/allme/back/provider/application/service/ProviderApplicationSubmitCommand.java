package com.allme.back.provider.application.service;

import java.util.List;

/**
 * 업체 신청 제출 입력 — 필드가 많아 positional 인자 대신 record로 넘긴다(ServiceRequestSubmitCommand 관례).
 * 사업자번호·대표자명·개업일자는 여기 없다 — 진위확인을 통과한 VerifiedBusiness로만 받는다.
 *
 * @param zipCode            사업장 주소(선택) — 없으면 zipCode·roadAddress·addressDetail 모두 null
 * @param licenseTempFileId  사업자등록증 사본 임시 파일 id (필수)
 * @param photoTempFileIds   업체 사진 임시 파일 id 목록 (선택, 최대 5장)
 */
public record ProviderApplicationSubmitCommand(
    String businessName,
    String introduction,
    String contactPhone,
    String zipCode,
    String roadAddress,
    String addressDetail,
    Long licenseTempFileId,
    List<Long> photoTempFileIds
) {
}
