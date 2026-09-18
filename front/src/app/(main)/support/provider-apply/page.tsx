import type { Metadata } from "next";
import Link from "next/link";
import ProviderApplyForm from "@/components/support/ProviderApplyForm";
import SupportPageHead from "@/components/support/SupportPageHead";

export const metadata: Metadata = {
  title: "업체 신청",
  description: "올미에 업체로 등록하고 서비스를 올려보세요.",
};

/** 업체 등록 신청 — 공통 헤딩 + 상태별 안내/신청서(로그인 가드·상태 분기는 ProviderApplyForm). */
export default function ProviderApplyPage() {
  return (
    <main className="page-container board-page support-page">
      <Link href="/support" className="support-back support-back--above">
        ← 고객지원
      </Link>
      <SupportPageHead
        title="업체 신청"
        description="신청서를 보내면 담당자가 확인 후 승인해드려요. 승인되면 마이페이지 업체 모드에서 서비스를 등록할 수 있어요."
      />
      <ProviderApplyForm />
    </main>
  );
}
