/**
 * 업체 등록 신청 클라이언트(신청자 관점) — /api/provider-applications. 심사(관리자)는 lib/admin.ts.
 */

import { ApiError, request } from "@/lib/api";

/** 백엔드 ApplicationStatus enum name과의 계약 */
export type ProviderApplicationStatus = "PENDING" | "APPROVED" | "REJECTED";

export type MyProviderApplication = {
  id: number;
  businessName: string;
  /** 하이픈 없는 10자리 */
  businessRegistrationNumber: string;
  introduction: string;
  contactPhone: string;
  status: ProviderApplicationStatus;
  rejectReason: string | null;
  createdDate: string;
  processedDate: string | null;
};

export type ProviderApplicationInput = {
  businessName: string;
  businessRegistrationNumber: string;
  introduction: string;
  contactPhone: string;
};

/** 신청 이력 없음 — 백엔드 ProviderErrorCode.APPLICATION_NOT_FOUND */
const APPLICATION_NOT_FOUND_CODE = "P001";

/** 내 최신 신청 — 이력이 없으면(P001) null */
export async function fetchMyProviderApplication(): Promise<MyProviderApplication | null> {
  try {
    return await request<MyProviderApplication>("/api/provider-applications/me", {
      fallbackMessage: "신청 내역을 불러오지 못했습니다.",
    });
  } catch (e) {
    if (e instanceof ApiError && e.code === APPLICATION_NOT_FOUND_CODE) return null;
    throw e;
  }
}

export function submitProviderApplication(
  input: ProviderApplicationInput,
): Promise<MyProviderApplication> {
  return request("/api/provider-applications", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(input),
    fallbackMessage: "업체 신청에 실패했습니다.",
  });
}

/** 1234567890 → 123-45-67890 (입력 중 부분 길이도 처리) */
export function formatBusinessNumber(value: string): string {
  const digits = value.replace(/\D/g, "").slice(0, 10);
  if (digits.length <= 3) return digits;
  if (digits.length <= 5) return `${digits.slice(0, 3)}-${digits.slice(3)}`;
  return `${digits.slice(0, 3)}-${digits.slice(3, 5)}-${digits.slice(5)}`;
}
