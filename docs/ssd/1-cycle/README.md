# TicketSpring 시스템 설계서 · 1사이클 검토 초안

[README](../../../README.md)의 첫 예매 흐름과 [프로젝트 목표](../../Goal.md)를 기준으로 한다. 한 회원이 한 번에 한 좌석을 예매하며 성공 즉시 본인 내역에 표시한다. 공연, 회차, 좌석은 미리 등록한 데이터를 사용한다.

## 도메인 모델

회원은 공연을 고른 뒤 특정 회차의 **회차 좌석**을 예매한다. 같은 공연의 토요일 A-1과 일요일 A-1은 독립된 예매 대상이다. [도메인 용어집](../../../CONTEXT.md) · [도메인 관계도](diagrams/domain-model.md)

### 애그리거트 경계

| 루트 | 책임과 참조 |
|---|---|
| 회원 | 예매자를 식별한다. |
| 예매 | 예매 한 건의 생성과 취소를 관리한다. 예매자는 회원 ID로, 예매한 자리는 회차 좌석 ID로 참조한다. |
| 공연 | 회차를 편성하고 각 회차에 좌석을 배정한다. 회차 좌석은 예매 전부터 해당 회차에 속한다. |

세 경계와 두 참조의 방향은 [애그리거트 다이어그램](diagrams/aggregates.md)에 표시했다.

### 예매 규칙

- 좌석을 선택하는 동안에는 누구도 그 좌석을 점유하지 않는다. 두 회원이 같은 좌석을 선택한 뒤 한 회원이 먼저 예매를 완료하면, 다음 회원의 예매 요청은 거절된다.
- 예매 한 건은 회원 한 명과 회차 좌석 하나를 연결한다. 회차 좌석 하나에 유효한 예매는 최대 한 건이다.

## 데이터 모델

MySQL 8.4와 InnoDB를 사용한다. 모든 테이블은 공통 열 `id`, `created_at`, `updated_at`을 가진다. id는 BIGINT AUTO_INCREMENT 기본 키이고 외래 키의 자료형도 BIGINT다. 모든 열은 NOT NULL이다. DATETIME은 UTC로 저장하고 API에서는 UTC를 나타내는 `Z`를 붙인 ISO 8601 문자열로 제공한다.

[DB 스키마 다이어그램](diagrams/db-schema.md)

관계선은 1사이클 DB의 제약을 나타낸다. 좌석당 유효한 예매는 업무상 최대 한 건이지만, 현재 설계에서 reservations.showtime_seat_id에는 일반 인덱스만 있어 DB는 여러 건을 허용한다.

| 테이블 | 공통 열(id, created_at, updated_at) 외의 열 | 관계와 제약 |
|---|---|---|
| members | email VARCHAR(255), password VARCHAR(255), name VARCHAR(255) | email UNIQUE. 기존 [Member 엔티티](../../../src/main/java/com/TicketSpring_Monolith/member/Member.java)의 password에는 BCrypt 비밀번호 해시를 저장한다. |
| performances | title VARCHAR(255), description TEXT | 공연 한 건에 여러 회차가 속한다. |
| showtimes | performance_id BIGINT, starts_at DATETIME | performance_id → performances.id. 회차 목록 조회용 INDEX(performance_id, starts_at). |
| showtime_seats | showtime_id BIGINT, label VARCHAR(64) | showtime_id → showtimes.id. UNIQUE(showtime_id, label). 같은 좌석명도 회차가 다르면 독립적으로 판매한다. |
| reservations | member_id BIGINT, showtime_seat_id BIGINT, status VARCHAR(16) | member_id → members.id, showtime_seat_id → showtime_seats.id. INDEX(member_id, id), INDEX(showtime_seat_id). |

### 조회와 예매

- 좌석 조회와 예매 요청은 회차가 시작됐거나 해당 좌석에 유효한 예매가 있는지 확인한다. 둘 중 하나라도 해당하면 available은 false이고 예매 요청에는 409를 반환한다. 예매 성공 시 트랜잭션 안에서 RESERVED(예매 완료) 상태의 새 예매 한 건을 저장하고 커밋 후 응답한다.
- 본인 내역은 세션 회원의 예매 완료·취소됨(CANCELLED) 기록을 좌석·회차·공연과 조인해 조회한다.

1사이클의 중복 확인은 순차 요청을 대상으로 한다. 두 트랜잭션이 동시에 빈 좌석을 읽으면 둘 다 저장할 수 있다. 2사이클에서 잠금 또는 유일 제약을 결정하고 동시 요청으로 검증한다. 결제와 판매 시작 시각은 각각 3·4사이클에서 도입한다.

## HTTP API

기본 경로는 `/api`다. 본문은 JSON이며 아래 예시는 같은 회원이 공연 10의 회차 20에서 A-1을 예매하는 순서다. 로그인 성공 시 서버가 HttpOnly 속성의 JSESSIONID 쿠키를 발급한다. 이후 회원 전용 요청에는 이 쿠키를 보낸다. 모든 ID는 숫자다.

| 메서드와 경로 | 접근 | 요청 본문 예시 | 성공 상태 및 응답 본문 예시 |
|---|---|---|---|
| POST /members | 공개 | `{"email":"mina@example.com","password":"example-pw1!","name":"민아"}` | 201 · `{"id":1,"name":"민아"}` |
| POST /sessions | 공개 | `{"email":"mina@example.com","password":"example-pw1!"}` | 204 · 빈 본문, Set-Cookie로 세션 발급 |
| DELETE /sessions/current | 회원 | 없음 | 204 · 세션 무효화 |
| GET /performances | 공개 | 없음 | 200 · `[{"id":10,"title":"봄 콘서트"}]` |
| GET /performances/{performanceId} | 공개 | 없음 | 200 · `{"id":10,"title":"봄 콘서트","description":"봄 정기 공연"}` |
| GET /performances/{performanceId}/showtimes | 공개 | 없음 | 200 · `[{"id":20,"startsAt":"2027-03-06T10:00:00Z"}]` |
| GET /showtimes/{showtimeId}/seats | 회원 | 없음 | 200 · `[{"id":31,"label":"A-1","available":true}]` |
| POST /showtimes/{showtimeId}/reservations | 회원 | `{"seatId":31}` | 201 · `{"id":40,"showtimeId":20,"seatId":31}` |
| PUT /me/reservations/{reservationId}/cancellation | 회원 | 없음 | 200 · `{"id":40,"status":"CANCELLED"}` |
| GET /me/reservations | 회원 | 없음 | 200 · `[{"id":40,"status":"RESERVED","performance":{"id":10,"title":"봄 콘서트"},"showtime":{"id":20,"startsAt":"2027-03-06T10:00:00Z"},"seat":{"id":31,"label":"A-1"}}]` |

seatId는 showtime_seats.id다. 목록에 결과가 없으면 200과 빈 배열을 반환한다. 좌석 목록은 좌석 ID 오름차순, 본인 내역은 예매 ID 내림차순으로 반환한다.

가입 비밀번호의 문자 수는 유니코드 코드 포인트 기준으로 계산한다. 8자와 24자는 모두 허용하며 BCrypt 해싱 전에 UTF-8 바이트 길이도 확인한다.

### 실패 응답

오류 본문에는 code가 들어간다. 예매 충돌이면 클라이언트가 좌석을 안내하고 목록을 다시 조회할 수 있도록 회차와 좌석 정보도 제공한다.

| 상태 | code | 조건 |
|---|---|---|
| 400 | INVALID_REQUEST | 필수 값 누락, 빈 문자열, 잘못된 이메일 형식 또는 ID 형식. 가입 비밀번호가 8~24자 범위를 벗어나거나, 영문자·숫자·특수문자 중 빠진 종류가 있거나, UTF-8 인코딩 시 72바이트를 초과함 |
| 401 | INVALID_CREDENTIALS | 이메일과 비밀번호 조합이 일치하지 않음 |
| 401 | AUTHENTICATION_REQUIRED | 회원 전용 요청의 세션이 없거나 만료됨 |
| 404 | RESOURCE_NOT_FOUND | 공연 경로의 공연이 없음. 회차 경로의 회차가 없음. 예매 요청의 좌석이 해당 회차에 없음. 취소 대상이 본인 내역에 없음 |
| 409 | SHOWTIME_STARTED | 회차 시작 시각 또는 이후에 신규 예매 또는 최초 취소를 요청함 |
| 409 | EMAIL_ALREADY_EXISTS | 가입 이메일 중복 |
| 409 | SEAT_ALREADY_RESERVED | 요청 시점에 해당 좌석에 유효한 예매가 이미 존재함 |

```json
{"code":"SEAT_ALREADY_RESERVED","showtimeId":20,"seatId":31,"label":"A-1"}
```

## 1사이클 인수 시나리오

1. 회원 두 명, 공연 한 건, 회차 두 건을 준비하고 각 회차에 A-1 좌석을 등록한다.
2. 비로그인 상태에서 공연 목록·상세·회차는 200, 좌석 조회·예매 요청·본인 내역은 401인지 확인한다.
3. 두 회원이 각각 로그인해 첫 회차 A-1의 available이 true임을 확인한다.
4. 첫 회원이 예매해 201을 받은 뒤 두 번째 회원이 같은 좌석을 요청한다. 두 번째 응답은 위의 409이며, 다시 조회한 좌석의 available은 false다.
5. 첫 회원 내역에 해당 공연·회차·좌석이 한 번만 나오고 두 번째 회원 내역은 빈 배열인지 확인한다.
6. 두 번째 회원이 다른 회차의 A-1을 예매하면 201이어야 한다. 첫 회차 경로에 다른 회차의 좌석 ID를 보내면 404여야 한다.
7. 두 번째 회원이 첫 회원의 예매를 취소하면 404이고 예매는 유지된다.
8. 첫 회원이 회차 시작 전에 취소하고 응답을 받지 못한 상황을 재현한다. 좌석이 다시 예매 가능하고 두 번째 회원이 같은 좌석을 새로 예매하면 201이다.
9. 첫 회원이 원래 예매 ID로 시작 전과 시작 후에 각각 취소를 재요청한다. 두 응답 모두 200과 CANCELLED다. 첫 회원 내역에는 취소 기록이 남고 두 번째 회원의 새 예매는 RESERVED로 유지된다. 여러 건은 예매 최신순으로 표시한다.
10. 회차 시작 시각부터 신규 예매와 RESERVED 건의 최초 취소는 409다. 로그아웃 후 이전 세션으로 본인 예매 조회나 취소를 요청하면 401이다.

### 가입 비밀번호 경계값

각 입력에는 영문자, 숫자, 특수문자 `!`를 포함하고, 나머지 가입 정보는 유효하며 이메일은 중복되지 않는다고 가정한다.

- ASCII 비밀번호는 7자와 25자에서 400, 8자와 24자에서 201을 반환한다.
- 이모지 `😀` 17개 뒤에 `ab1!`를 붙이면 21자·72바이트이므로 201을 반환한다. 여기에 `a`를 하나 더 붙이면 22자·73바이트이므로 400을 반환한다.
