import type { Metadata } from "next";
import Link from "next/link";
import SupportPageHead from "@/components/support/SupportPageHead";

export const metadata: Metadata = {
  title: "고객센터",
  description: "올미 고객센터 연락처와 운영시간 안내",
};

/** 연락처는 추후 실제 값으로 교체 — 푸터(Footer.tsx)의 사업자 정보와 같은 플레이스홀더 */
const CONTACT = {
  phone: "0000-0000",
  email: "help@allme.kr",
  hours: "평일 10:00 ~ 18:00",
  hoursNote: "점심 12:30 ~ 13:30 · 주말·공휴일 휴무",
  address: "서울특별시",
};

/**
 * 고객센터 — 연락처·운영시간·오시는 길 카드 + 다른 고객지원 경로(FAQ·1:1 문의) 안내.
 * 스타일: styles/pages/support.css(support-contact)
 */
export default function SupportContactPage() {
  return (
    <main className="page-container board-page support-page">
      <Link href="/support" className="support-back support-back--above">
        ← 고객지원
      </Link>
      <SupportPageHead
        title="고객센터"
        description="전화·이메일로 문의하실 수 있어요. 운영시간 외에는 1:1 문의를 남겨주세요."
      />

      <dl className="support-contact">
        <div className="support-contact__row">
          <dt className="support-contact__label">전화</dt>
          <dd className="support-contact__value">
            <a href={`tel:${CONTACT.phone}`} className="support-contact__link">
              {CONTACT.phone}
            </a>
          </dd>
        </div>
        <div className="support-contact__row">
          <dt className="support-contact__label">운영시간</dt>
          <dd className="support-contact__value">
            {CONTACT.hours}
            <span className="support-contact__sub">{CONTACT.hoursNote}</span>
          </dd>
        </div>
        <div className="support-contact__row">
          <dt className="support-contact__label">이메일</dt>
          <dd className="support-contact__value">
            <a href={`mailto:${CONTACT.email}`} className="support-contact__link">
              {CONTACT.email}
            </a>
          </dd>
        </div>
        <div className="support-contact__row">
          <dt className="support-contact__label">오시는 길</dt>
          <dd className="support-contact__value">
            {CONTACT.address}
            <span className="support-contact__sub">방문 상담은 사전 예약 후 가능해요.</span>
          </dd>
        </div>
      </dl>

      <p className="support-contact__more">
        빠른 답을 원하시면{" "}
        <Link href="/support/faq" className="board-page__result-query">
          자주 묻는 질문
        </Link>
        을 먼저 확인하거나{" "}
        <Link href="/support/inquiry" className="board-page__result-query">
          1:1 문의
        </Link>
        를 남겨주세요.
      </p>
    </main>
  );
}
