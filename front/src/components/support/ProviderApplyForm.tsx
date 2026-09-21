"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent } from "react";
import Checkbox from "@/components/common/Checkbox";
import DatePicker from "@/components/common/DatePicker";
import { ApiError } from "@/lib/api";
import { loadPostcode, openPostcode } from "@/lib/daum-postcode";
import { formatDate, formatDateTime } from "@/lib/format";
import { currentPath, loginHref } from "@/lib/login-redirect";
import {
  APPLY_MAX_PHOTOS,
  BUSINESS_RECHECK_CODES,
  fetchMyProviderApplication,
  formatBusinessAddress,
  formatBusinessNumber,
  submitProviderApplication,
  uploadProviderApplicationImage,
  verifyBusiness,
  type MyProviderApplication,
} from "@/lib/provider-applications";
import { ATTACHMENT_ACCEPT, ATTACHMENT_MAX_BYTES } from "@/lib/service-requests";
import { useMe } from "@/lib/use-me";
import { hasRole } from "@/lib/user";

const INTRO_MAX = 1000;

/** 첨부 한 장 — 미리보기는 고른 파일의 object URL(보호 용도라 서버가 임시 파일을 내려주지 않는다) */
type Attachment = { tempFileId: number; previewUrl: string };

/**
 * 업체 등록 신청서 — 로그인 필수(비로그인은 /login?redirect=로, InquiryForm과 같은 방식).
 * 상태 분기: 이미 업체(PROVIDER 역할) → 업체 모드 안내 / 최신 신청 PENDING → 심사 중 안내 /
 * REJECTED → 반려 사유 + 이전 내용이 채워진 재신청 폼 / 이력 없음·자격 해제 후(APPROVED인데 역할 없음) → 빈 폼.
 * 사업자번호·대표자명·개업일자는 국세청 진위확인을 통과해야 제출할 수 있고(값을 고치면 다시 확인),
 * 사업자등록증 사본 1장은 필수, 업체 사진(최대 5장)과 사업장 주소는 선택이다.
 * 재신청은 텍스트·주소만 프리필한다 — 서류는 다시 첨부하고 진위확인도 다시 받는다.
 * 폼 필드는 inquiry-form, 상태 카드는 apply-status 블록. 스타일: styles/pages/support.css
 */
export default function ProviderApplyForm() {
  const router = useRouter();
  const { status, me, retry } = useMe();
  // undefined = 불러오는 중, null = 신청 이력 없음
  const [application, setApplication] = useState<MyProviderApplication | null | undefined>(undefined);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [loadAttempt, setLoadAttempt] = useState(0);

  const [businessName, setBusinessName] = useState("");
  const [businessNumber, setBusinessNumber] = useState("");
  const [representativeName, setRepresentativeName] = useState("");
  const [openingDate, setOpeningDate] = useState("");
  const [contactPhone, setContactPhone] = useState("");
  const [introduction, setIntroduction] = useState("");

  // 진위확인 — 번호·대표자명·개업일자 중 하나라도 바뀌면 무효
  const [verified, setVerified] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [verifyError, setVerifyError] = useState<string | null>(null);

  const [hasOffice, setHasOffice] = useState(false);
  const [zipCode, setZipCode] = useState("");
  const [roadAddress, setRoadAddress] = useState("");
  const [addressDetail, setAddressDetail] = useState("");
  const [addressError, setAddressError] = useState<string | null>(null);

  const [license, setLicense] = useState<Attachment | null>(null);
  const [photos, setPhotos] = useState<Attachment[]>([]);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);

  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const isProvider = hasRole(me, "PROVIDER");
  const busy = submitting || uploading || verifying;
  const today = todayKey();

  // 언마운트 때 남은 미리보기 object URL 해제
  const previewUrlsRef = useRef<string[]>([]);
  useEffect(() => {
    const urls = previewUrlsRef.current;
    return () => urls.forEach((url) => URL.revokeObjectURL(url));
  }, []);

  useEffect(() => {
    if (status === "ready" && !me) {
      router.replace(loginHref(currentPath()));
    }
  }, [status, me, router]);

  useEffect(() => {
    if (!me || isProvider) return;
    let cancelled = false;
    fetchMyProviderApplication()
      .then((latest) => {
        if (cancelled) return;
        setApplication(latest);
        // 반려된 신청은 고쳐서 다시 낼 수 있게 이전 내용을 채워둔다(서류·진위확인은 다시)
        if (latest?.status === "REJECTED") {
          setBusinessName(latest.businessName);
          setBusinessNumber(formatBusinessNumber(latest.businessRegistrationNumber));
          setRepresentativeName(latest.representativeName ?? "");
          setOpeningDate(latest.openingDate ?? "");
          setContactPhone(latest.contactPhone);
          setIntroduction(latest.introduction);
          if (latest.zipCode && latest.roadAddress) {
            setHasOffice(true);
            setZipCode(latest.zipCode);
            setRoadAddress(latest.roadAddress);
            setAddressDetail(latest.addressDetail ?? "");
            void loadPostcode().catch(() => undefined);
          }
        }
      })
      .catch((e: Error) => {
        if (!cancelled) setLoadError(e.message);
      });
    return () => {
      cancelled = true;
    };
  }, [me, isProvider, loadAttempt]);

  /** 진위확인 대상 값이 바뀌면 확인 결과를 버린다 */
  const invalidateVerification = () => {
    setVerified(false);
    setVerifyError(null);
  };

  const handleVerify = async () => {
    if (busy) return;
    const error = validateBusiness({ businessNumber, representativeName, openingDate });
    if (error) {
      setVerifyError(error);
      return;
    }
    setVerifying(true);
    setVerifyError(null);
    try {
      await verifyBusiness({
        businessRegistrationNumber: businessNumber,
        representativeName: representativeName.trim(),
        openingDate,
      });
      setVerified(true);
    } catch (err) {
      setVerifyError(err instanceof Error ? err.message : "사업자 진위확인에 실패했습니다.");
    } finally {
      setVerifying(false);
    }
  };

  const handleOfficeToggle = (checked: boolean) => {
    setHasOffice(checked);
    setAddressError(null);
    if (checked) {
      // 버튼 클릭에서 팝업을 동기적으로 열 수 있게 미리 받아 둔다(팝업 차단 회피)
      void loadPostcode().catch(() => undefined);
    } else {
      setZipCode("");
      setRoadAddress("");
      setAddressDetail("");
    }
  };

  const handleAddressSearch = () => {
    setAddressError(null);
    const opened = openPostcode((result) => {
      setZipCode(result.zipCode);
      setRoadAddress(result.roadAddress);
    });
    if (!opened) {
      setAddressError("주소 검색을 준비하고 있어요. 잠시 후 다시 눌러주세요.");
      void loadPostcode().catch((e: Error) => setAddressError(e.message));
    }
  };

  /** 고른 파일을 순서대로 임시 업로드한다 — remaining을 넘는 파일은 버린다 */
  const uploadFiles = async (
    files: FileList | null,
    remaining: number,
    onUploaded: (attachment: Attachment) => void,
  ) => {
    if (!files || files.length === 0 || uploading) return;
    setUploadError(null);
    const selected = Array.from(files);
    if (selected.length > remaining) {
      setUploadError(`사진은 최대 ${APPLY_MAX_PHOTOS}장까지 첨부할 수 있어요.`);
    }
    const batch = selected.slice(0, Math.max(remaining, 0));
    if (batch.length === 0) return;
    if (batch.some((file) => file.size > ATTACHMENT_MAX_BYTES)) {
      setUploadError("파일 한 장의 크기는 5MB 이하여야 해요.");
      return;
    }
    setUploading(true);
    try {
      for (const file of batch) {
        const { tempFileId } = await uploadProviderApplicationImage(file);
        const previewUrl = URL.createObjectURL(file);
        previewUrlsRef.current.push(previewUrl);
        onUploaded({ tempFileId, previewUrl });
      }
    } catch (err) {
      setUploadError(err instanceof Error ? err.message : "파일 업로드에 실패했습니다.");
    } finally {
      setUploading(false);
    }
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (busy) return;
    const error =
      validate({ businessName, contactPhone, introduction }) ??
      validateBusiness({ businessNumber, representativeName, openingDate }) ??
      (!verified ? "사업자 진위확인을 먼저 해주세요." : null) ??
      (hasOffice && (!zipCode || !roadAddress) ? "사업장 주소를 검색해 입력해주세요." : null) ??
      (!license ? "사업자등록증 사본을 첨부해주세요." : null);
    if (error || !license) {
      setSubmitError(error);
      return;
    }
    setSubmitting(true);
    setSubmitError(null);
    try {
      const created = await submitProviderApplication({
        businessName: businessName.trim(),
        businessRegistrationNumber: businessNumber,
        representativeName: representativeName.trim(),
        openingDate,
        introduction: introduction.trim(),
        contactPhone: contactPhone.trim(),
        zipCode: hasOffice ? zipCode : null,
        roadAddress: hasOffice ? roadAddress : null,
        addressDetail: hasOffice && addressDetail.trim() ? addressDetail.trim() : null,
        licenseTempFileId: license.tempFileId,
        photoTempFileIds: photos.map((photo) => photo.tempFileId),
      });
      setApplication(created);
      window.scrollTo({ top: 0 });
    } catch (err) {
      // 서버의 재확인에서 걸린 경우 — 값을 고쳐 다시 확인받게 한다
      if (err instanceof ApiError && err.code && BUSINESS_RECHECK_CODES.includes(err.code)) {
        setVerified(false);
      }
      setSubmitError(err instanceof Error ? err.message : "업체 신청에 실패했습니다.");
    } finally {
      setSubmitting(false);
    }
  };

  if (status === "error" || loadError) {
    return (
      <div className="inquiry-form">
        <p className="inquiry-form__error">
          {loadError ?? "서버에 연결할 수 없어요. 잠시 후 다시 시도해주세요."}
        </p>
        <div className="inquiry-form__actions">
          <button
            type="button"
            onClick={() => {
              if (status === "error") {
                retry();
              } else {
                setLoadError(null);
                setLoadAttempt((n) => n + 1);
              }
            }}
            className="btn btn--outline inquiry-form__btn"
          >
            다시 시도
          </button>
        </div>
      </div>
    );
  }
  // 세션 확인 중이거나 로그인 페이지로 이동 대기
  if (!me) return <p className="board-page__empty">불러오는 중…</p>;

  if (isProvider) {
    return (
      <section className="apply-status apply-status--approved">
        <h2 className="apply-status__title">이미 업체 회원이에요</h2>
        <p className="apply-status__desc">
          마이페이지 업체 모드에서 서비스를 등록하고 받은 요청에 제안을 보낼 수 있어요.
        </p>
        <div className="apply-status__actions">
          <Link href="/mypage/biz" className="btn btn--primary inquiry-form__btn">
            업체 모드로 가기
          </Link>
        </div>
      </section>
    );
  }

  if (application === undefined) return <p className="board-page__empty">불러오는 중…</p>;

  if (application?.status === "PENDING") {
    const address = formatBusinessAddress(application);
    return (
      <section className="apply-status apply-status--pending">
        <h2 className="apply-status__title">신청서를 심사하고 있어요</h2>
        <p className="apply-status__desc">
          담당자가 확인 후 승인해드려요. 승인되면 다시 로그인하지 않아도 바로 업체 모드를 쓸 수 있어요.
        </p>
        <dl className="apply-status__rows">
          <div className="apply-status__row">
            <dt>업체명</dt>
            <dd>{application.businessName}</dd>
          </div>
          <div className="apply-status__row">
            <dt>사업자등록번호</dt>
            <dd>{formatBusinessNumber(application.businessRegistrationNumber)}</dd>
          </div>
          {application.representativeName && (
            <div className="apply-status__row">
              <dt>대표자명</dt>
              <dd>{application.representativeName}</dd>
            </div>
          )}
          {application.openingDate && (
            <div className="apply-status__row">
              <dt>개업일자</dt>
              <dd>{formatDate(application.openingDate)}</dd>
            </div>
          )}
          <div className="apply-status__row">
            <dt>연락처</dt>
            <dd>{application.contactPhone}</dd>
          </div>
          {address && (
            <div className="apply-status__row">
              <dt>사업장 주소</dt>
              <dd>{address}</dd>
            </div>
          )}
          <div className="apply-status__row">
            <dt>첨부</dt>
            <dd>
              사업자등록증 {application.licenseFileId ? "1장" : "없음"}
              {application.photoFileIds.length > 0 && ` · 사진 ${application.photoFileIds.length}장`}
            </dd>
          </div>
          <div className="apply-status__row">
            <dt>신청일</dt>
            <dd>{formatDateTime(application.createdDate)}</dd>
          </div>
        </dl>
        <div className="apply-status__actions">
          <Link href="/support" className="btn btn--outline inquiry-form__btn">
            고객지원으로
          </Link>
        </div>
      </section>
    );
  }

  return (
    <>
      {application?.status === "REJECTED" && (
        <section className="apply-status apply-status--rejected">
          <h2 className="apply-status__title">이전 신청이 반려됐어요</h2>
          <p className="apply-status__desc">
            {application.rejectReason ?? "반려 사유가 기록되지 않았어요."}
          </p>
          <p className="apply-status__hint">
            아래 내용을 고쳐 다시 신청할 수 있어요. 서류와 사진은 다시 첨부해주세요.
          </p>
        </section>
      )}

      <form onSubmit={handleSubmit} className="inquiry-form" noValidate>
        <div className="inquiry-form__field">
          <label htmlFor="apply-business-name" className="inquiry-form__label">
            업체명
          </label>
          <input
            id="apply-business-name"
            type="text"
            value={businessName}
            onChange={(e) => setBusinessName(e.target.value)}
            maxLength={100}
            placeholder="예) 올미클린"
            disabled={submitting}
            className="inquiry-form__input"
          />
        </div>

        <div className="inquiry-form__field">
          <label htmlFor="apply-business-number" className="inquiry-form__label">
            사업자등록번호
          </label>
          <input
            id="apply-business-number"
            type="text"
            inputMode="numeric"
            value={businessNumber}
            onChange={(e) => {
              setBusinessNumber(formatBusinessNumber(e.target.value));
              invalidateVerification();
            }}
            placeholder="000-00-00000"
            disabled={submitting || verifying}
            className="inquiry-form__input"
          />
        </div>

        <div className="inquiry-form__row">
          <div className="inquiry-form__field">
            <label htmlFor="apply-representative-name" className="inquiry-form__label">
              대표자명
            </label>
            <input
              id="apply-representative-name"
              type="text"
              value={representativeName}
              onChange={(e) => {
                setRepresentativeName(e.target.value);
                invalidateVerification();
              }}
              maxLength={50}
              placeholder="예) 홍길동"
              disabled={submitting || verifying}
              className="inquiry-form__input"
            />
          </div>
          <div className="inquiry-form__field">
            <label htmlFor="apply-opening-date" className="inquiry-form__label">
              개업일자
            </label>
            <DatePicker
              id="apply-opening-date"
              value={openingDate}
              onChange={(value) => {
                setOpeningDate(value);
                invalidateVerification();
              }}
              max={today}
              placeholder="개업일자를 선택하세요"
              disabled={submitting || verifying}
            />
          </div>
        </div>

        <div className="inquiry-form__field">
          {verified ? (
            <div className="inquiry-form__verified" aria-live="polite">
              <CheckIcon />
              확인 완료
              <span className="inquiry-form__verified-sub">국세청 등록 정보와 일치하는 계속사업자예요</span>
            </div>
          ) : (
            <button
              type="button"
              onClick={() => void handleVerify()}
              disabled={busy}
              className="btn btn--outline inquiry-form__verify-btn"
            >
              {verifying ? "확인 중…" : "사업자 진위확인"}
            </button>
          )}
          <span className="inquiry-form__hint">
            대표자명과 개업일자는 사업자등록증에 적힌 그대로 입력해주세요. 국세청 정보와 일치해야 신청할 수 있어요.
          </span>
          {verifyError && (
            <p className="inquiry-form__error" role="alert">
              {verifyError}
            </p>
          )}
        </div>

        <div className="inquiry-form__field">
          <label htmlFor="apply-contact-phone" className="inquiry-form__label">
            연락처
          </label>
          <input
            id="apply-contact-phone"
            type="tel"
            value={contactPhone}
            onChange={(e) => setContactPhone(e.target.value.replace(/[^0-9-]/g, "").slice(0, 20))}
            placeholder="예) 010-1234-5678"
            disabled={submitting}
            className="inquiry-form__input"
          />
          <span className="inquiry-form__hint">
            심사 중 확인이 필요할 때 연락드려요. 다른 회원에게는 공개되지 않아요.
          </span>
        </div>

        <div className="inquiry-form__field">
          <span className="inquiry-form__label">
            사업장 주소 <span className="inquiry-form__optional">(선택)</span>
          </span>
          <Checkbox checked={hasOffice} onChange={handleOfficeToggle} disabled={submitting}>
            사업장(사무실·매장)이 있어요
          </Checkbox>
          {hasOffice && (
            <div className="inquiry-form__address">
              <div className="inquiry-form__inline">
                <input
                  type="text"
                  value={zipCode}
                  readOnly
                  placeholder="우편번호"
                  aria-label="우편번호"
                  className="inquiry-form__input"
                />
                <button
                  type="button"
                  onClick={handleAddressSearch}
                  disabled={submitting}
                  className="btn btn--outline inquiry-form__inline-btn"
                >
                  주소 검색
                </button>
              </div>
              <input
                type="text"
                value={roadAddress}
                readOnly
                placeholder="주소 검색으로 입력돼요"
                aria-label="도로명 주소"
                className="inquiry-form__input"
              />
              <input
                type="text"
                value={addressDetail}
                onChange={(e) => setAddressDetail(e.target.value)}
                maxLength={100}
                placeholder="상세주소 (동·호수 등)"
                aria-label="상세주소"
                disabled={submitting}
                className="inquiry-form__input"
              />
              {addressError && (
                <p className="inquiry-form__error" role="alert">
                  {addressError}
                </p>
              )}
            </div>
          )}
        </div>

        <div className="inquiry-form__field">
          <span className="inquiry-form__label">사업자등록증 사본</span>
          <AttachmentPicker
            items={license ? [license] : []}
            max={1}
            addLabel="+ 등록증 첨부"
            uploading={uploading}
            disabled={busy}
            onAdd={(files) => void uploadFiles(files, 1, setLicense)}
            onRemove={() => setLicense(null)}
          />
          <span className="inquiry-form__hint">
            jpg·png·webp, 5MB 이하. 심사 담당자만 확인하며 다른 회원에게 공개되지 않아요.
          </span>
        </div>

        <div className="inquiry-form__field">
          <span className="inquiry-form__label">
            업체·작업 사진{" "}
            <span className="inquiry-form__optional">
              (선택, {photos.length}/{APPLY_MAX_PHOTOS})
            </span>
          </span>
          <AttachmentPicker
            items={photos}
            max={APPLY_MAX_PHOTOS}
            addLabel="+ 사진 추가"
            multiple
            uploading={uploading}
            disabled={busy}
            onAdd={(files) =>
              void uploadFiles(files, APPLY_MAX_PHOTOS - photos.length, (added) =>
                setPhotos((prev) => [...prev, added]),
              )
            }
            onRemove={(tempFileId) =>
              setPhotos((prev) => prev.filter((photo) => photo.tempFileId !== tempFileId))
            }
          />
          <span className="inquiry-form__hint">사업장이나 작업 사례 사진이 있으면 심사에 도움이 돼요.</span>
          {uploadError && (
            <p className="inquiry-form__error" role="alert">
              {uploadError}
            </p>
          )}
        </div>

        <div className="inquiry-form__field">
          <label htmlFor="apply-introduction" className="inquiry-form__label">
            업체 소개
          </label>
          <textarea
            id="apply-introduction"
            value={introduction}
            onChange={(e) => setIntroduction(e.target.value)}
            maxLength={INTRO_MAX}
            placeholder="어떤 서비스를 하는지, 경력·강점은 무엇인지 적어주세요. 승인 후 업체 프로필에 공개돼요."
            disabled={submitting}
            className="inquiry-form__textarea"
          />
          <span className="inquiry-form__hint">
            {introduction.length.toLocaleString()} / {INTRO_MAX.toLocaleString()}자
          </span>
        </div>

        {submitError && (
          <p className="inquiry-form__error" role="alert">
            {submitError}
          </p>
        )}

        <div className="inquiry-form__actions">
          <button
            type="submit"
            className="btn btn--primary inquiry-form__btn"
            disabled={busy || !verified || !license}
          >
            {submitting ? "보내는 중…" : "신청서 보내기"}
          </button>
        </div>
      </form>
    </>
  );
}

/** 첨부 그리드 — 사업자등록증(max 1)과 업체 사진(max 5)이 같이 쓴다. 꽉 차면 추가 칸이 사라진다. */
function AttachmentPicker({
  items,
  max,
  addLabel,
  multiple = false,
  uploading,
  disabled,
  onAdd,
  onRemove,
}: {
  items: Attachment[];
  max: number;
  addLabel: string;
  multiple?: boolean;
  uploading: boolean;
  disabled: boolean;
  onAdd: (files: FileList | null) => void;
  onRemove: (tempFileId: number) => void;
}) {
  const inputRef = useRef<HTMLInputElement>(null);
  return (
    <>
      <input
        ref={inputRef}
        type="file"
        accept={ATTACHMENT_ACCEPT}
        multiple={multiple}
        className="sr-only"
        tabIndex={-1}
        aria-hidden="true"
        onChange={(e) => {
          onAdd(e.target.files);
          // 같은 파일을 다시 고를 수 있게 비운다
          e.target.value = "";
        }}
        disabled={disabled}
      />
      <ul className="inquiry-form__attachments">
        {items.map((item, index) => (
          <li key={item.tempFileId} className="inquiry-form__attachment">
            {/* eslint-disable-next-line @next/next/no-img-element -- 로컬 파일 object URL 미리보기 */}
            <img src={item.previewUrl} alt={`첨부 ${index + 1}`} className="inquiry-form__attachment-image" />
            <button
              type="button"
              onClick={() => onRemove(item.tempFileId)}
              disabled={disabled}
              aria-label={`첨부 ${index + 1} 삭제`}
              className="inquiry-form__attachment-remove"
            >
              ×
            </button>
          </li>
        ))}
        {items.length < max && (
          <li className="inquiry-form__attachment">
            <button
              type="button"
              onClick={() => inputRef.current?.click()}
              disabled={disabled}
              className="inquiry-form__attachment-add"
            >
              {uploading ? "업로드 중…" : addLabel}
            </button>
          </li>
        )}
      </ul>
    </>
  );
}

function CheckIcon() {
  return (
    <svg
      className="inquiry-form__verified-check"
      width="16"
      height="16"
      viewBox="0 0 16 16"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="m3 8.5 3.5 3.5L13 5" />
    </svg>
  );
}

function todayKey(): string {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${now.getFullYear()}-${month}-${day}`;
}

/** 진위확인 대상 3필드 — 백엔드 BusinessVerifyRequest와 같은 규칙. 통과하면 null */
function validateBusiness(input: {
  businessNumber: string;
  representativeName: string;
  openingDate: string;
}): string | null {
  if (!/^\d{3}-\d{2}-\d{5}$/.test(input.businessNumber)) {
    return "사업자등록번호 10자리를 입력해주세요.";
  }
  if (!input.representativeName.trim()) return "대표자명을 입력해주세요.";
  if (!input.openingDate) return "개업일자를 선택해주세요.";
  return null;
}

/** 백엔드 ProviderApplicationSubmitRequest 검증과 같은 규칙 — 통과하면 null */
function validate(input: {
  businessName: string;
  contactPhone: string;
  introduction: string;
}): string | null {
  if (!input.businessName.trim()) return "업체명을 입력해주세요.";
  if (!/^[0-9-]{9,20}$/.test(input.contactPhone.trim())) {
    return "연락처를 숫자와 하이픈으로 9자 이상 입력해주세요.";
  }
  if (!input.introduction.trim()) return "업체 소개를 입력해주세요.";
  return null;
}
