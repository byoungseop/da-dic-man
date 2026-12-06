# DA-DIC 시안 변경 이력 (2026-12-01)

시안(`docs/mockups`)과 실개발(`src`)을 변경할 때마다 작업 일자별 파일(`CHANGELOG-{년월일}.md`)의 표 아래에 행을 추가한다. 최신 항목이 맨 아래다.

| 일시 | 작업대상 | 요청내용 | 작업내용 | 파일 |
|---|---|---|---|---|
| 2026-12-01 22:52 | [공통] GS ITM 로고 제거 | 시안에서 GS ITM 로고를 제거한다. | 상단 바의 GS ITM 로고와 시스템 로고 앞 구분선을 없앴다.<br>로그인·회원가입 화면의 GS ITM 로고와 그 스타일을 없앴다. DA-DIC-MAN 로고는 유지한다. | `common.css`<br>`login.css`<br>`login.html`<br>`signup.html` |
| 2026-12-01 22:56 | [로그인, 회원가입] 저작권 표시 변경, 로고 파일 삭제 | "Copyright © GS ITM Co. LTD."를 개인(KBS)을 뜻하게 바꾸고 GS ITM 로고 파일을 삭제한다. | 하단 문구를 "Copyright © KBS. All rights reserved."로 바꿨다.<br>쓰지 않는 로고 파일을 삭제했다. | `login.html`<br>`signup.html`<br>`img/logo-gsitm.png`(삭제) |
