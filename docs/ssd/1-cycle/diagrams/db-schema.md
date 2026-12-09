# 1사이클 DB 스키마

```mermaid
erDiagram
    performances ||..o{ showtimes : "회차 편성"
    showtimes ||..o{ showtime_seats : "좌석 배정"
    reservations }o..|| members : "예매자 참조"
    reservations }o..|| showtime_seats : "예매한 좌석 참조"

    members {
        BIGINT id PK
        VARCHAR(255) email UK
        VARCHAR(255) password
        DATETIME created_at
        DATETIME updated_at
    }
    performances {
        BIGINT id PK
        VARCHAR(255) title
        TEXT description
        DATETIME created_at
        DATETIME updated_at
    }
    showtimes {
        BIGINT id PK
        BIGINT performance_id FK
        DATETIME starts_at
        DATETIME created_at
        DATETIME updated_at
    }
    showtime_seats {
        BIGINT id PK
        BIGINT showtime_id FK
        VARCHAR(64) label
        VARCHAR(16) occupancy
        DATETIME created_at
        DATETIME updated_at
    }
    reservations {
        BIGINT id PK
        BIGINT member_id FK
        BIGINT showtime_seat_id FK
        VARCHAR(16) status
        BIGINT active_showtime_seat_id UK "생성 열"
        DATETIME created_at
        DATETIME updated_at
    }
```

점선은 비식별 관계다. 자식 테이블은 부모의 id를 외래 키로만 참조하고 자신의 기본 키에는 포함하지 않는다.

예매의 두 참조는 reservations.member_id와 reservations.showtime_seat_id에 저장한다. 회차와 공연은 해당 좌석의 showtime_id와 회차의 performance_id를 따라 조회한다. 취소 이력을 포함하므로 좌석에는 여러 예매가 연결된다. 생성 열의 유일 제약으로 RESERVED 예매는 좌석당 최대 한 건이다.
