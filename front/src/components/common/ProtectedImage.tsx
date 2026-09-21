"use client";

import { useEffect, useState } from "react";

/**
 * 인증이 필요한 이미지 — 정적 서빙(/images)에서 제외된 보호 파일(사업자등록증 등)을 표시한다.
 * <img src>로 API를 직접 가리키면 쿠키 전송이 SameSite·오리진 구성에 좌우되므로,
 * 호출부가 준 load()로 blob을 받아 object URL로 보여준다. 누르면 새 탭에서 원본을 연다.
 */
export default function ProtectedImage({
  load,
  alt,
  className,
  linkClassName,
}: {
  /** 이미지 blob을 받아오는 함수 — 값이 바뀌면 다시 불러오므로 호출부에서 안정된 참조로 넘길 것 */
  load: () => Promise<Blob>;
  alt: string;
  className?: string;
  linkClassName?: string;
}) {
  const [url, setUrl] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let cancelled = false;
    let objectUrl: string | null = null;
    load()
      .then((blob) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(blob);
        setUrl(objectUrl);
      })
      .catch(() => {
        if (!cancelled) setFailed(true);
      });
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [load]);

  if (failed) return <span className={linkClassName}>불러오지 못했어요</span>;
  if (!url) return <span className={linkClassName}>불러오는 중…</span>;
  return (
    <a href={url} target="_blank" rel="noreferrer" className={linkClassName}>
      {/* eslint-disable-next-line @next/next/no-img-element -- blob URL은 next/image 대상이 아님 */}
      <img src={url} alt={alt} className={className} />
    </a>
  );
}
