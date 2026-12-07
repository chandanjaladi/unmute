package com.unmute.repository;

import com.unmute.model.Payout;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Reads and saves companions' transfers to their bank. Spring Data writes the implementation. */
public interface PayoutRepository extends JpaRepository<Payout, Long> {

    /**
     * Every transfer a companion has made.
     *
     * @param listener the companion
     * @return their transfers, newest first
     */
    List<Payout> findByListenerOrderByCreatedAtDesc(User listener);

    /**
     * How much a companion has transferred out in total.
     *
     * @param listener the companion
     * @return the total in cents; 0 if they've never transferred
     */
    @Query("select coalesce(sum(p.amountCents), 0) from Payout p where p.listener = :listener")
    long totalPaidOut(@Param("listener") User listener);
}
