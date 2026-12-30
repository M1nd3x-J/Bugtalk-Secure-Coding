# Bugtalk-Secure-Coding (시큐어 코딩 적용 버전)

안드로이드 앱 모의해킹을 공부하려고 만든 커뮤니티 앱입니다. 일부러 취약하게 만든 원본 [Bugtalk](https://github.com/j8900/Bugtalk)에 시큐어 코딩을 적용한 버전입니다.

> **참고:** 학습용 프로젝트입니다. 로컬 실행을 전제로 만들었고, 실제 서비스 운영용이 아닙니다.

## 적용한 내용

| 테마 | 주요 변경 |
| --- | --- |
| 자격 증명 저장 | Android Keystore와 AES-GCM 사용, 비밀번호 저장 대신 refresh token 사용, 지문 인증을 암호화 키에 연결 |
| 비밀값·공급망 | 하드코딩된 계정과 키 제거, 취약한 라이브러리 버전 교체 |
| 서버 인증·인가 | 백도어 제거, JWT 검증 강화와 만료 시간 추가, 글 소유자 확인 |
| 입출력·파일 검증 | 포인트 선물 서버 검증, WebView 제한, SQL 바인딩, 파일 이름 정리 |
| 통신 | 인증서 검증 복구, 로컬 주소 외 평문 통신 차단 |
| 플랫폼 설정 | 컴포넌트 비공개, 백업 차단, 화면 캡처 차단, release 빌드 설정 |
| 바이너리 보호 | 루팅·에뮬레이터 탐지 보강, 우회 스위치를 디버그 빌드로 제한 |

## 구성

| 폴더 | 내용 |
| --- | --- |
| `app/` | 안드로이드 앱 (Java, minSdk 26, targetSdk 36) |
| `server/` | 백엔드 서버 (Python, Flask, SQLite) |

## 실행 (Windows)

1. 서버를 실행합니다.

   ```
   cd server
   python -m venv venv
   venv\Scripts\activate
   pip install -r requirements.txt
   python app.py
   ```

   처음 실행하면 `server/bugtalk.db`가 생깁니다. 지우고 다시 실행하면 초기 상태로 돌아갑니다.

2. 기기나 에뮬레이터를 연결하고 포트를 넘겨줍니다. 앱은 `http://127.0.0.1:5000`으로 접속합니다.

   ```
   adb reverse tcp:5000 tcp:5000
   ```

3. Android Studio에서 `app/` 폴더를 열고 실행합니다.

앱에는 서명 검증이 들어 있습니다. 다른 PC에서 빌드하면 서명이 달라 앱이 종료되므로, `SecurityCheck.java`의 `EXPECTED_SIGNATURE`를 자신의 서명 SHA-256 값으로 바꿔야 합니다. 에뮬레이터와 루팅된 기기에서도 보안 점검에 걸려 종료됩니다.

## 테스트 계정

| 아이디 | 비밀번호 |
| --- | --- |
| alice | alice123 |
| bob | bob123 |

계정과 게시글은 모두 실습용 가짜 데이터입니다.
