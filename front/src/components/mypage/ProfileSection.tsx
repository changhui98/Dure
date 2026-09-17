"use client";

import { useRef, useState } from "react";
import Avatar from "@/components/mypage/Avatar";
import DashSection from "@/components/mypage/DashSection";
import MarketingConsentSection from "@/components/mypage/MarketingConsentSection";
import SettlementAccountSection from "@/components/mypage/SettlementAccountSection";
import { CameraIcon } from "@/components/icons/SolarIcons";
import { useMe } from "@/lib/use-me";
import {
  NICKNAME_RULES,
  displayName,
  fetchRandomNickname,
  updateNickname,
  uploadProfileImage,
} from "@/lib/user";

/**
 * 내 정보 본문 — 면 색 없는 프로필 헤더(profile-card) + 토스풍 DashSection 카드.
 * 프로필 헤더는 아바타(우하단 카메라 뱃지로 사진 변경)·닉네임·아이디만 페이지 배경 위에 보여주고,
 * 그 아래 계정 정보(닉네임 행에서 인라인 편집 · 이름 · 아이디) · 정산 계좌(SettlementAccountSection) · 알림 설정(MarketingConsentSection) 카드를 쌓는다.
 * 대시보드의 진한 그라데이션(dash-hero)은 스탯 요약용이라 여기선 쓰지 않는다.
 * 사진·닉네임 변경 성공 시 풀 리로드로 useMe 캐시를 초기화해 상단 바까지 반영한다.
 * 셸(MypageShell)이 이미 세션을 보장하므로 여기서는 me 유무만 가드한다.
 * 스타일: styles/pages/mypage.css (profile-card · profile-nick · dash-section · dash-card · mypage-rows)
 */
export default function ProfileSection() {
  const { me } = useMe();
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);

  const [editingNickname, setEditingNickname] = useState(false);
  const [nicknameInput, setNicknameInput] = useState("");
  const [nicknameError, setNicknameError] = useState<string | null>(null);
  const [savingNickname, setSavingNickname] = useState(false);
  // 잠금 판정 기준 시각 — 렌더 순수성을 위해 마운트 시 1회 스냅샷(변경 성공 시 풀 리로드라 충분)
  const [renderedAt] = useState(() => Date.now());

  if (!me) return null;

  // 닉네임 변경 주기(백엔드 U021과 동일 정책) — 잠금 중이면 버튼을 막고 가능 시각을 안내한다
  const nicknameChangeableAt = me.nicknameChangeableAt
    ? new Date(me.nicknameChangeableAt)
    : null;
  const nicknameLocked =
    nicknameChangeableAt !== null && nicknameChangeableAt.getTime() > renderedAt;

  const handleFileChange = async (file: File | undefined) => {
    if (!file || uploading) return;
    setUploading(true);
    setUploadError(null);
    try {
      await uploadProfileImage(file);
      // 상단 바 아바타(useMe 모듈 캐시)까지 갱신되도록 풀 리로드
      window.location.reload();
    } catch (e) {
      setUploadError(
        e instanceof Error ? e.message : "프로필 이미지 업로드에 실패했습니다.",
      );
      setUploading(false);
    }
  };

  const openNicknameEdit = () => {
    setNicknameInput(me.nickname ?? "");
    setNicknameError(null);
    setEditingNickname(true);
  };

  const closeNicknameEdit = () => {
    if (savingNickname) return;
    setEditingNickname(false);
  };

  const handleRandomNickname = async () => {
    try {
      setNicknameInput(await fetchRandomNickname());
      setNicknameError(null);
    } catch (e) {
      setNicknameError(
        e instanceof Error ? e.message : "닉네임 추천에 실패했습니다.",
      );
    }
  };

  const handleNicknameSave = async () => {
    if (savingNickname) return;
    // 백엔드와 동일 정규화(trim + 연속 공백 축약) 후 검증 — 통과 못 하면 요청 없이 인라인 안내
    const nickname = nicknameInput.trim().replace(/ +/g, " ");
    if (!NICKNAME_RULES.pattern.test(nickname)) {
      setNicknameError(NICKNAME_RULES.message);
      return;
    }
    if (nickname === me.nickname) {
      setEditingNickname(false);
      return;
    }
    setSavingNickname(true);
    setNicknameError(null);
    try {
      await updateNickname(nickname);
      // 상단 바·인사말(useMe 모듈 캐시)까지 갱신되도록 풀 리로드
      window.location.reload();
    } catch (e) {
      // U014(형식)·U015(중복) 모두 서버 메시지를 그대로 인라인 노출
      setNicknameError(
        e instanceof Error ? e.message : "닉네임 변경에 실패했습니다.",
      );
      setSavingNickname(false);
    }
  };

  return (
    <section aria-label="내 정보" className="mypage-profile">
      {/* 프로필 헤더 — 대외 표시 정보(사진·닉네임·아이디), 면 색 없음. 사진 변경은 아바타 우하단 카메라 뱃지 */}
      <div
        className={`profile-card${uploading ? " profile-card--uploading" : ""}`}
      >
        <div className="profile-card__photo">
          <Avatar
            name={displayName(me)}
            imageUrl={me.profileImageUrl}
            size="lg"
          />
          <input
            ref={fileInputRef}
            type="file"
            accept="image/jpeg,image/png,image/webp"
            className="sr-only"
            onChange={(e) => void handleFileChange(e.target.files?.[0])}
          />
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            disabled={uploading}
            aria-busy={uploading || undefined}
            aria-label={uploading ? "프로필 사진 업로드 중" : "프로필 사진 변경"}
            title="사진 변경"
            className="profile-card__camera"
          >
            <CameraIcon size={16} />
          </button>
        </div>
        <div className="profile-card__body">
          <p className="profile-card__name">{displayName(me)}</p>
          <p className="profile-card__id">{me.loginId}</p>
        </div>
      </div>
      {uploadError ? (
        <p className="mypage-profile__error" role="alert">
          {uploadError}
        </p>
      ) : null}

      {/* 계정 정보 — 닉네임은 이 카드의 첫 행에서 인라인 편집. 실명은 여기서만 노출(계약·정산 전용) */}
      <DashSection title="계정 정보" titleId="account-info-title">
        <dl className="mypage-rows">
          <div
            className={`mypage-row${editingNickname ? " mypage-row--editing" : ""}`}
          >
            <dt className="mypage-row__label">
              {editingNickname ? (
                <label htmlFor="nickname">닉네임</label>
              ) : (
                "닉네임"
              )}
            </dt>
            <dd className="mypage-row__value">
              {editingNickname ? (
                <form
                  className="profile-nick"
                  onSubmit={(e) => {
                    e.preventDefault();
                    void handleNicknameSave();
                  }}
                >
                  <input
                    id="nickname"
                    name="nickname"
                    type="text"
                    autoComplete="nickname"
                    autoFocus
                    maxLength={24}
                    value={nicknameInput}
                    onChange={(e) => {
                      setNicknameInput(e.target.value);
                      setNicknameError(null);
                    }}
                    onKeyDown={(e) => {
                      if (e.key === "Escape") {
                        e.preventDefault();
                        closeNicknameEdit();
                      }
                    }}
                    aria-invalid={nicknameError ? true : undefined}
                    aria-describedby={nicknameError ? "nickname-error" : undefined}
                    className="profile-nick__input"
                  />
                  {nicknameError ? (
                    <p
                      id="nickname-error"
                      className="profile-nick__error"
                      role="alert"
                    >
                      {nicknameError}
                    </p>
                  ) : null}
                  <div className="profile-nick__actions">
                    <button
                      type="button"
                      onClick={() => void handleRandomNickname()}
                      disabled={savingNickname}
                      className="btn btn--outline mypage-profile__edit-btn"
                    >
                      랜덤 추천
                    </button>
                    <button
                      type="submit"
                      disabled={savingNickname}
                      className="btn btn--primary mypage-profile__edit-btn"
                    >
                      {savingNickname ? "저장 중..." : "저장"}
                    </button>
                    <button
                      type="button"
                      onClick={closeNicknameEdit}
                      disabled={savingNickname}
                      className="btn btn--outline mypage-profile__edit-btn"
                    >
                      취소
                    </button>
                  </div>
                </form>
              ) : (
                <>
                  {me.nickname}
                  {nicknameLocked && nicknameChangeableAt ? (
                    <p className="mypage-row__hint">
                      {formatChangeableAt(nicknameChangeableAt)}부터 바꿀 수
                      있어요 · 2일에 한 번
                    </p>
                  ) : null}
                </>
              )}
            </dd>
            {editingNickname ? null : (
              <div className="mypage-row__action">
                <button
                  type="button"
                  onClick={openNicknameEdit}
                  disabled={nicknameLocked}
                  className="btn btn--outline mypage-profile__edit-btn"
                >
                  변경
                </button>
              </div>
            )}
          </div>
          <div className="mypage-row">
            <dt className="mypage-row__label">이름</dt>
            <dd className="mypage-row__value">{me.name}</dd>
          </div>
          <div className="mypage-row">
            <dt className="mypage-row__label">아이디</dt>
            <dd className="mypage-row__value">{me.loginId}</dd>
          </div>
        </dl>
        <p className="dash-card__note">
          실명은 다른 사용자에게 공개되지 않고 계약·정산에만 사용돼요.
        </p>
      </DashSection>

      <SettlementAccountSection />
      <MarketingConsentSection />
    </section>
  );
}

/** 변경 가능 시각 표기 — 예: "8월 27일 오전 11:20" */
function formatChangeableAt(date: Date): string {
  return new Intl.DateTimeFormat("ko-KR", {
    month: "long",
    day: "numeric",
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}
