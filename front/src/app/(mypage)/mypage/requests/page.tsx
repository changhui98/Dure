import type { Metadata } from "next";
import Link from "next/link";
import DashSection from "@/components/mypage/DashSection";
import MyServiceRequestList from "@/components/mypage/MyServiceRequestList";

export const metadata: Metadata = { title: "요청한 서비스" };

/** 사용자 관점 — 내가 맡긴 서비스 요청 목록. 요청 등록은 섹션 헤딩 우측 버튼(내 문의의 1:1 문의하기와 같은 슬롯). */
export default function MypageRequestsPage() {
  return (
    <div className="mypage-column">
      <h1 className="mypage-page__title">요청한 서비스</h1>
      <p className="mypage-page__subtitle">
        내가 맡긴 서비스 요청을 관리해요.
      </p>
      <DashSection
        title="요청 목록"
        titleId="requests-list-title"
        action={
          <Link
            href="/mypage/requests/new"
            className="btn btn--outline mypage-profile__edit-btn"
          >
            요청 등록
          </Link>
        }
      >
        <MyServiceRequestList />
      </DashSection>
    </div>
  );
}
