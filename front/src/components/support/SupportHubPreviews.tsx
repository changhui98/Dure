"use client";

import Link from "next/link";
import { useEffect, useState, type ReactNode } from "react";
import { formatDate } from "@/lib/format";
import { fetchFaqs, fetchNotices, type Faq, type NoticeSummary } from "@/lib/support";

const PREVIEW_COUNT = 3;

/** undefined = 불러오는 중, null = 실패 */
type Loaded<T> = T[] | null | undefined;

/**
 * 고객지원 허브 하단 미리보기 — 최근 공지 3건 · 자주 묻는 질문 3건(공개 API, 클라이언트 fetch).
 * 한쪽이 실패해도 다른 쪽은 그대로 보여준다. 스타일: styles/pages/support.css(support-preview)
 */
export default function SupportHubPreviews() {
  const [notices, setNotices] = useState<Loaded<NoticeSummary>>(undefined);
  const [faqs, setFaqs] = useState<Loaded<Faq>>(undefined);

  useEffect(() => {
    let cancelled = false;
    fetchNotices({ size: PREVIEW_COUNT })
      .then((page) => {
        if (!cancelled) setNotices(page.content);
      })
      .catch(() => {
        if (!cancelled) setNotices(null);
      });
    fetchFaqs()
      .then((list) => {
        if (!cancelled) setFaqs(list.slice(0, PREVIEW_COUNT));
      })
      .catch(() => {
        if (!cancelled) setFaqs(null);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <div className="support-hub__previews">
      <PreviewSection title="최근 공지" moreHref="/notice" items={notices} emptyText="등록된 공지가 없어요.">
        {(notices ?? []).map((notice) => (
          <li key={notice.id} className="support-preview__item">
            <Link href={`/notice/${notice.id}`} className="support-preview__link">
              <span className="support-preview__text">{notice.title}</span>
              <span className="support-preview__date">{formatDate(notice.createdDate)}</span>
            </Link>
          </li>
        ))}
      </PreviewSection>

      <PreviewSection title="자주 묻는 질문" moreHref="/support/faq" items={faqs} emptyText="등록된 질문이 없어요.">
        {(faqs ?? []).map((faq) => (
          <li key={faq.id} className="support-preview__item">
            <Link href="/support/faq" className="support-preview__link">
              <span className="support-preview__q" aria-hidden="true">
                Q
              </span>
              <span className="support-preview__text">{faq.question}</span>
            </Link>
          </li>
        ))}
      </PreviewSection>
    </div>
  );
}

function PreviewSection({
  title,
  moreHref,
  items,
  emptyText,
  children,
}: {
  title: string;
  moreHref: string;
  items: Loaded<unknown>;
  emptyText: string;
  children: ReactNode;
}) {
  return (
    <section className="support-preview">
      <div className="support-preview__head">
        <h2 className="support-preview__title">{title}</h2>
        <Link href={moreHref} className="support-preview__more">
          전체보기
        </Link>
      </div>
      <div className="support-preview__card">
        {items === undefined ? (
          <p className="support-preview__note">불러오는 중…</p>
        ) : items === null ? (
          <p className="support-preview__note">목록을 불러오지 못했어요.</p>
        ) : items.length === 0 ? (
          <p className="support-preview__note">{emptyText}</p>
        ) : (
          <ul>{children}</ul>
        )}
      </div>
    </section>
  );
}
