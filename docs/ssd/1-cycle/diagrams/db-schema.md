# 1사이클 DB 스키마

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
