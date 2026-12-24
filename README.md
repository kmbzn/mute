# Moto G54 (Android 15) Non-Root Shutter Mute & Saturation 50%

비루팅 · 잠금 부트로더 순정 **Motorola Moto G54 5G (Android 15, `retkr`)** 환경에서 재부팅 후 최초 Wi-Fi 연결 시 자동으로 아래 항목을 적용하는 초경량 헤드리스 Shizuku 앱(`com.custom.saturation50`) 및 설정 스크립트입니다.

## 기능
- **화면 캡처 & 기본 카메라 셔터음 완전 무음 (벨소리/진동/무음 모든 모드)**:
  - `AudioSystem.setForceUse(FOR_SYSTEM=4, FORCE_NONE=0)` (`ShellRunner`)
  - `appops set com.motorola.camera3 PLAY_AUDIO ignore` & `com.android.systemui PLAY_AUDIO ignore` (재부팅 영구 유지)
- **화면 채도 50% 고정**:
  - `cmd color_display set-saturation 50`
- **두 기능은 항상 한 세트**:
  - 무음 단계가 모두 성공(`getForceUse`로 재확인)해야 채도 50%를 적용. 하나라도 실패하면 채도를 100%로 되돌리고 전체 재시도
- **적용 직후 무선 디버깅 자동 OFF**:
  - Shizuku 서버는 무선 디버깅을 꺼도 계속 실행되도록 설계되어 있어 이후 재적용에 그대로 사용
- **자동 적용 (이벤트 방식, 주기적 확인 없음)**:
  - Shizuku 시작 → Shizuku가 앱을 깨움 → 즉시 적용 → 무선 디버깅 OFF
  - 재부팅 후 Wi-Fi 연결 → 무선 디버깅 포트 알림을 다시 등록 (부팅 후 첫 알림이 유실되어 Shizuku가 "검색 중"에서 멈추는 문제 방지) → Shizuku에 시작 신호 전송
  - 처음 접속한 Wi-Fi → 무선 디버깅 "허용"을 누르면 시스템이 앱을 깨워 위 과정을 바로 이어감. **"이 네트워크에서 항상 허용"을 체크**해야 함 (체크하지 않으면 한 번 더 물어봄). 허용 창을 놓치거나 거절하면 화면 잠금을 풀 때마다, 그리고 시스템이 대기 작업을 다시 시작할 때 다시 물어봄
  - 시작 신호에는 Shizuku 자동화 토큰이 필요하며 `link_shizuku.sh`가 폰의 앱 저장소에만 저장 (Shizuku를 재설치하면 다시 실행)
  - SIM/통신사 설정 변경 → 즉시 재적용 (Android가 셔터음 강제를 되살릴 수 있음). Shizuku 실행 중일 때만 가능
  - 오디오 서버 재시작 → 즉시 다시 무음 (Android가 셔터음 강제를 되살리므로). 이벤트를 기다리는 작은 shell 프로세스 `sat50_watch`가 담당
- **추가 설정 (`setup.sh`)**:
  - `adb_allowed_connection_time 0` (무선 디버깅 페어링 영구 유지)
  - `show_rotation_suggestions 0` (자동회전 OFF 시 하단 회전 버튼 비활성화)

## 요구 사항
- [`thedjchi/Shizuku`](https://github.com/thedjchi/Shizuku/releases) 설치 + 설정에서 **부팅 시 시작** ON + **무선 디버깅 1회 페어링** 완료
- Shizuku에서 `Saturation50` (`com.custom.saturation50`) 권한 **항상 허용**
- Shizuku의 **TCP 모드 OFF** (기본값 ON. 켜져 있으면 무선 디버깅을 꺼도 adb TCP 포트가 열려 있음)

## 한계
- 재부팅 후 Wi-Fi에 연결하기 전에는 둘 다 적용되지 않음 (모바일 데이터, 종량제로 설정된 Wi-Fi 포함)

## 사용법
```bash
# APK 빌드 (out/Saturation50.apk 생성)
./build.sh

# 기기 설치 및 ADB 설정 일괄 적용
./setup.sh

# 원상복구
./restore.sh
```
