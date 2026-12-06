# 1사이클 도메인 관계도

아래 그림은 활성 예매를 기준으로 읽는다. 회원은 여러 회차 좌석을 예매할 수 있고, 회차 좌석 하나에는 활성 예매가 최대 한 건 존재한다.

```mermaid
classDiagram
    class Member["회원"]
    class Performance["공연"]
    class Showtime["회차"]
    class ShowtimeSeat["회차 좌석"]
    class Reservation["활성 예매"]
    Performance "1" -- "0..*" Showtime : 편성
    Showtime "1" -- "0..*" ShowtimeSeat : 배정
    Member "1" -- "0..*" Reservation : 보유
    ShowtimeSeat "1" -- "0..1" Reservation : 점유 관계
```
