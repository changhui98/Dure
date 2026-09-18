"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { formatDateTime } from "@/lib/format";
import { currentPath, loginHref } from "@/lib/login-redirect";
import {
  fetchMyProviderApplication,
  formatBusinessNumber,
  submitProviderApplication,
  type MyProviderApplication,
} from "@/lib/provider-applications";
import { useMe } from "@/lib/use-me";
import { hasRole } from "@/lib/user";

const INTRO_MAX = 1000;

/**
 * 업체 등록 신청서 — 로그인 필수(비로그인은 /login?redirect=로, InquiryForm과 같은 방식).
 * 상태 분기: 이미 업체(PROVIDER 역할) → 업체 모드 안내 / 최신 신청 PENDING → 심사 중 안내 /
 * REJECTED → 반려 사유 + 이전 내용이 채워진 재신청 폼 / 이력 없음·자격 해제 후(APPROVED인데 역할 없음) → 빈 폼.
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
  const [contactPhone, setContactPhone] = useState("");
  const [introduction, setIntroduction] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const isProvider = hasRole(me, "PROVIDER");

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
        // 반려된 신청은 고쳐서 다시 낼 수 있게 이전 내용을 채워둔다
        if (latest?.status === "REJECTED") {
          setBusinessName(latest.businessName);
          setBusinessNumber(formatBusinessNumber(latest.businessRegistrationNumber));
          setContactPhone(latest.contactPhone);
          setIntroduction(latest.introduction);
        }
      })
      .catch((e: Error) => {
        if (!cancelled) setLoadError(e.message);
      });
    return () => {
      cancelled = true;
    };
  }, [me, isProvider, loadAttempt]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    const error = validate({ businessName, businessNumber, contactPhone, introduction });
    if (error) {
      setSubmitError(error);
      return;
    }
    setSubmitting(true);
    setSubmitError(null);
    try {
      const created = await submitProviderApplication({
        businessName: businessName.trim(),
        businessRegistrationNumber: businessNumber,
        introduction: introduction.trim(),
        contactPhone: contactPhone.trim(),
      });
      setApplication(created);
      window.scrollTo({ top: 0 });
    } catch (err) {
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
          <div className="apply-status__row">
            <dt>연락처</dt>
            <dd>{application.contactPhone}</dd>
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
          <p className="apply-status__hint">아래 내용을 고쳐 다시 신청할 수 있어요.</p>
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
            onChange={(e) => setBusinessNumber(formatBusinessNumber(e.target.value))}
            placeholder="000-00-00000"
            disabled={submitting}
            className="inquiry-form__input"
          />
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
          <button type="submit" className="btn btn--primary inquiry-form__btn" disabled={submitting}>
            신청서 보내기
          </button>
        </div>
      </form>
    </>
  );
}

/** 백엔드 ProviderApplicationSubmitRequest 검증과 같은 규칙 — 통과하면 null */
function validate(input: {
  businessName: string;
  businessNumber: string;
  contactPhone: string;
  introduction: string;
}): string | null {
  if (!input.businessName.trim()) return "업체명을 입력해주세요.";
  if (!/^\d{3}-\d{2}-\d{5}$/.test(input.businessNumber)) {
    return "사업자등록번호 10자리를 입력해주세요.";
  }
  if (!/^[0-9-]{9,20}$/.test(input.contactPhone.trim())) {
    return "연락처를 숫자와 하이픈으로 9자 이상 입력해주세요.";
  }
  if (!input.introduction.trim()) return "업체 소개를 입력해주세요.";
  return null;
}
