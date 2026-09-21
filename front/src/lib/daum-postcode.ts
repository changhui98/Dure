/**
 * 다음(카카오) 우편번호 서비스 로더 — 키 없이 쓰는 무료 주소 검색 팝업.
 * 팝업은 클릭 핸들러 안에서 동기적으로 열어야 브라우저 팝업 차단에 걸리지 않으므로,
 * 주소 입력이 보이는 시점에 loadPostcode()로 미리 받아 두고 버튼에서는 openPostcode()만 부른다.
 */

const SCRIPT_SRC = "https://t1.daumcdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js";

export type PostcodeResult = { zipCode: string; roadAddress: string };

type DaumPostcodeData = { zonecode: string; roadAddress: string; address: string };

declare global {
  interface Window {
    daum?: {
      Postcode: new (options: {
        oncomplete: (data: DaumPostcodeData) => void;
      }) => { open: () => void };
    };
  }
}

let loader: Promise<void> | null = null;

/** 스크립트를 한 번만 주입한다 — 실패하면 다음 호출에서 다시 시도할 수 있게 되돌린다. */
export function loadPostcode(): Promise<void> {
  if (typeof window === "undefined") return Promise.reject(new Error("브라우저 전용"));
  if (window.daum?.Postcode) return Promise.resolve();
  if (!loader) {
    loader = new Promise<void>((resolve, reject) => {
      const script = document.createElement("script");
      script.src = SCRIPT_SRC;
      script.async = true;
      script.onload = () => resolve();
      script.onerror = () => {
        loader = null;
        script.remove();
        reject(new Error("주소 검색을 불러오지 못했습니다."));
      };
      document.head.appendChild(script);
    });
  }
  return loader;
}

/**
 * 주소 검색 팝업을 연다. 스크립트가 아직 준비되지 않았으면 false(호출부가 안내 후 재시도).
 * 지번만 있는 주소는 roadAddress가 비어 address로 대체한다.
 */
export function openPostcode(onComplete: (result: PostcodeResult) => void): boolean {
  const Postcode = window.daum?.Postcode;
  if (!Postcode) return false;
  new Postcode({
    oncomplete: (data) =>
      onComplete({ zipCode: data.zonecode, roadAddress: data.roadAddress || data.address }),
  }).open();
  return true;
}
