import type { Metadata } from "next";
import Link from "next/link";
import DashSection from "@/components/mypage/DashSection";
import MyProposalList from "@/components/mypage/MyProposalList";

export const metadata: Metadata = { title: "보낸 제안" };

/** 업체 관점 — 해주세요 요청에 보낸 제안과 그 상태. 마이페이지 공통 문법(mypage-column > DashSection 카드). */
export default function BizProposalsPage() {
  return (
    <div className="mypage-column">
      <h1 className="mypage-page__title">보낸 제안</h1>
      <p className="mypage-page__subtitle">해주세요 요청에 보낸 제안과 수락 여부를 확인해요.</p>
      <DashSection
        title="제안 목록"
        titleId="proposals-list-title"
        action={
          <Link href="/requests" className="btn btn--outline mypage-profile__edit-btn">
            해주세요 둘러보기
          </Link>
        }
      >
        <MyProposalList />
      </DashSection>
    </div>
  );
}
