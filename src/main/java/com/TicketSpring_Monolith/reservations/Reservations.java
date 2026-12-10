package com.TicketSpring_Monolith.reservations;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "reservations")
public class Reservations {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column
    private Long refMemberId;

    @Column
    private Long refSeatId;

    @Column
    private Instant createdAt;

    @Column
    private Instant updatedAt;
}
