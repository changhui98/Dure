import type { Metadata } from "next";
import Link from "next/link";
import DashSection from "@/components/mypage/DashSection";
import MyInquiryList from "@/components/mypage/MyInquiryList";

export const metadata: Metadata = { title: "내 문의" };

/** 내 문의 — 보낸 1:1 문의와 답변 상태. 마이페이지 공통 문법(mypage-column > DashSection 카드). */
export default function MypageInquiriesPage() {
  return (
    <div className="mypage-column">
      <h1 className="mypage-page__title">내 문의</h1>
      <p className="mypage-page__subtitle">보낸 1:1 문의와 답변을 확인해요.</p>
      <DashSection
        title="문의 목록"
        titleId="inquiries-list-title"
        action={
          <Link
            href="/support/inquiry"
            className="btn btn--outline mypage-profile__edit-btn"
          >
            1:1 문의하기
          </Link>
        }
      >
        <MyInquiryList />
      </DashSection>
    </div>
  );
}
