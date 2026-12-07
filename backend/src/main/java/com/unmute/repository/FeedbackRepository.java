package com.unmute.repository;

import com.unmute.model.Feedback;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/** Reads and saves session feedback. Spring Data writes the implementation. */
public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    /**
     * The feedback someone gave on a session.
     *
     * @param session the session
     * @param author  who gave it
     * @return their feedback, or empty if they haven't given any
     */
    Optional<Feedback> findBySessionAndAuthor(TalkSession session, User author);

    /**
     * A companion's average rating from the people they listened to.
     *
     * @param listener the companion
     * @return the average, or null if nobody has rated them yet
     */
    @Query("select avg(f.rating) from Feedback f where f.fromTalker = true and f.session.listener = :listener")
    Double averageForCompanion(@Param("listener") User listener);

    /**
     * How many ratings a companion has from the people they listened to.
     *
     * @param listener the companion
     * @return the number of ratings
     */
    @Query("select count(f) from Feedback f where f.fromTalker = true and f.session.listener = :listener")
    long countForCompanion(@Param("listener") User listener);
}
