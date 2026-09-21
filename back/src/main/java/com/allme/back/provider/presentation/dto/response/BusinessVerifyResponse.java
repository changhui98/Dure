package com.allme.back.provider.presentation.dto.response;

/** 진위확인 통과 응답 — 실패는 모두 오류(P007~P011)로 내려가므로 성공 시에만 만들어진다. */
public record BusinessVerifyResponse(boolean verified) { }
