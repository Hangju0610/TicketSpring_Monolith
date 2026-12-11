# 1사이클 애그리거트

[새 다이어그램 열기 (HTML)](aggregates.html)

각 상자는 하나의 애그리거트다. 실선은 공연 내부의 소속 관계이고, 점선은 애그리거트 사이의 ID 참조다.

```mermaid
flowchart LR
    subgraph members["회원 애그리거트"]
        M["회원 (루트)"]
    end
    subgraph reservations["예매 애그리거트"]
        R["예매 (루트)"]
    end
    subgraph performances["공연 애그리거트"]
        P["공연 (루트)"] --> T["회차"]
    end
    subgraph seats["좌석 애그리거트"]
        S["좌석 (루트)"]
    end
    S -.->|회차 ID| T
    R -.->|예매자 · 회원 ID| M
    R -.->|예매한 좌석 · 좌석 ID| S
```
