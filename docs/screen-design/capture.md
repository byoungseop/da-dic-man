# 화면설계서 캡처 조건

설계서 이미지를 다시 찍을 때 같은 모양이 나오도록 조건을 남긴다. 캡처를 추가하거나 바꾸면 이 문서도 고친다.

## 공통
- 시안 서버: 프로젝트 루트에서 `python -m http.server 8765 --bind 127.0.0.1 --directory docs/mockups`
- 캡처 크기: 1345 × 880 (Chrome), jpg
- 롤 USER, 작업 회사 샘플회사. 다른 롤이 필요하면 항목에 적는다.
- 화면을 새로 연 상태에서 "상태"의 순서대로 조작한 뒤 번호를 표시한다.
- 파일명: `images/{화면ID}-{순번}_v{버전}.jpg`. 기존 파일은 덮어쓰지 않는다.

## 번호 표시
브라우저 콘솔에서 실행한다. 인자는 `[CSS 선택자, 번호, 몇 번째(0부터, 생략 가능)]` 목록이다. 저장소의 파일은 바꾸지 않는다.

```js
window.mark = (list) => {
  document.querySelectorAll(".mk").forEach((e) => e.remove());
  list.forEach(([sel, n, i]) => {
    const r = document.querySelectorAll(sel)[i || 0].getBoundingClientRect();
    const b = document.createElement("div");
    b.className = "mk";
    b.textContent = n;
    b.style.cssText = `position:fixed;left:${r.left - 9}px;top:${r.top - 9}px;width:20px;height:20px;border-radius:10px;background:#dc2626;color:#fff;font:bold 12px/20px sans-serif;text-align:center;z-index:999`;
    document.body.append(b);
  });
};
```

## SC-20 통합검색 (search.html)
| 이미지 | 상태 | 번호 표시 |
|---|---|---|
| SC-20-01 | 검색어 "주문" 검색 | `['#keyword',1]`, `['#searchForm button',2]`, `['[data-tab=word]',3]`, `['#split section',4]` |
| SC-20-02 | 검색어 없이 검색(단어 탭) | `['[data-tab=word]',1]`, `['#split th',2,0]`, `['#split th',3,3]`, `['#split th',4,5]`, `['#split tbody tr a',5]` |
| SC-20-03 | 도메인 탭 | `['[data-tab=domain]',1]`, `['#split th',2,0]`, `['#split th',3,2]`, `['#split th',4,4]`, `['#split tbody tr a',5]` |
| SC-20-04 | 용어 탭 | `['[data-tab=term]',1]`, `['#split th',2,0]`, `['#split th',3,2]`, `['#split th',4,3]`, `['#split tbody tr a',5]` |
| SC-20-05 | 테이블 탭 | `['[data-tab=table]',1]`, `['#split th',2,0]`, `['#split th',3,8]`, `['#pager button',4]` |
| SC-20-06 | 단어 탭 → 첫 행 선택 | `['#split tbody tr a',1]`, `['#split h2',2,1]`, `['[data-close-pane]',3,0]` |
| SC-20-07 | SC-20-06에서 용어 사용처의 첫 행 선택 | `['#split h2',4,2]`, `['[data-close-pane]',5,1]` |
| SC-20-08 | 용어 탭 → 첫 행 선택 | `['#split tbody tr a',1]`, `['#split h2',2,1]`, `['#split section:nth-child(2) th',3,0]`, `['[data-close-pane]',4,0]` |
