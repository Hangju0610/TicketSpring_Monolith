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

예매의 두 참조는 reservations.member_id와 reservations.showtime_seat_id에 저장한다. 회차와 공연은 해당 좌석의 showtime_id와 회차의 performance_id를 따라 조회한다. 관계선의 예매 건수에는 소프트 삭제된 기록도 포함된다.
