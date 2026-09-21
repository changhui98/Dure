package com.allme.back.provider.domain.entity;

import com.allme.back.global.entity.BaseEntity;
import com.allme.back.global.exception.AppException;
import com.allme.back.provider.domain.ApplicationStatus;
import com.allme.back.provider.domain.ProviderErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 업체 등록 신청 — 개인회원(USER)이 제출하고 매니저/관리자가 승인·반려한다.
 * 승인 시 신청자에게 PROVIDER 역할이 부여된다(ProviderApplicationService.approve).
 * - 신청자는 user 도메인 관례대로 JPA 연관 없이 userId(Long)로만 참조한다(DB FK 없음).
 * - 반려 이력은 행으로 보존하고 재신청은 새 행으로 만든다 — 그래서 유니크 제약이 없고,
 *   "PENDING 중복 1건 방지"는 서비스의 existsByUserIdAndStatus 가드가 담당한다
 *   (partial unique index는 ddl-auto: update 체제에서 표현 불가).
 * - 사업자번호·대표자명·개업일자는 국세청 진위확인을 통과한 값(VerifiedBusiness)만 저장한다.
 *   같은 번호의 중복 신청 방지도 유니크 제약이 아니라 서비스 가드다(재신청이 새 행이라 같은 이유).
 * - representativeName은 사업자등록 공시 정보라 contactPhone처럼 평문 저장하되 공개 API에는 내리지 않는다.
 * - 사업장 주소는 선택 — 우편번호·도로명은 둘 다 있거나 둘 다 없어야 하고(P015), 상세주소는 주소가 있을 때만.
 * - 진위확인·주소 컬럼은 기능 도입 전 행과 시드 호환을 위해 DB nullable, 신규 신청의 필수성은 create가 강제한다.
 * - contactPhone은 고객 노출 전제의 업무 연락처라 평문 저장(본인인증 개인정보인 users.phone_number와 성격이 다름).
 * - 상태 전이(PENDING → APPROVED/REJECTED)는 엔티티 메서드가 불변식으로 보장한다.
 */
@Entity
@Table(
    name = "provider_applications",
    indexes = {
        @Index(name = "idx_provider_applications_status_id", columnList = "status, id"),
        @Index(name = "idx_provider_applications_user_id", columnList = "user_id"),
        @Index(name = "idx_provider_applications_brn", columnList = "business_registration_number")
    }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProviderApplication extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "business_name", nullable = false, length = 100)
    private String businessName;

    /** 하이픈 제거·숫자 10자리로 정규화해 저장 */
    @Column(name = "business_registration_number", nullable = false, length = 10)
    private String businessRegistrationNumber;

    /** 사업자등록증상 대표자명 — 국세청 진위확인에 쓴 값 그대로 */
    @Column(name = "representative_name", length = 50)
    private String representativeName;

    /** 사업자등록증상 개업일자 */
    @Column(name = "opening_date")
    private LocalDate openingDate;

    @Column(nullable = false, length = 1000)
    private String introduction;

    @Column(name = "contact_phone", nullable = false, length = 20)
    private String contactPhone;

    @Column(name = "zip_code", length = 5)
    private String zipCode;

    @Column(name = "road_address", length = 200)
    private String roadAddress;

    @Column(name = "address_detail", length = 100)
    private String addressDetail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    /** 승인/반려를 처리한 매니저·관리자 user id */
    @Column(name = "processed_by_user_id")
    private Long processedByUserId;

    /** 심사 처리 시각 — lastModifiedDate와 달리 승인/반려 순간만 기록한다 */
    @Column(name = "processed_date")
    private LocalDateTime processedDate;

    private ProviderApplication(
        Long userId, String businessName, String businessRegistrationNumber,
        String representativeName, LocalDate openingDate, String introduction, String contactPhone,
        String zipCode, String roadAddress, String addressDetail
    ) {
        this.userId = userId;
        this.businessName = businessName;
        this.businessRegistrationNumber = businessRegistrationNumber;
        this.representativeName = representativeName;
        this.openingDate = openingDate;
        this.introduction = introduction;
        this.contactPhone = contactPhone;
        this.zipCode = zipCode;
        this.roadAddress = roadAddress;
        this.addressDetail = addressDetail;
        this.status = ApplicationStatus.PENDING;
    }

    public static ProviderApplication create(
        Long userId, String businessName, String businessRegistrationNumber,
        String representativeName, LocalDate openingDate, String introduction, String contactPhone,
        String zipCode, String roadAddress, String addressDetail
    ) {
        String normalizedName = normalizeBlank(representativeName);
        if (normalizedName == null || openingDate == null) {
            throw new AppException(ProviderErrorCode.BUSINESS_NOT_VERIFIED);
        }
        String normalizedZip = normalizeBlank(zipCode);
        String normalizedRoad = normalizeBlank(roadAddress);
        String normalizedDetail = normalizeBlank(addressDetail);
        boolean hasAddress = normalizedZip != null && normalizedRoad != null;
        if ((normalizedZip == null) != (normalizedRoad == null) || (!hasAddress && normalizedDetail != null)) {
            throw new AppException(ProviderErrorCode.ADDRESS_INVALID);
        }
        return new ProviderApplication(
            userId, businessName, businessRegistrationNumber, normalizedName, openingDate,
            introduction, contactPhone, normalizedZip, normalizedRoad, normalizedDetail);
    }

    private static String normalizeBlank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public void approve(Long adminUserId) {
        requirePending();
        this.status = ApplicationStatus.APPROVED;
        markProcessed(adminUserId);
    }

    public void reject(Long adminUserId, String reason) {
        requirePending();
        this.status = ApplicationStatus.REJECTED;
        this.rejectReason = reason;
        markProcessed(adminUserId);
    }

    private void requirePending() {
        if (this.status != ApplicationStatus.PENDING) {
            throw new AppException(ProviderErrorCode.APPLICATION_ALREADY_PROCESSED);
        }
    }

    private void markProcessed(Long adminUserId) {
        this.processedByUserId = adminUserId;
        this.processedDate = LocalDateTime.now(KST_CLOCK);
    }

}
