import type { Metadata } from "next";
import Link from "next/link";
import SupportHubPreviews from "@/components/support/SupportHubPreviews";
import SupportPageHead from "@/components/support/SupportPageHead";
import {
  AltArrowRightIcon,
  BellIcon,
  ChatRoundLineIcon,
  HeadphonesIcon,
  QuestionCircleIcon,
  ShopIcon,
} from "@/components/icons/SolarIcons";

export const metadata: Metadata = {
  title: "고객지원",
  description: "공지사항·고객센터·자주 묻는 질문·1:1 문의·업체 신청을 한곳에서 찾아보세요.",
};

/** 허브 카드 — tint는 support-hub__card--* 틴트(마이페이지 dash-actions 아이콘 타일과 같은 문법) */
const HUB_ITEMS = [
  {
    href: "/notice",
    title: "공지사항",
    description: "서비스 소식과 점검·정책 안내",
    icon: BellIcon,
    tint: "sky",
  },
  {
    href: "/support/contact",
    title: "고객센터",
    description: "전화·이메일 연락처와 운영시간",
    icon: HeadphonesIcon,
    tint: "emerald",
  },
  {
    href: "/support/faq",
    title: "자주 묻는 질문",
    description: "궁금한 점을 먼저 찾아보세요",
    icon: QuestionCircleIcon,
    tint: "violet",
  },
  {
    href: "/support/inquiry",
    title: "1:1 문의",
    description: "답을 못 찾았다면 직접 물어보세요",
    icon: ChatRoundLineIcon,
    tint: "amber",
  },
  {
    href: "/support/provider-apply",
    title: "업체 신청",
    description: "업체로 등록하고 서비스를 올려보세요",
    icon: ShopIcon,
    tint: "primary",
  },
] as const;

/**
 * 고객지원 허브 — 안내 헤딩 + 아이콘 카드 5개(데스크톱 3+2열) + 하단 미리보기(최근 공지·FAQ, 클라이언트 fetch).
 * 헤더 "고객지원" 탭의 도착지. 스타일: styles/pages/support.css(support-hub)
 */
export default function SupportHubPage() {
  return (
    <main className="page-container board-page support-page">
      <SupportPageHead
        title="무엇을 도와드릴까요?"
        description="필요한 도움을 골라주세요."
      />

      <nav aria-label="고객지원 메뉴">
        <ul className="support-hub__grid">
          {HUB_ITEMS.map(({ href, title, description, icon: Icon, tint }) => (
            <li key={href} className="support-hub__cell">
              <Link href={href} className={`support-hub__card support-hub__card--${tint}`}>
                <span className="support-hub__icon">
                  <Icon size={24} />
                </span>
                <span className="support-hub__text">
                  <span className="support-hub__title">{title}</span>
                  <span className="support-hub__desc">{description}</span>
                </span>
                <AltArrowRightIcon size={16} className="support-hub__arrow" />
              </Link>
            </li>
          ))}
        </ul>
      </nav>

      <SupportHubPreviews />
    </main>
  );
}
