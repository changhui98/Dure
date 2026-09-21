"use client";

import { useCallback } from "react";
import ProtectedImage from "@/components/common/ProtectedImage";
import { fetchApplicationAttachmentBlob } from "@/lib/provider-applications";

/**
 * 업체 신청 첨부 서류 그룹 — 신청 심사 상세와 활동 업체 상세가 같이 쓴다.
 * 사업자등록증·업체 사진은 정적 서빙에서 제외된 보호 파일이라 ProtectedImage로 불러온다(누르면 새 탭 원본).
 * 진위확인 도입 전 신청서·시드에는 첨부가 없을 수 있다.
 */
export default function ApplicationAttachments({
  titleId,
  licenseFileId,
  photoFileIds,
}: {
  titleId: string;
  licenseFileId: number | null;
  photoFileIds: number[];
}) {
  return (
    <section className="mypage-group" aria-labelledby={titleId}>
      <div className="mypage-group__header">
        <h2 id={titleId} className="mypage-group__title">
          첨부 서류
        </h2>
      </div>
      {licenseFileId === null && photoFileIds.length === 0 ? (
        <p className="admin-loading">첨부된 서류가 없어요.</p>
      ) : (
        <ul className="admin-attachments">
          {licenseFileId !== null && <AttachmentItem fileId={licenseFileId} label="사업자등록증" />}
          {photoFileIds.map((fileId, index) => (
            <AttachmentItem key={fileId} fileId={fileId} label={`업체 사진 ${index + 1}`} />
          ))}
        </ul>
      )}
    </section>
  );
}

function AttachmentItem({ fileId, label }: { fileId: number; label: string }) {
  const load = useCallback(() => fetchApplicationAttachmentBlob(fileId), [fileId]);
  return (
    <li className="admin-attachments__item">
      <ProtectedImage
        load={load}
        alt={label}
        className="admin-attachments__image"
        linkClassName="admin-attachments__link"
      />
      <span className="admin-attachments__label">{label}</span>
    </li>
  );
}
