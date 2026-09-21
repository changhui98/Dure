package com.allme.back.provider.application.service;

import com.allme.back.file.application.service.FileService;
import com.allme.back.file.application.service.FileService.FileContent;
import com.allme.back.file.domain.FileErrorCode;
import com.allme.back.file.domain.FilePurpose;
import com.allme.back.file.domain.entity.UploadTempFile;
import com.allme.back.global.exception.AppException;
import com.allme.back.provider.domain.ApplicationStatus;
import com.allme.back.provider.domain.ProviderApplicationAttachmentType;
import com.allme.back.provider.domain.ProviderErrorCode;
import com.allme.back.provider.domain.entity.ProviderApplication;
import com.allme.back.provider.domain.entity.ProviderApplicationAttachment;
import com.allme.back.provider.domain.repository.ProviderApplicationAttachmentRepository;
import com.allme.back.provider.domain.repository.ProviderApplicationRepository;
import com.allme.back.user.domain.Role;
import com.allme.back.user.domain.UserErrorCode;
import com.allme.back.user.domain.entity.User;
import com.allme.back.user.domain.repository.UserAdminQueryRepository;
import com.allme.back.user.domain.repository.UserRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 업체 등록 신청 유스케이스.
 * user 도메인에는 리포지토리 인터페이스(UserRepository)로만 의존한다 —
 * UserService.getById는 부재/탈퇴를 U011(로그인 필요)로 던지는 인증 시맨틱이라 여기선 쓰지 않는다.
 */
@Service
@RequiredArgsConstructor
public class ProviderApplicationService {

    /** 목록 페이지 크기 상한 — 과대 요청 방지 */
    private static final int MAX_PAGE_SIZE = 50;

    public static final int MAX_PHOTOS = 5;
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    /** 같은 사업자번호를 "점유 중"으로 볼 수 있는 상태 — 반려 행은 점유가 아니다 */
    private static final List<ApplicationStatus> OCCUPYING_STATUSES =
        List.of(ApplicationStatus.PENDING, ApplicationStatus.APPROVED);

    private final ProviderApplicationRepository applicationRepository;
    private final ProviderApplicationAttachmentRepository attachmentRepository;
    private final FileService fileService;
    private final UserRepository userRepository;
    private final UserAdminQueryRepository userAdminQueryRepository;

    /**
     * 첨부(사업자등록증·업체 사진) 임시 업로드 — 폼에서 고르는 즉시 올리고 제출 때 승격한다.
     * 미리보기는 프론트가 로컬 파일로 처리하므로 임시 파일을 내려주는 경로는 없다(보호 용도).
     */
    public UploadTempFile uploadAttachment(
        Long userId, byte[] content, String extension, String originalFilename
    ) {
        requireActiveUser(userId);
        if (content == null || content.length == 0 || extension == null
            || !IMAGE_EXTENSIONS.contains(extension.toLowerCase())) {
            throw new AppException(ProviderErrorCode.ATTACHMENT_INVALID);
        }
        UploadTempFile temp = fileService.createTemp(
            FilePurpose.PROVIDER_APPLICATION, originalFilename, content.length,
            extension.toLowerCase(), userId);
        fileService.storeContent(temp, content);
        return temp;
    }

    /**
     * 신청 제출. 이미 업체이거나(P003) 심사 대기 건이 있거나(P002) 다른 회원이 같은 사업자번호를
     * 쓰고 있으면(P011) 차단한다. 사업자번호·대표자명·개업일자는 국세청 진위확인을 통과한
     * VerifiedBusiness에서만 받는다 — 컨트롤러가 BusinessVerificationService를 먼저 호출한다.
     * 첨부는 같은 트랜잭션에서 승격한다: 사업자등록증 1장 필수(P012), 사진 최대 5장(P013).
     */
    @Transactional
    public ProviderApplication submit(
        Long userId, ProviderApplicationSubmitCommand command, VerifiedBusiness business
    ) {
        User user = requireActiveUser(userId);
        if (user.hasRole(Role.PROVIDER)) {
            throw new AppException(ProviderErrorCode.ALREADY_PROVIDER);
        }
        if (applicationRepository.existsByUserIdAndStatus(userId, ApplicationStatus.PENDING)) {
            throw new AppException(ProviderErrorCode.APPLICATION_ALREADY_PENDING);
        }
        requireBusinessNumberAvailable(userId, business.businessRegistrationNumber());

        if (command.licenseTempFileId() == null) {
            throw new AppException(ProviderErrorCode.LICENSE_REQUIRED);
        }
        // 같은 임시 파일을 두 번 붙이지 못하게 — 등록증으로 쓴 파일은 사진 목록에서 뺀다
        LinkedHashSet<Long> photoTempIds = new LinkedHashSet<>(
            command.photoTempFileIds() == null ? List.of() : command.photoTempFileIds());
        photoTempIds.remove(command.licenseTempFileId());
        if (photoTempIds.size() > MAX_PHOTOS) {
            throw new AppException(ProviderErrorCode.PHOTO_LIMIT_EXCEEDED);
        }

        ProviderApplication application = applicationRepository.save(ProviderApplication.create(
            userId,
            command.businessName(),
            business.businessRegistrationNumber(),
            business.representativeName(),
            business.openingDate(),
            command.introduction(),
            command.contactPhone(),
            command.zipCode(),
            command.roadAddress(),
            command.addressDetail()
        ));

        List<ProviderApplicationAttachment> attachments = new ArrayList<>();
        attachments.add(ProviderApplicationAttachment.create(
            application.getId(), promoteAttachment(command.licenseTempFileId(), userId),
            ProviderApplicationAttachmentType.LICENSE, 0));
        int order = 0;
        for (Long tempFileId : photoTempIds) {
            attachments.add(ProviderApplicationAttachment.create(
                application.getId(), promoteAttachment(tempFileId, userId),
                ProviderApplicationAttachmentType.PHOTO, order++));
        }
        attachmentRepository.saveAll(attachments);
        return application;
    }

    /**
     * 사업자번호 중복 가드(P011) — 다른 회원이 같은 번호로 심사 대기 중이거나 활동 중이면 막는다.
     * 재신청이 새 행이라 DB 유니크를 걸 수 없어 서비스 가드다(동시 제출 경합은 승인 시 재검사가 백스톱).
     * - PENDING: 신청자가 탈퇴했으면(역할 전부 삭제) 점유로 보지 않는다 — 방치된 대기 건의 영구 점유 방지.
     * - APPROVED: PROVIDER 역할을 보유하고, 그 회원의 최신 승인 신청서가 이 번호일 때만 점유
     *   (자격 해제된 업체·다른 번호로 재승인된 과거 행은 점유가 아니다).
     * 본인 행은 제외되므로 반려·자격 해제 후 같은 번호로 재신청할 수 있다.
     */
    @Transactional(readOnly = true)
    public void requireBusinessNumberAvailable(Long userId, String businessRegistrationNumber) {
        requireBusinessNumberAvailable(userId, businessRegistrationNumber, OCCUPYING_STATUSES);
    }

    private void requireBusinessNumberAvailable(
        Long userId, String businessRegistrationNumber, List<ApplicationStatus> statuses
    ) {
        List<ProviderApplication> others = applicationRepository.findOthersByBusinessNumber(
            businessRegistrationNumber, userId, statuses);
        if (others.isEmpty()) {
            return;
        }
        Set<Long> otherUserIds = others.stream()
            .map(ProviderApplication::getUserId)
            .collect(Collectors.toSet());
        Map<Long, Set<Role>> rolesByUserId = userAdminQueryRepository.findRolesByUserIds(otherUserIds);
        // findApprovedByUserIds는 id desc — 회원별 첫 행이 최신 승인 신청서
        Map<Long, ProviderApplication> latestApprovedByUserId = new HashMap<>();
        for (ProviderApplication approved : applicationRepository.findApprovedByUserIds(otherUserIds)) {
            latestApprovedByUserId.putIfAbsent(approved.getUserId(), approved);
        }

        for (ProviderApplication other : others) {
            Set<Role> roles = rolesByUserId.getOrDefault(other.getUserId(), Set.of());
            boolean occupying;
            if (other.getStatus() == ApplicationStatus.PENDING) {
                occupying = !roles.isEmpty();
            } else {
                ProviderApplication latest = latestApprovedByUserId.get(other.getUserId());
                occupying = roles.contains(Role.PROVIDER) && latest != null
                    && businessRegistrationNumber.equals(latest.getBusinessRegistrationNumber());
            }
            if (occupying) {
                throw new AppException(ProviderErrorCode.BUSINESS_NUMBER_IN_USE);
            }
        }
    }

    /** 신청서의 첨부 파일 id — 등록증은 기능 도입 전 신청서·시드에는 없을 수 있다(null). */
    @Transactional(readOnly = true)
    public Attachments attachmentsOf(Long applicationId) {
        Long licenseFileId = null;
        List<Long> photoFileIds = new ArrayList<>();
        for (ProviderApplicationAttachment attachment
            : attachmentRepository.findAllByApplicationId(applicationId)) {
            if (attachment.getType() == ProviderApplicationAttachmentType.LICENSE) {
                licenseFileId = attachment.getFileId();
            } else {
                photoFileIds.add(attachment.getFileId());
            }
        }
        return new Attachments(licenseFileId, List.copyOf(photoFileIds));
    }

    /**
     * 첨부 파일 내용 — 신청자 본인과 매니저·관리자만 볼 수 있다. 사업자등록증에 개인정보가 있어
     * /images/** 정적 서빙에서 제외된 파일이다. 권한이 없어도 존재를 숨겨 같은 P016(404)으로 응답한다.
     */
    @Transactional(readOnly = true)
    public FileContent readAttachment(Long fileId, Long requesterUserId) {
        ProviderApplicationAttachment attachment = attachmentRepository.findByFileId(fileId)
            .orElseThrow(() -> new AppException(ProviderErrorCode.ATTACHMENT_NOT_FOUND));
        ProviderApplication application = applicationRepository.findById(attachment.getApplicationId())
            .orElseThrow(() -> new AppException(ProviderErrorCode.ATTACHMENT_NOT_FOUND));

        if (!application.getUserId().equals(requesterUserId)) {
            Set<Role> roles = userAdminQueryRepository.findRolesByUserIds(List.of(requesterUserId))
                .getOrDefault(requesterUserId, Set.of());
            if (!roles.contains(Role.MANAGER) && !roles.contains(Role.ADMIN)) {
                throw new AppException(ProviderErrorCode.ATTACHMENT_NOT_FOUND);
            }
        }

        FileContent content = fileService.readContent(fileId);
        if (content == null || content.purpose() != FilePurpose.PROVIDER_APPLICATION) {
            throw new AppException(ProviderErrorCode.ATTACHMENT_NOT_FOUND);
        }
        return content;
    }

    /** 내 최신 신청 — 반려 후 재신청하면 새 행이 최신이 된다. 없으면 P001. */
    public ProviderApplication getMyLatest(Long userId) {
        return applicationRepository.findLatestByUserId(userId)
            .orElseThrow(() -> new AppException(ProviderErrorCode.APPLICATION_NOT_FOUND));
    }

    /** 관리자 목록 — status가 null이면 전체, 신청 최신순(id desc) 고정. */
    public Page<ProviderApplication> getPage(ApplicationStatus statusOrNull, int page, int size) {
        PageRequest pageable = PageRequest.of(
            Math.max(page, 0),
            Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
            Sort.by(Sort.Direction.DESC, "id")
        );
        return applicationRepository.findPage(statusOrNull, pageable);
    }

    public ProviderApplication getById(Long applicationId) {
        return applicationRepository.findById(applicationId)
            .orElseThrow(() -> new AppException(ProviderErrorCode.APPLICATION_NOT_FOUND));
    }

    /**
     * 승인 — 신청 상태 전이와 신청자 PROVIDER 부여를 한 트랜잭션으로 묶는다(dirty checking).
     * 두 관리자가 동시에 승인해도 grantRole은 멱등이고 status 최종값이 같아 락 없이 무해하다.
     * 승인 즉시 PROVIDER API 사용 가능 — 인가 가드가 매 요청 역할을 DB 조회하므로 재로그인 불필요.
     */
    @Transactional
    public void approve(Long applicationId, Long adminUserId) {
        ProviderApplication application = getById(applicationId);
        User applicant = userRepository.findById(application.getUserId())
            .filter(user -> !user.isDeleted())
            .orElseThrow(() -> new AppException(ProviderErrorCode.APPLICANT_NOT_AVAILABLE));

        // 같은 번호의 대기 건이 동시에 접수됐을 수 있다 — 먼저 승인된 쪽이 번호를 점유한다(P011).
        // 대기 건끼리는 서로 막지 않도록 활동 중(APPROVED) 점유만 본다.
        requireBusinessNumberAvailable(
            applicant.getId(), application.getBusinessRegistrationNumber(),
            List.of(ApplicationStatus.APPROVED));

        application.approve(adminUserId);
        applicant.grantRole(Role.PROVIDER);
    }

    /** 반려 — 사유를 남긴다. 반려된 신청자는 새 신청으로 재신청할 수 있다. */
    @Transactional
    public void reject(Long applicationId, Long adminUserId, String reason) {
        getById(applicationId).reject(adminUserId, reason);
    }

    /** 표시용 loginId 배치 조회 — 컨트롤러의 응답 조립용(행당 쿼리 금지). */
    public Map<Long, String> loginIdsOf(Collection<Long> userIds) {
        return userAdminQueryRepository.findLoginIdsByUserIds(userIds);
    }

    public long countByStatus(ApplicationStatus status) {
        return applicationRepository.countByStatus(status);
    }

    public long countAll() {
        return applicationRepository.count();
    }

    private User requireActiveUser(Long userId) {
        return userRepository.findById(userId)
            .filter(user -> !user.isDeleted())
            .orElseThrow(() -> new AppException(UserErrorCode.UNAUTHORIZED));
    }

    /** 승격 실패(만료·타인 파일·용도 불일치 — F001)는 신청 맥락의 P014로 바꿔 내보낸다. */
    private Long promoteAttachment(Long tempFileId, Long userId) {
        try {
            return fileService.promote(tempFileId, userId, FilePurpose.PROVIDER_APPLICATION);
        } catch (AppException e) {
            if (e.getErrorCode() == FileErrorCode.TEMP_FILE_NOT_FOUND) {
                throw new AppException(ProviderErrorCode.ATTACHMENT_INVALID);
            }
            throw e;
        }
    }

    /** 신청서 첨부 파일 id 묶음 — 내용은 보호 엔드포인트(readAttachment)로만 내려간다. */
    public record Attachments(Long licenseFileId, List<Long> photoFileIds) {
    }

}
