/**
 * 업체 등록 신청 클라이언트(신청자 관점) — /api/provider-applications. 심사(관리자)는 lib/admin.ts.
 */

import { API_BASE_URL, ApiError, request } from "@/lib/api";

/** 백엔드 ApplicationStatus enum name과의 계약 */
export type ProviderApplicationStatus = "PENDING" | "APPROVED" | "REJECTED";

export type MyProviderApplication = {
  id: number;
  businessName: string;
  /** 하이픈 없는 10자리 */
  businessRegistrationNumber: string;
  /** 진위확인 도입 전 신청서·시드는 null일 수 있다 */
  representativeName: string | null;
  /** "yyyy-MM-dd" */
  openingDate: string | null;
  introduction: string;
  contactPhone: string;
  /** 사업장 주소(선택) — 없으면 세 필드 모두 null */
  zipCode: string | null;
  roadAddress: string | null;
  addressDetail: string | null;
  /** 첨부는 파일 id만 — 내용은 fetchApplicationAttachmentBlob으로 받는다(보호 서빙) */
  licenseFileId: number | null;
  photoFileIds: number[];
  status: ProviderApplicationStatus;
  rejectReason: string | null;
  createdDate: string;
  processedDate: string | null;
};

export type BusinessVerifyInput = {
  businessRegistrationNumber: string;
  representativeName: string;
  /** "yyyy-MM-dd" */
  openingDate: string;
};

export type ProviderApplicationInput = BusinessVerifyInput & {
  businessName: string;
  introduction: string;
  contactPhone: string;
  zipCode: string | null;
  roadAddress: string | null;
  addressDetail: string | null;
  licenseTempFileId: number;
  photoTempFileIds: number[];
};

export const APPLY_MAX_PHOTOS = 5;

/**
 * 진위확인을 다시 받아야 하는 오류 — 불일치(P009)·휴폐업(P010)·번호 사용 중(P011).
 * 백엔드 ProviderErrorCode와의 계약.
 */
export const BUSINESS_RECHECK_CODES = ["P009", "P010", "P011"];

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

/**
 * 국세청 진위확인 + 사업자번호 중복 확인 — 통과하면 resolve, 아니면 ApiError(P007~P011).
 * 안내용 사전 확인이고, 제출 때 서버가 다시 확인한다.
 */
export async function verifyBusiness(input: BusinessVerifyInput): Promise<void> {
  await request("/api/provider-applications/verify-business", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(input),
    fallbackMessage: "사업자 진위확인에 실패했습니다.",
  });
}

/** 첨부(사업자등록증·업체 사진) 임시 업로드 — 미리보기 URL은 없다(보호 용도, 로컬 파일로 미리보기) */
export function uploadProviderApplicationImage(file: File): Promise<{ tempFileId: number }> {
  const formData = new FormData();
  formData.append("image", file);
  // Content-Type 미지정 — 브라우저가 multipart boundary를 붙이게 둔다
  return request("/api/provider-applications/attachments", {
    method: "POST",
    body: formData,
    fallbackMessage: "파일 업로드에 실패했습니다.",
  });
}

/**
 * 첨부 파일 내용 — 본인·매니저·관리자만 받을 수 있는 인증 엔드포인트라 <img src>로 직접 걸지 않고
 * 쿠키를 실어 fetch한 blob을 쓴다(components/common/ProtectedImage).
 */
export async function fetchApplicationAttachmentBlob(fileId: number): Promise<Blob> {
  let res: Response;
  try {
    res = await fetch(`${API_BASE_URL}/api/provider-applications/attachments/${fileId}`, {
      credentials: "include",
    });
  } catch {
    throw new Error("서버에 연결할 수 없습니다. 잠시 후 다시 시도해주세요.");
  }
  if (!res.ok) throw new Error("첨부 파일을 불러오지 못했습니다.");
  return res.blob();
}

/** 우편번호·도로명·상세주소 → 한 줄 표기. 주소가 없으면 null */
export function formatBusinessAddress(a: {
  zipCode: string | null;
  roadAddress: string | null;
  addressDetail: string | null;
}): string | null {
  if (!a.zipCode || !a.roadAddress) return null;
  return `(${a.zipCode}) ${a.roadAddress}${a.addressDetail ? ` ${a.addressDetail}` : ""}`;
}

/** 1234567890 → 123-45-67890 (입력 중 부분 길이도 처리) */
export function formatBusinessNumber(value: string): string {
  const digits = value.replace(/\D/g, "").slice(0, 10);
  if (digits.length <= 3) return digits;
  if (digits.length <= 5) return `${digits.slice(0, 3)}-${digits.slice(3)}`;
  return `${digits.slice(0, 3)}-${digits.slice(3, 5)}-${digits.slice(5)}`;
}
