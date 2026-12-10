# Git 작업 규칙

## 브랜치와 병합

1. 코드, 테스트, 문서 등 저장소 파일을 작성하거나 수정하기 전에 `dev`에서 작업 브랜치를 생성한다. 브랜치 이름은 작업 목적을 드러내도록 짓는다. 예: `docs/git-workflow`.
2. 하나의 작업 단계는 독립적으로 검증하고 병합할 수 있는 변경 단위로 정한다. 해당 단계에 속하는 변경만 커밋한다.
3. 단계의 목표를 충족하면 변경 범위에 맞게 검증한다. 코드 변경은 관련 테스트를 실행하고, 문서 변경은 내용과 참조 경로를 확인한다. 검증을 통과하면 작업 브랜치를 `dev`에 병합한다.
4. 배포할 때는 검증이 끝난 `dev`를 `main`에 병합한다.

## 커밋 메시지

- [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/) 형식인 `<type>[선택적 scope]: <설명>`을 따른다. 설명에는 변경 내용을 한 줄로 요약한다.
- 새 기능은 `feat`, 버그 수정은 `fix`, 문서 변경은 `docs`를 사용한다. 테스트나 리팩터링에는 각각 `test`, `refactor`를 사용한다.
- 예: `docs: define git workflow`, `fix(reservation): prevent duplicate bookings`.
