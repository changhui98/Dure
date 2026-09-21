package com.allme.back.file.domain;

import java.time.Duration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 업로드 파일의 용도. dir 값(영문 소문자)은 저장 디렉터리명이자 저장 파일명의 prefix로 쓰인다
 * (예: profile/profile_20260818143012_a1b2c3.jpg). 새 용도 추가 시 상수만 늘리면 된다.
 *
 * tempRetention은 임시 레코드가 승격되지 못한 채 남아 있을 수 있는 유예 시간 — 이를 넘기면
 * 청소 스케줄러가 실패 잔재로 보고 디스크 파일과 함께 지운다.
 * - PROFILE: 업로드와 승격이 한 요청 안에서 끝나므로 1시간이면 충분하다.
 * - SERVICE_REQUEST: 폼에서 먼저 업로드하고 나중에 제출(승격)하므로 작성 시간을 넉넉히 준다.
 * - PROVIDER_SERVICE: 업체 서비스 사진 — SERVICE_REQUEST와 같은 선업로드 → 제출 승격 흐름.
 * - PROVIDER_APPLICATION: 업체 신청 첨부(사업자등록증·업체 사진) — 같은 선업로드 → 제출 승격 흐름.
 *
 * protectedAccess가 true인 용도는 /images/** 정적 서빙에서 제외된다(WebConfig) — 개인정보가 담긴
 * 서류라 URL만으로 열리면 안 되고, 소유 도메인의 인가 엔드포인트가 FileService.readContent로 내려준다.
 *
 * 상수를 추가하면 기존 DB의 upload_files/upload_temp_files purpose CHECK 제약을
 * 수동으로 갱신해야 한다(ddl-auto: update 미갱신 — CLAUDE.md 참고).
 */
@Getter
@RequiredArgsConstructor
public enum FilePurpose {

    PROFILE("profile", Duration.ofHours(1), false),
    SERVICE_REQUEST("request", Duration.ofHours(24), false),
    PROVIDER_SERVICE("service", Duration.ofHours(24), false),
    PROVIDER_APPLICATION("application", Duration.ofHours(24), true),
    ;

    private final String dir;
    private final Duration tempRetention;
    private final boolean protectedAccess;

}
