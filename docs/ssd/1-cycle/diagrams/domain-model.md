# 1사이클 도메인 관계도

```mermaid
classDiagram
    class Member["회원"]
    class Performance["공연"]
    class Showtime["회차"]
    class ShowtimeSeat["회차 좌석"]
    class Reservation["예매"]
    Performance "1" *-- "0..*" Showtime : 편성
    Showtime "1" *-- "0..*" ShowtimeSeat : 배정
    Reservation "0..*" --> "1" Member : 예매자
    Reservation "0..*" --> "1" ShowtimeSeat : 예매한 좌석
```

회차 좌석 한 자리에 여러 예매 기록이 시간에 따라 쌓일 수 있다. 이 중 좌석을 점유하는 활성 예매는 최대 한 건이다. 예를 들어 토요일 A-1의 예매가 삭제된 뒤 다른 회원이 그 자리를 예매하면, 두 예매는 같은 회차 좌석을 참조하고 두 번째 예매만 활성이다.
