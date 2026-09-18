"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { MAIN_NAV_LINKS, isNavActive } from "./nav-items";

/**
 * 헤더 주요 메뉴(데스크탑) — 현재 경로가 속한 항목을 활성 표시한다.
 * usePathname이 필요한 부분만 클라이언트로 분리해 Header는 서버 컴포넌트로 유지한다(MobileNav와 같은 이유).
 * 스타일: styles/components/header.css
 */
export default function HeaderNav() {
  const pathname = usePathname();

  return (
    <nav aria-label="주요 메뉴" className="header__nav">
      <ul className="header__menu">
        {MAIN_NAV_LINKS.map((c) => {
          const isActive = isNavActive(c, pathname);
          return (
            <li key={c.href}>
              <Link
                href={c.href}
                aria-current={isActive ? "page" : undefined}
                className={`header__menu-link${
                  isActive ? " header__menu-link--active" : ""
                }`}
              >
                {c.label}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
