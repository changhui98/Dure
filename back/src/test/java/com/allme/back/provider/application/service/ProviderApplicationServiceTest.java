package com.allme.back.provider.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.allme.back.file.FileTestStubs.InMemoryUploadFileRepository;
import com.allme.back.file.FileTestStubs.InMemoryUploadTempFileRepository;
import com.allme.back.file.FileTestStubs.RecordingFileStorage;
import com.allme.back.file.application.service.FileService;
import com.allme.back.file.domain.FilePurpose;
import com.allme.back.file.domain.entity.UploadTempFile;
import com.allme.back.global.exception.AppException;
import com.allme.back.global.exception.ErrorCode;
import com.allme.back.provider.application.service.ProviderApplicationService.Attachments;
import com.allme.back.provider.domain.ApplicationStatus;
import com.allme.back.provider.domain.ProviderErrorCode;
import com.allme.back.provider.domain.entity.ProviderApplication;
import com.allme.back.provider.domain.entity.ProviderApplicationAttachment;
import com.allme.back.provider.domain.repository.ProviderApplicationAttachmentRepository;
import com.allme.back.provider.domain.repository.ProviderApplicationRepository;
import com.allme.back.user.domain.AdminUserRow;
import com.allme.back.user.domain.Role;
import com.allme.back.user.domain.entity.User;
import com.allme.back.user.domain.repository.UserAdminQueryRepository;
import com.allme.back.user.domain.repository.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class ProviderApplicationServiceTest {

    private static final long APPLICANT = 1L;
    private static final long OTHER = 2L;
    private static final long MANAGER = 3L;
    private static final String NUMBER = "1234567890";
    private static final VerifiedBusiness BUSINESS =
        new VerifiedBusiness(NUMBER, "홍길동", LocalDate.of(2020, 1, 1));

    private final Map<Long, User> users = new HashMap<>();
    private final List<ProviderApplication> applications = new ArrayList<>();
    private final List<ProviderApplicationAttachment> attachments = new ArrayList<>();
    private RecordingFileStorage storage;
    private FileService fileService;
    private ProviderApplicationService service;

    @BeforeEach
    void setUp() {
        storage = new RecordingFileStorage();
        fileService = new FileService(
            new InMemoryUploadFileRepository(), new InMemoryUploadTempFileRepository(),
            storage, Clock.system(ZoneId.of("Asia/Seoul")));
        service = new ProviderApplicationService(
            new InMemoryApplications(), new InMemoryAttachments(), fileService, new Users(), new UserRoles());

        addUser(APPLICANT, Role.USER);
        addUser(OTHER, Role.USER);
        addUser(MANAGER, Role.USER, Role.MANAGER);
    }

    @Test
    @DisplayName("제출하면 검증된 사업자 정보로 저장하고 등록증 1장 + 사진을 순서대로 승격한다")
    void submit_success() {
        Long license = upload(APPLICANT);
        Long photo1 = upload(APPLICANT);
        Long photo2 = upload(APPLICANT);

        ProviderApplication saved = service.submit(
            APPLICANT, command(license, List.of(photo1, photo2, photo1, license)), BUSINESS);

        assertThat(saved.getStatus()).isEqualTo(ApplicationStatus.PENDING);
        assertThat(saved.getBusinessRegistrationNumber()).isEqualTo(NUMBER);
        assertThat(saved.getRepresentativeName()).isEqualTo("홍길동");
        assertThat(saved.getZipCode()).isEqualTo("06236");

        // 중복 id와 등록증으로 쓴 파일은 사진에서 빠진다
        Attachments result = service.attachmentsOf(saved.getId());
        assertThat(result.licenseFileId()).isNotNull();
        assertThat(result.photoFileIds()).hasSize(2).doesNotContain(result.licenseFileId());
    }

    @Test
    @DisplayName("이미 업체면 P003, 심사 대기 건이 있으면 P002")
    void submit_guards() {
        users.get(APPLICANT).grantRole(Role.PROVIDER);
        assertCode(() -> service.submit(APPLICANT, command(upload(APPLICANT), null), BUSINESS),
            ProviderErrorCode.ALREADY_PROVIDER);

        service.submit(OTHER, command(upload(OTHER), null), new VerifiedBusiness("9999999999", "김", LocalDate.now()));
        assertCode(() -> service.submit(OTHER, command(upload(OTHER), null), BUSINESS),
            ProviderErrorCode.APPLICATION_ALREADY_PENDING);
    }

    @Test
    @DisplayName("다른 회원이 같은 번호로 심사 대기 중이면 P011 — 그 회원이 탈퇴(역할 없음)했으면 통과")
    void submit_duplicatePending() {
        service.submit(OTHER, command(upload(OTHER), null), BUSINESS);

        assertCode(() -> service.submit(APPLICANT, command(upload(APPLICANT), null), BUSINESS),
            ProviderErrorCode.BUSINESS_NUMBER_IN_USE);

        Set.copyOf(users.get(OTHER).getRoles()).forEach(users.get(OTHER)::revokeRole);
        assertThatCode(() -> service.submit(APPLICANT, command(upload(APPLICANT), null), BUSINESS))
            .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("다른 회원이 같은 번호로 활동 중이면 P011 — 자격 해제되면 통과")
    void submit_duplicateApproved() {
        ProviderApplication others = service.submit(OTHER, command(upload(OTHER), null), BUSINESS);
        service.approve(others.getId(), MANAGER);

        assertCode(() -> service.requireBusinessNumberAvailable(APPLICANT, NUMBER),
            ProviderErrorCode.BUSINESS_NUMBER_IN_USE);

        users.get(OTHER).revokeRole(Role.PROVIDER);
        assertThatCode(() -> service.requireBusinessNumberAvailable(APPLICANT, NUMBER))
            .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("본인의 반려 건은 점유가 아니다 — 같은 번호로 재신청할 수 있다")
    void submit_reapplyAfterReject() {
        ProviderApplication first = service.submit(APPLICANT, command(upload(APPLICANT), null), BUSINESS);
        service.reject(first.getId(), MANAGER, "서류 불명확");

        assertThatCode(() -> service.submit(APPLICANT, command(upload(APPLICANT), null), BUSINESS))
            .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("같은 번호의 대기 건이 둘이면 먼저 승인된 쪽만 통과하고 나머지 승인은 P011")
    void approve_duplicateRace() {
        ProviderApplication mine = service.submit(APPLICANT, command(upload(APPLICANT), null), BUSINESS);
        // 동시 제출 경합을 흉내 — 가드를 거치지 않고 같은 번호의 대기 건을 하나 더 만든다
        ProviderApplication raced = new InMemoryApplications().save(ProviderApplication.create(
            OTHER, "다른업체", NUMBER, "홍길동", LocalDate.of(2020, 1, 1), "소개", "01000000000",
            null, null, null));

        service.approve(mine.getId(), MANAGER);

        assertCode(() -> service.approve(raced.getId(), MANAGER), ProviderErrorCode.BUSINESS_NUMBER_IN_USE);
    }

    @Test
    @DisplayName("등록증이 없으면 P012, 사진이 5장을 넘으면 P013")
    void submit_attachmentCount() {
        assertCode(() -> service.submit(APPLICANT, command(null, null), BUSINESS),
            ProviderErrorCode.LICENSE_REQUIRED);

        List<Long> photos = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            photos.add(upload(APPLICANT));
        }
        assertCode(() -> service.submit(APPLICANT, command(upload(APPLICANT), photos), BUSINESS),
            ProviderErrorCode.PHOTO_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("타인의 임시 파일·다른 용도의 임시 파일은 P014")
    void submit_attachmentInvalid() {
        assertCode(() -> service.submit(APPLICANT, command(upload(OTHER), null), BUSINESS),
            ProviderErrorCode.ATTACHMENT_INVALID);

        // 인메모리 저장소는 롤백이 없어 위 실패가 대기 건을 남긴다 — 두 번째 경우는 다른 회원·번호로 본다
        UploadTempFile profile = fileService.createTemp(FilePurpose.PROFILE, "a.jpg", 1, "jpg", OTHER);
        VerifiedBusiness another = new VerifiedBusiness("9999999999", "김철수", LocalDate.of(2021, 3, 1));
        assertCode(() -> service.submit(OTHER, command(profile.getId(), null), another),
            ProviderErrorCode.ATTACHMENT_INVALID);
    }

    @Test
    @DisplayName("이미지가 아닌 확장자·빈 파일 업로드는 P014")
    void uploadAttachment_invalid() {
        assertCode(() -> service.uploadAttachment(APPLICANT, new byte[] {1}, "pdf", "a.pdf"),
            ProviderErrorCode.ATTACHMENT_INVALID);
        assertCode(() -> service.uploadAttachment(APPLICANT, new byte[0], "jpg", "a.jpg"),
            ProviderErrorCode.ATTACHMENT_INVALID);
    }

    @Test
    @DisplayName("첨부 열람은 신청자 본인과 매니저·관리자만 — 그 외는 존재를 숨겨 P016")
    void readAttachment_authorization() {
        ProviderApplication saved = service.submit(APPLICANT, command(upload(APPLICANT), null), BUSINESS);
        Long licenseFileId = service.attachmentsOf(saved.getId()).licenseFileId();

        assertThat(service.readAttachment(licenseFileId, APPLICANT).content()).containsExactly(7);
        assertThat(service.readAttachment(licenseFileId, MANAGER).extension()).isEqualTo("jpg");
        assertCode(() -> service.readAttachment(licenseFileId, OTHER), ProviderErrorCode.ATTACHMENT_NOT_FOUND);
        assertCode(() -> service.readAttachment(999L, APPLICANT), ProviderErrorCode.ATTACHMENT_NOT_FOUND);
    }

    private Long upload(long userId) {
        return service.uploadAttachment(userId, new byte[] {7}, "JPG", "license.JPG").getId();
    }

    private static ProviderApplicationSubmitCommand command(Long licenseTempFileId, List<Long> photoTempFileIds) {
        return new ProviderApplicationSubmitCommand(
            "클린하우스", "소개", "01000000000", "06236", "서울 강남구 테헤란로 1", "2층",
            licenseTempFileId, photoTempFileIds);
    }

    private static void assertCode(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
            .isInstanceOf(AppException.class)
            .extracting(e -> ((AppException) e).getErrorCode())
            .isEqualTo(expected);
    }

    private void addUser(long id, Role... roles) {
        User user = User.create(
            "user" + id, "encoded", "이름" + id, "닉네임" + id, "ci" + id, "hash" + id, null, "01012345678", false);
        ReflectionTestUtils.setField(user, "id", id);
        for (Role role : roles) {
            user.grantRole(role);
        }
        users.put(id, user);
    }

    private class InMemoryApplications implements ProviderApplicationRepository {

        @Override
        public ProviderApplication save(ProviderApplication application) {
            if (application.getId() == null) {
                ReflectionTestUtils.setField(application, "id", (long) applications.size() + 1);
                applications.add(application);
            }
            return application;
        }

        @Override
        public Optional<ProviderApplication> findById(Long id) {
            return applications.stream().filter(a -> a.getId().equals(id)).findFirst();
        }

        @Override
        public Optional<ProviderApplication> findLatestByUserId(Long userId) {
            return applications.stream().filter(a -> a.getUserId().equals(userId))
                .max(Comparator.comparing(ProviderApplication::getId));
        }

        @Override
        public boolean existsByUserIdAndStatus(Long userId, ApplicationStatus status) {
            return applications.stream()
                .anyMatch(a -> a.getUserId().equals(userId) && a.getStatus() == status);
        }

        @Override
        public Optional<ProviderApplication> findLatestApprovedByUserId(Long userId) {
            return findApprovedByUserIds(List.of(userId)).stream().findFirst();
        }

        @Override
        public List<ProviderApplication> findApprovedByUserIds(Collection<Long> userIds) {
            return applications.stream()
                .filter(a -> userIds.contains(a.getUserId()) && a.getStatus() == ApplicationStatus.APPROVED)
                .sorted(Comparator.comparing(ProviderApplication::getId).reversed())
                .toList();
        }

        @Override
        public List<ProviderApplication> findOthersByBusinessNumber(
            String businessRegistrationNumber, Long excludeUserId, Collection<ApplicationStatus> statuses
        ) {
            return applications.stream()
                .filter(a -> a.getBusinessRegistrationNumber().equals(businessRegistrationNumber))
                .filter(a -> !a.getUserId().equals(excludeUserId))
                .filter(a -> statuses.contains(a.getStatus()))
                .toList();
        }

        @Override
        public Page<ProviderApplication> findPage(ApplicationStatus statusOrNull, Pageable pageable) {
            return Page.empty();
        }

        @Override
        public long countByStatus(ApplicationStatus status) {
            return 0;
        }

        @Override
        public long count() {
            return applications.size();
        }

    }

    private class InMemoryAttachments implements ProviderApplicationAttachmentRepository {

        @Override
        public List<ProviderApplicationAttachment> saveAll(List<ProviderApplicationAttachment> saved) {
            attachments.addAll(saved);
            return saved;
        }

        @Override
        public List<ProviderApplicationAttachment> findAllByApplicationId(Long applicationId) {
            return attachments.stream()
                .filter(a -> a.getApplicationId().equals(applicationId))
                .sorted(Comparator.comparingInt(ProviderApplicationAttachment::getSortOrder))
                .toList();
        }

        @Override
        public Optional<ProviderApplicationAttachment> findByFileId(Long fileId) {
            return attachments.stream().filter(a -> a.getFileId().equals(fileId)).findFirst();
        }

    }

    private class Users implements UserRepository {

        @Override public boolean existsByLoginId(String loginId) { return false; }
        @Override public boolean existsByCiHash(String ciHash) { return false; }
        @Override public boolean existsByNickname(String nickname) { return false; }
        @Override public List<User> findAllWithoutNickname() { return List.of(); }
        @Override public Optional<User> findById(Long id) { return Optional.ofNullable(users.get(id)); }
        @Override public Optional<User> findByLoginId(String loginId) { return Optional.empty(); }
        @Override public User save(User user) { return user; }

    }

    private class UserRoles implements UserAdminQueryRepository {

        @Override public Map<Long, String> findLoginIdsByUserIds(Collection<Long> userIds) { return Map.of(); }
        @Override public Page<AdminUserRow> search(String k, Role r, Pageable pageable) { return Page.empty(); }
        @Override public long countActive() { return 0; }
        @Override public long countByRole(Role role) { return 0; }

        @Override
        public Map<Long, Set<Role>> findRolesByUserIds(Collection<Long> userIds) {
            Map<Long, Set<Role>> result = new HashMap<>();
            for (Long userId : userIds) {
                User user = users.get(userId);
                if (user != null && !user.getRoles().isEmpty()) {
                    result.put(userId, Set.copyOf(user.getRoles()));
                }
            }
            return result;
        }

    }

}
