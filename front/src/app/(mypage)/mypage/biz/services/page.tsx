import type { Metadata } from "next";
import Link from "next/link";
import DashSection from "@/components/mypage/DashSection";
import MyProviderServiceList from "@/components/mypage/MyProviderServiceList";

export const metadata: Metadata = { title: "내 서비스" };

/** 업체 관점 — 해드려요에 올린 내 서비스 관리. 서비스 등록은 섹션 헤딩 우측 버튼(요청한 서비스와 같은 슬롯). */
export default function BizServicesPage() {
  return (
    <div className="mypage-column">
      <h1 className="mypage-page__title">내 서비스</h1>
      <p className="mypage-page__subtitle">
        해드려요에 올린 내 서비스를 관리해요.
      </p>
      <DashSection
        title="서비스 목록"
        titleId="services-list-title"
        action={
          <Link
            href="/mypage/biz/services/new"
            className="btn btn--outline mypage-profile__edit-btn"
          >
            서비스 등록
          </Link>
        }
      >
        <MyProviderServiceList />
      </DashSection>
    </div>
  );
}
