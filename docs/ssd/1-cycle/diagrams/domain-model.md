# 1사이클 도메인 관계도

[새 다이어그램 열기 (HTML)](domain-model.html)

```mermaid
classDiagram
    class member["회원"]
    class performance["공연"]
    class showtime["회차"]
    class seat["좌석"]
    class reservation["예매"]
    performance "1" *-- "0..*" showtime : 편성
    seat "0..*" --> "1" showtime : 소속 회차
    reservation "0..*" --> "1" member : 예매자
    reservation "0..*" --> "1" seat : 예매한 좌석
```

좌석 하나에 유효한 예매는 최대 한 건이다. 같은 공연의 토요일 A-1과 일요일 A-1은 서로 다른 좌석이므로 각각 예매할 수 있다.
