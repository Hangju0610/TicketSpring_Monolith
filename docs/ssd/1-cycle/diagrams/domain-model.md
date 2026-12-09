# 1사이클 도메인 관계도

```mermaid
classDiagram
    class Member["회원"]
    class Performance["공연"]
    class Showtime["회차"]
    class ShowtimeSeat["회차 좌석"]
    class Reservation["예매"]
    Performance "1" *-- "0..*" Showtime : 편성
    ShowtimeSeat "0..*" --> "1" Showtime : 소속 회차
    Reservation "0..*" --> "1" Member : 예매자
    Reservation "0..*" --> "1" ShowtimeSeat : 예매한 좌석
```

회차 좌석 하나에 유효한 예매는 최대 한 건이다. 같은 공연의 토요일 A-1과 일요일 A-1은 서로 다른 회차 좌석이므로 각각 예매할 수 있다.
