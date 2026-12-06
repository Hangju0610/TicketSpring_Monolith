# TicketSpring 시스템 설계서 · 1사이클 검토 초안

[README](../README.md)의 첫 예매 흐름과 [프로젝트 목표](Goal.md)를 기준으로 한다. 한 회원이 한 번에 한 좌석을 예매하며 성공 즉시 본인 내역에 표시한다. 공연, 회차, 좌석은 미리 등록한 데이터를 사용한다.

## 데이터 모델

MySQL 8.4와 InnoDB를 사용한다. 모든 테이블은 소프트 삭제를 사용한다. 공통 열 `deleted_at DATETIME NULL DEFAULT NULL`이 NULL이면 활성 상태이며, 삭제 시 해당 행에 UTC 시각을 기록한다. 나머지 열은 NOT NULL이고 각 테이블의 id는 BIGINT AUTO_INCREMENT 기본 키다. 외래 키의 자료형은 BIGINT다. DATETIME은 UTC로 저장하고 API에서는 오프셋을 포함한 ISO 8601 문자열로 제공한다.

```mermaid
erDiagram
    performances ||..o{ showtimes : "회차 편성"
    showtimes ||..o{ showtime_seats : "좌석 배정"
    members ||..o{ reservations : "예매"
    showtime_seats ||..o{ reservations : "예매 대상"

    members {
        BIGINT id PK
        VARCHAR(255) email UK
        VARCHAR(255) password
        VARCHAR(255) name
        DATETIME created_at
        DATETIME updated_at
        DATETIME deleted_at "NULL 허용"
    }
    performances {
        BIGINT id PK
        VARCHAR(255) title
        TEXT description
        DATETIME deleted_at "NULL 허용"
    }
    showtimes {
        BIGINT id PK
        BIGINT performance_id FK
        DATETIME starts_at
        DATETIME deleted_at "NULL 허용"
    }
    showtime_seats {
        BIGINT id PK
        BIGINT showtime_id FK
        VARCHAR(64) label
        DATETIME deleted_at "NULL 허용"
    }
    reservations {
        BIGINT id PK
        BIGINT member_id FK
        BIGINT showtime_seat_id FK
        DATETIME created_at
        DATETIME deleted_at "NULL 허용"
    }
```

관계선은 1사이클 DB의 제약을 나타낸다. 좌석당 활성 예매는 업무상 최대 한 건이지만, 현재 설계에서 reservations.showtime_seat_id에는 일반 인덱스만 있어 DB는 여러 건을 허용한다.

| 테이블 | 공통 열(id, deleted_at) 외의 열 | 관계와 제약 |
|---|---|---|
| members | email VARCHAR(255), password VARCHAR(255), name VARCHAR(255), created_at DATETIME, updated_at DATETIME | email UNIQUE. 기존 [Member 엔티티](../src/main/java/com/TicketSpring_Monolith/member/Member.java)의 password에는 비밀번호 해시를 저장한다. |
| performances | title VARCHAR(255), description TEXT | 공연 한 건에 여러 회차가 속한다. |
| showtimes | performance_id BIGINT, starts_at DATETIME | performance_id → performances.id. 회차 목록 조회용 INDEX(performance_id, starts_at). |
| showtime_seats | showtime_id BIGINT, label VARCHAR(64) | showtime_id → showtimes.id. UNIQUE(showtime_id, label). 같은 좌석명도 회차가 다르면 독립적으로 판매한다. |
| reservations | member_id BIGINT, showtime_seat_id BIGINT, created_at DATETIME | member_id → members.id, showtime_seat_id → showtime_seats.id. INDEX(member_id, id), INDEX(showtime_seat_id). |

### 소프트 삭제와 조회

- 회원의 이메일 유일 제약은 삭제 후에도 유지한다. 삭제된 회원은 로그인할 수 없으며 기존 세션으로도 회원 전용 API를 이용할 수 없다.
- 공연·회차·좌석 목록에는 해당 행과 상위 행이 모두 활성인 항목만 표시한다. 공연 상세, 회차별 좌석 조회, 예매 요청에서 대상이나 상위 행이 삭제됐으면 404를 반환한다. 상위 행을 삭제할 때 하위 행의 삭제 시각은 변경하지 않는다.
- 좌석 조회와 예매 요청은 해당 좌석에 활성 예매가 있는지 확인한다. 활성 예매가 있으면 available은 false이고 예매 요청에는 409를 반환한다. 예매를 삭제하면 활성 상태의 공연·회차·좌석에 한해 다시 예매할 수 있다. 예매 성공 시 트랜잭션 안에서 새 예매 한 건을 저장하고 커밋 후 응답한다.
- 본인 내역은 세션 회원의 활성 예매를 조회한다. 연결된 좌석·회차·공연은 삭제 시각과 관계없이 조인하므로 기존 예매의 상세 정보를 계속 표시할 수 있다.

1사이클의 중복 확인은 순차 요청을 대상으로 한다. 두 트랜잭션이 동시에 빈 좌석을 읽으면 둘 다 저장할 수 있다. 2사이클에서 잠금 또는 유일 제약을 결정하고 동시 요청으로 검증한다. 결제와 판매 시작 시각은 각각 3·4사이클에서 도입한다.

## HTTP API

기본 경로는 `/api`다. 본문은 JSON이며 아래 예시는 같은 회원이 공연 10의 회차 20에서 A-1을 예매하는 순서다. 로그인 성공 시 서버가 HttpOnly 속성의 JSESSIONID 쿠키를 발급한다. 이후 회원 전용 요청에는 이 쿠키를 보낸다. 모든 ID는 숫자다.

| 메서드와 경로 | 접근 | 요청 본문 예시 | 성공 상태 및 응답 본문 예시 |
|---|---|---|---|
| POST /members | 공개 | `{"email":"mina@example.com","password":"example-password","name":"민아"}` | 201 · `{"id":1,"name":"민아"}` |
| POST /sessions | 공개 | `{"email":"mina@example.com","password":"example-password"}` | 204 · 빈 본문, Set-Cookie로 세션 발급 |
| GET /performances | 공개 | 없음 | 200 · `[{"id":10,"title":"봄 콘서트"}]` |
| GET /performances/{performanceId} | 공개 | 없음 | 200 · `{"id":10,"title":"봄 콘서트","description":"봄 정기 공연"}` |
| GET /performances/{performanceId}/showtimes | 공개 | 없음 | 200 · `[{"id":20,"startsAt":"2027-03-06T19:00:00+09:00"}]` |
| GET /showtimes/{showtimeId}/seats | 회원 | 없음 | 200 · `[{"id":31,"label":"A-1","available":true}]` |
| POST /showtimes/{showtimeId}/reservations | 회원 | `{"seatId":31}` | 201 · `{"id":40,"showtimeId":20,"seatId":31}` |
| GET /me/reservations | 회원 | 없음 | 200 · `[{"id":40,"performance":{"id":10,"title":"봄 콘서트"},"showtime":{"id":20,"startsAt":"2027-03-06T19:00:00+09:00"},"seat":{"id":31,"label":"A-1"}}]` |

seatId는 showtime_seats.id다. 목록에 결과가 없으면 200과 빈 배열을 반환한다. 본인 내역은 예매 ID 내림차순으로 반환한다.

### 실패 응답

오류 본문에는 code가 들어간다. 예매 충돌이면 클라이언트가 좌석을 안내하고 목록을 다시 조회할 수 있도록 회차와 좌석 정보도 제공한다.

| 상태 | code | 조건 |
|---|---|---|
| 400 | INVALID_REQUEST | 필수 값 누락, 빈 문자열, 잘못된 이메일 형식 또는 ID 형식 |
| 401 | INVALID_CREDENTIALS | 활성 회원의 이메일과 비밀번호 조합이 일치하지 않음 |
| 401 | AUTHENTICATION_REQUIRED | 회원 전용 요청의 세션이 없거나 만료됐거나 회원이 삭제됨 |
| 404 | RESOURCE_NOT_FOUND | 경로의 공연·회차가 없거나 요청한 좌석이 해당 회차에 없음. 대상 또는 상위 행이 삭제된 경우 포함 |
| 409 | EMAIL_ALREADY_EXISTS | 가입 이메일 중복(삭제된 회원 포함) |
| 409 | SEAT_ALREADY_RESERVED | 요청 시점에 해당 좌석의 활성 예매가 이미 존재함 |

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

### 소프트 삭제 인수 시나리오

각 시나리오는 활성 회원과 예매 한 건이 있는 독립된 데이터에서 시작한다.

1. 예매를 삭제하면 본인 내역에서 사라지고 좌석의 available은 true가 된다. 다른 회원이 같은 좌석을 요청하면 201이며, 해당 좌석에는 기존 삭제 기록과 새 활성 예매가 각각 한 건씩 있다.
2. 공연·회차·좌석을 각각 별도 사례에서 삭제한다. 삭제한 항목은 목록에서 사라지고 해당 좌석 예매 요청은 404다. 본인 내역에는 기존 예매의 공연·회차·좌석이 모두 표시된다.
3. 회원을 삭제한 뒤 같은 이메일로 가입하면 409다. 기존 자격 증명으로 로그인하거나 기존 세션으로 본인 내역을 조회하면 401이다.
