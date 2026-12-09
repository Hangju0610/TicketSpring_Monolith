package com.TicketSpring_Monolith.reservations;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "reservations")
public class Reservations {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "members_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Long refMemberId;

    @ManyToOne()
    @JoinColumn(name = "showtime_seats_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Long refShowtimeSeatId;

    @Column
    private Instant createdAt;

    @Column
    private Instant updatedAt;
}
