package com.TicketSpring_Monolith.seats;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "seats")
public class Seat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column
    private Long refShowtimeId;

    @Column(nullable = false)
    private String label;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;
}
