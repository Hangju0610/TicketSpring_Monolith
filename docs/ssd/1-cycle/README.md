# TicketSpring 시스템 설계서 · 1사이클 검토 초안

[1사이클 PRD](../../prd/1-cycle/README.md)의 요구사항을 구현하기 위한 설계다.

## 도메인 모델

회원은 공연을 고른 뒤 특정 회차의 **좌석**을 예매한다. 같은 공연의 토요일 A-1과 일요일 A-1은 독립된 예매 대상이다. [도메인 용어집](../../../CONTEXT.md) · [도메인 관계도](diagrams/domain-model.md) · [HTML 보기](diagrams/domain-model.html)

### 애그리거트 경계

| 루트 | 책임과 참조 |
|---|---|
| 회원 | 예매자를 식별한다. |
| 예매 | 예매 한 건의 생성과 취소를 관리한다. 예매자는 회원 ID로, 예매한 자리는 좌석 ID로 참조한다. |
| 공연 | 회차와 시작 시각을 관리한다. |
| 좌석 | 회차 ID와 좌석명으로 자리를 구별하고 현재 점유 상태를 관리한다. |

네 경계와 ID 참조의 방향은 [애그리거트 다이어그램](diagrams/aggregates.md) · [HTML 보기](diagrams/aggregates.html)에 표시했다.

### 예매 규칙

- 좌석을 선택하는 동안에는 누구도 그 좌석을 점유하지 않는다. 두 회원이 같은 좌석을 선택한 뒤 한 회원이 먼저 예매를 완료하면, 다음 회원의 예매 요청은 거절된다.
- 예매 한 건은 회원 한 명과 좌석 하나를 연결한다. 좌석 하나에 유효한 예매는 최대 한 건이다.

## 데이터 모델

MySQL 8.4와 InnoDB를 사용한다. 모든 테이블은 공통 열 `id`, `created_at`, `updated_at`을 가진다. id는 BIGINT AUTO_INCREMENT 기본 키이고 참조 ID의 자료형도 BIGINT다. 표의 화살표는 논리적 참조를 나타내며 물리 FK 제약은 생성하지 않는다. 생성 열 active_seat_id를 제외한 모든 열은 NOT NULL이다. DATETIME은 UTC로 저장하고 API에서는 UTC를 나타내는 `Z`를 붙인 ISO 8601 문자열로 제공한다.

[DB 스키마 다이어그램](diagrams/db-schema.md) · [HTML 보기](diagrams/db-schema.html)

좌석 하나에는 취소 이력이 여러 건 남을 수 있다. 유효한 예매의 개수는 아래 유일 제약으로 제한한다.

| 테이블 | 공통 열(id, created_at, updated_at) 외의 열 | 관계와 제약 |
|---|---|---|
| members | email VARCHAR(255), password VARCHAR(255) | email UNIQUE. password에는 BCrypt 비밀번호 해시를 저장한다. |
| performances | title VARCHAR(255), description TEXT | 공연 한 건에 여러 회차가 속한다. |
| showtimes | performance_id BIGINT, starts_at DATETIME | performance_id → performances.id. 회차 목록 조회용 INDEX(performance_id, starts_at). |
| seats | showtime_id BIGINT, label VARCHAR(64), occupancy VARCHAR(16) | showtime_id → showtimes.id. UNIQUE(showtime_id, label). occupancy는 AVAILABLE(빈 좌석), OCCUPIED(점유) 중 하나이며 초기값은 AVAILABLE이다. |
| reservations | member_id BIGINT, seat_id BIGINT, status VARCHAR(16), active_seat_id BIGINT (생성 열) | member_id → members.id, seat_id → seats.id. INDEX(member_id, id), INDEX(seat_id), UNIQUE(active_seat_id). |

상태 열에는 각각 허용값을 제한하는 CHECK를 둔다. 예매 상태는 RESERVED와 CANCELLED를 허용한다. MySQL이 다음 식으로 생성 열을 계산한다. RESERVED인 동안만 좌석 ID에 유일 제약이 적용되고, 취소 이력은 여러 건 남는다.

```sql
active_seat_id BIGINT GENERATED ALWAYS AS
    (CASE WHEN status = 'RESERVED' THEN seat_id ELSE NULL END) VIRTUAL,
UNIQUE (active_seat_id)
```

### 조회·예매·취소

- **좌석 목록**은 회차와 좌석만 읽는다. 회차 시작 전이고 점유 상태가 AVAILABLE일 때만 응답의 available이 true다. 본인 예매 내역은 예매에서 좌석·회차·공연을 참조해 조회한다.
- **예매**는 같은 트랜잭션에서 처리한다. 요청 회차와 좌석이 일치하고 시작 전이면 AVAILABLE인 좌석 한 행을 조건부로 OCCUPIED로 바꾼다. 점유에 성공한 요청만 RESERVED 예매를 추가한다. 점유 경쟁에서 지거나 유효한 예매의 유일 제약에 걸리면 409 SEAT_ALREADY_RESERVED를 반환한다.
- **취소**는 본인의 예매 ID로 해당 행을 잠그고 현재 상태를 읽는다. 이미 CANCELLED이면 회차 시각과 관계없이 그대로 반환한다. RESERVED이면 회차 시작 전인지 확인한 뒤 같은 트랜잭션에서 그 예매를 CANCELLED로 바꾸고 해당 좌석 한 행을 OCCUPIED에서 AVAILABLE로 바꾼다.
- 두 변경이 모두 커밋된 뒤 성공을 반환한다. 두 번째 쓰기가 실패하거나 예상한 한 행이 변경되지 않으면 트랜잭션 전체를 롤백한다. [좌석 점유 상태를 저장하는 이유](../../adr/0001-seat-occupancy.md)

## HTTP API

기본 경로는 `/api`다. 본문은 JSON이며 아래 예시는 같은 회원이 공연 10의 회차 20에서 A-1을 예매하는 순서다. 로그인 요청과 아래 표에서 접근이 ‘회원’인 모든 요청에는 가입 이메일과 비밀번호를 각각 `login-email: mina@example.com`, `login-password: example-pw1!` 헤더로 보낸다. 서버는 매 요청에서 두 값을 검증해 회원을 식별한다. 로그아웃할 때는 클라이언트가 자격 증명을 지우고 두 헤더의 전송을 중단한다. 모든 ID는 숫자다.

| 메서드와 경로 | 접근 | 요청 본문 예시 | 성공 상태 및 응답 본문 예시 |
|---|---|---|---|
| POST /members | 공개 | `{"email":"mina@example.com","password":"example-pw1!"}` | 201 · `{"id":1}` |
| POST /login | 회원 | 없음 | 204 · 빈 본문 |
| GET /performances | 공개 | 없음 | 200 · `[{"id":10,"title":"봄 콘서트"}]` |
| GET /performances/{performanceId} | 공개 | 없음 | 200 · `{"id":10,"title":"봄 콘서트","description":"봄 정기 공연"}` |
| GET /performances/{performanceId}/showtimes | 공개 | 없음 | 200 · `[{"id":20,"startsAt":"2027-03-06T10:00:00Z"}]` |
| GET /showtimes/{showtimeId}/seats | 회원 | 없음 | 200 · `[{"id":31,"label":"A-1","available":true}]` |
| POST /showtimes/{showtimeId}/reservations | 회원 | `{"seatId":31}` | 201 · `{"id":40,"showtimeId":20,"seatId":31}` |
| PUT /me/reservations/{reservationId}/cancellation | 회원 | 없음 | 200 · `{"id":40,"status":"CANCELLED"}` |
| GET /me/reservations | 회원 | 없음 | 200 · `[{"id":40,"status":"RESERVED","performance":{"id":10,"title":"봄 콘서트"},"showtime":{"id":20,"startsAt":"2027-03-06T10:00:00Z"},"seat":{"id":31,"label":"A-1"}}]` |

seatId는 seats.id다. 목록에 결과가 없으면 200과 빈 배열을 반환한다. 좌석 목록은 좌석 ID 오름차순, 본인 내역은 예매 ID 내림차순으로 반환한다.

가입 비밀번호의 문자 수는 유니코드 코드 포인트 기준으로 계산한다. 8자와 24자는 모두 허용하며 BCrypt 해싱 전에 UTF-8 바이트 길이도 확인한다.

### 실패 응답

오류 본문에는 code가 들어간다. 예매 충돌이면 클라이언트가 좌석을 안내하고 목록을 다시 조회할 수 있도록 회차와 좌석 정보도 제공한다.

| 상태 | code | 조건 |
|---|---|---|
| 400 | INVALID_REQUEST | 요청 본문의 필수 값 누락, 빈 문자열, 잘못된 이메일 형식 또는 ID 형식. 가입 비밀번호가 8~24자 범위를 벗어나거나, 영문자·숫자·특수문자 중 빠진 종류가 있거나, UTF-8 인코딩 시 72바이트를 초과함 |
| 401 | INVALID_CREDENTIALS | 이메일과 비밀번호 조합이 일치하지 않음 |
| 401 | AUTHENTICATION_REQUIRED | 로그인 또는 회원 전용 요청에서 인증 헤더가 하나라도 누락되거나 비어 있음 |
| 404 | RESOURCE_NOT_FOUND | 공연 경로의 공연이 없음. 회차 경로의 회차가 없음. 예매 요청의 좌석이 해당 회차에 없음. 취소 대상이 본인 내역에 없음 |
| 409 | SHOWTIME_STARTED | 회차 시작 시각 또는 이후에 신규 예매 또는 최초 취소를 요청함 |
| 409 | EMAIL_ALREADY_EXISTS | 가입 이메일 중복 |
| 409 | SEAT_ALREADY_RESERVED | 요청 시점에 해당 좌석에 유효한 예매가 이미 존재함 |

```json
{"code":"SEAT_ALREADY_RESERVED","showtimeId":20,"seatId":31,"label":"A-1"}
```

## API 검증 시나리오

1. 회원 두 명, 공연 한 건, 회차 두 건을 준비하고 각 회차에 A-1 좌석을 등록한다.
2. 비로그인 상태에서 공연 목록·상세·회차는 200, 좌석 조회·예매 요청·본인 내역은 401인지 확인한다.
3. 두 회원이 각각 로그인해 첫 회차 A-1의 available이 true임을 확인한다.
4. 첫 회원이 예매해 201을 받은 뒤 두 번째 회원이 같은 좌석을 요청한다. 두 번째 응답은 위의 409이며, 다시 조회한 좌석의 available은 false다.
5. 첫 회원 내역에 해당 공연·회차·좌석이 한 번만 나오고 두 번째 회원 내역은 빈 배열인지 확인한다.
6. 두 번째 회원이 다른 회차의 A-1을 예매하면 201이어야 한다. 첫 회차 경로에 다른 회차의 좌석 ID를 보내면 404여야 한다.
7. 두 번째 회원이 첫 회원의 예매를 취소하면 404이고 예매는 유지된다.
8. 첫 회원이 회차 시작 전에 취소하고 응답을 받지 못한 상황을 재현한다. 좌석이 다시 예매 가능하고 두 번째 회원이 같은 좌석을 새로 예매하면 201이다.
9. 첫 회원이 원래 예매 ID로 시작 전과 시작 후에 각각 취소를 재요청한다. 두 응답 모두 200과 CANCELLED다. 첫 회원 내역에는 취소 기록이 남고 두 번째 회원의 새 예매는 RESERVED로 유지된다. 여러 건은 예매 최신순으로 표시한다.
10. 회차 시작 시각부터 신규 예매와 RESERVED 건의 최초 취소는 409다. 로그아웃 후 인증 헤더 없이 본인 예매 조회나 취소를 요청하면 401이다.

### 동시 예매와 재요청의 DB 검증

시작 전 회차의 빈 A-1에 두 회원이 각자의 인증 헤더로 별도 트랜잭션에서 동시에 예매 요청을 보낸다. 각 단계의 응답을 받은 뒤 별도 트랜잭션에서 같은 좌석 ID로 두 테이블을 읽어 아래 값을 확인한다.

| 단계 | 기대 응답 | 좌석 점유 | 해당 좌석의 예매 기록 |
|---|---|---|---|
| 동시 예매 | 201 한 건, 409 SEAT_ALREADY_RESERVED 한 건 | OCCUPIED | 성공 회원의 RESERVED 한 건 |
| 성공 회원이 최초 취소 | 200 CANCELLED | AVAILABLE | 최초 예매 CANCELLED 한 건, RESERVED 0건 |
| 다른 회원이 재예매 | 201 | OCCUPIED | 최초 예매 CANCELLED, 새 예매 RESERVED |
| 최초 예매 ID로 취소 재전송 | 200 CANCELLED | OCCUPIED | 두 예매의 ID·회원·상태 모두 직전 단계와 동일 |

좌석 점유 직후 예매 저장이 실패하는 경우에도 확인한다. 롤백 후 좌석은 AVAILABLE이고 새 예매 기록은 없어야 한다.

### 가입 비밀번호 경계값

각 입력에는 영문자, 숫자, 특수문자 `!`를 포함하고, 나머지 가입 정보는 유효하며 이메일은 중복되지 않는다고 가정한다.

- ASCII 비밀번호는 7자와 25자에서 400, 8자와 24자에서 201을 반환한다.
- 이모지 `😀` 17개 뒤에 `ab1!`를 붙이면 21자·72바이트이므로 201을 반환한다. 여기에 `a`를 하나 더 붙이면 22자·73바이트이므로 400을 반환한다.
