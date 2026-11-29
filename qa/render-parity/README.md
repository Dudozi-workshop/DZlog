# Android·iOS 저장 이미지 비교

두 저장 렌더러에 동일한 240×320 JPEG와 표를 전달한다. 양쪽 모두 같은 후보 커밋에서 빌드하고 기록한 SHA를 비교한다. Android는 Robolectric 네이티브 그래픽으로 실제 워터마크 렌더러를 실행한다. iOS는 Apple Silicon 시뮬레이터에서 UIKit·Skia로 저장용 JPEG를 만든다.

| 케이스 | 확인할 항목 |
| --- | --- |
| `plain-text` | 한글·영문·숫자 가운데 정렬, 글자 높이, 검은색 반투명 배경 |
| `merged-grid` | 위 행의 왼쪽 내부선과 아래 행의 오른쪽 내부선만 숨겨진 상태 |
| `merged-rotated-text` | 90° 회전, 가중치, 우측 정렬, 흰색 글씨, 투명 배경, 병합에 가려진 값 미표시 |

짧은 문구, 중간 길이, 상한 초과, 직접 입력한 줄바꿈도 90° 회전 병합 셀에서 마지막 `끝 A7`까지 이미지로 비교한다. 이미지 비교는 촬영 화면이나 갤러리에서 다시 연 화면 검증을 대체하지 않는다.

GitHub Actions의 **DZlog Saved Image Parity**에서 `dzlog-saved-image-comparison`을
받으면 원본, 플랫폼별 JPEG 3장, `comparison.png`, `summary.txt`가 들어 있다.
평균 RGB 차이와 내부선 명암 값은 비교 지표다. 최종 시각 검수에서는 글자 높이,
잘림과 정렬을 확인한다. 이 테스트의 회전은 표의 90° 회전이다. 센서와 EXIF 회전,
촬영 크롭 및 PhotoKit·MediaStore 저장 흐름은 별도 테스트 범위에 속한다.

두 실행 로그를 이미 확보했다면 Pillow가 설치된 환경에서 아래 명령으로 대조한다.

```bash
python3 qa/render-parity/compare.py android-render.log ios-render.log /tmp/dzlog-render-parity
```
