package com.allme.back.provider.presentation.controller;

import com.allme.back.file.application.service.FileService.FileContent;
import com.allme.back.global.auth.RequireRole;
import com.allme.back.global.auth.SessionUsers;
import com.allme.back.global.exception.AppException;
import com.allme.back.provider.application.service.BusinessVerificationService;
import com.allme.back.provider.application.service.ProviderApplicationService;
import com.allme.back.provider.application.service.VerifiedBusiness;
import com.allme.back.provider.domain.ProviderErrorCode;
import com.allme.back.provider.domain.entity.ProviderApplication;
import com.allme.back.provider.presentation.dto.request.BusinessVerifyRequest;
import com.allme.back.provider.presentation.dto.request.ProviderApplicationSubmitRequest;
import com.allme.back.provider.presentation.dto.response.BusinessVerifyResponse;
import com.allme.back.provider.presentation.dto.response.MyApplicationResponse;
import com.allme.back.provider.presentation.dto.response.ProviderApplicationAttachmentUploadResponse;
import com.allme.back.user.domain.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 업체 등록 신청 — 신청자(개인회원) 관점 API.
 * 클래스 레벨 @RequireRole(USER): 활성 회원만 접근(탈퇴 세션은 역할이 비어 403).
 */
@RestController
@RequestMapping("/api/provider-applications")
@RequireRole(Role.USER)
@RequiredArgsConstructor
public class ProviderApplicationController {

    private final ProviderApplicationService applicationService;
    private final BusinessVerificationService verificationService;

    /**
     * 폼의 "진위확인" 버튼 — 국세청 진위확인(P007~P010) + 사업자번호 중복(P011)을 미리 알려준다.
     * 결과를 세션에 남기지 않는다 — 제출 때 서버가 다시 확인하므로 이 호출은 안내용이다.
     */
    @PostMapping("/verify-business")
    public BusinessVerifyResponse verifyBusiness(
        @Valid @RequestBody BusinessVerifyRequest request, HttpServletRequest httpRequest
    ) {
        Long userId = SessionUsers.requireUserId(httpRequest);
        VerifiedBusiness business = verificationService.verify(
            request.businessRegistrationNumber(), request.representativeName(), request.openingDate());
        applicationService.requireBusinessNumberAvailable(userId, business.businessRegistrationNumber());
        return new BusinessVerifyResponse(true);
    }

    /** 첨부(사업자등록증·업체 사진) 임시 업로드 — jpg/jpeg/png/webp·5MB, 제출 때 승격된다. */
    @PostMapping("/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    public ProviderApplicationAttachmentUploadResponse uploadAttachment(
        @RequestParam("image") MultipartFile image, HttpServletRequest httpRequest
    ) {
        Long userId = SessionUsers.requireUserId(httpRequest);
        byte[] content;
        try {
            content = image.getBytes();
        } catch (IOException e) {
            throw new AppException(ProviderErrorCode.ATTACHMENT_INVALID);
        }
        String originalFilename = image.getOriginalFilename();
        return ProviderApplicationAttachmentUploadResponse.from(applicationService.uploadAttachment(
            userId, content, extensionOf(originalFilename), originalFilename));
    }

    /**
     * 첨부 파일 내용 — 신청자 본인과 매니저·관리자만(그 외 P016 404). 개인정보가 담긴 서류라
     * /images/** 정적 서빙 대신 이 엔드포인트로만 내려가고, 공유 캐시에 남지 않게 no-store로 응답한다.
     */
    @GetMapping("/attachments/{fileId}")
    @RequireRole({Role.USER, Role.MANAGER, Role.ADMIN})
    public ResponseEntity<byte[]> attachment(@PathVariable Long fileId, HttpServletRequest httpRequest) {
        FileContent file = applicationService.readAttachment(
            fileId, SessionUsers.requireUserId(httpRequest));
        return ResponseEntity.ok()
            .contentType(mediaTypeOf(file.extension()))
            .cacheControl(CacheControl.noStore().cachePrivate())
            .header("X-Content-Type-Options", "nosniff")
            .body(file.content());
    }

    /**
     * 신청 제출 — 국세청 진위확인을 서버가 다시 수행한 뒤(트랜잭션 밖) 통과한 값으로만 저장한다.
     * 이미 업체(P003)·심사 대기 중(P002)·번호 사용 중(P011)이면 409.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MyApplicationResponse submit(
        @Valid @RequestBody ProviderApplicationSubmitRequest request, HttpServletRequest httpRequest
    ) {
        Long userId = SessionUsers.requireUserId(httpRequest);
        VerifiedBusiness business = verificationService.verify(
            request.businessRegistrationNumber(), request.representativeName(), request.openingDate());
        ProviderApplication application = applicationService.submit(userId, request.toCommand(), business);
        return MyApplicationResponse.from(application, applicationService.attachmentsOf(application.getId()));
    }

    /** 내 최신 신청 조회 — 신청 이력이 없으면 404(P001). 신청서 화면의 상태 표시용. */
    @GetMapping("/me")
    public MyApplicationResponse myLatest(HttpServletRequest httpRequest) {
        ProviderApplication application =
            applicationService.getMyLatest(SessionUsers.requireUserId(httpRequest));
        return MyApplicationResponse.from(application, applicationService.attachmentsOf(application.getId()));
    }

    private static String extensionOf(String filename) {
        if (filename == null) {
            return null;
        }
        int dot = filename.lastIndexOf('.');
        return dot < 0 || dot == filename.length() - 1 ? null : filename.substring(dot + 1);
    }

    private static MediaType mediaTypeOf(String extension) {
        return switch (extension == null ? "" : extension.toLowerCase()) {
            case "png" -> MediaType.IMAGE_PNG;
            case "webp" -> MediaType.parseMediaType("image/webp");
            default -> MediaType.IMAGE_JPEG;
        };
    }

}
