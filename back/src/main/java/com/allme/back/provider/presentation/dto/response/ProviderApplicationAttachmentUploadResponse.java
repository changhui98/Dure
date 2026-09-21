package com.allme.back.provider.presentation.dto.response;

import com.allme.back.file.domain.entity.UploadTempFile;

/** 첨부 임시 업로드 응답 — 보호 용도라 미리보기 URL이 없다(프론트가 고른 파일로 로컬 미리보기). */
public record ProviderApplicationAttachmentUploadResponse(Long tempFileId) {

    public static ProviderApplicationAttachmentUploadResponse from(UploadTempFile temp) {
        return new ProviderApplicationAttachmentUploadResponse(temp.getId());
    }

}
