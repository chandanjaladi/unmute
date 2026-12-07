package com.unmute.repository;

import com.unmute.model.SessionStatus;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** Reads and saves talk sessions, including the queries behind matching and earnings. */
public interface TalkSessionRepository extends JpaRepository<TalkSession, Long> {

    /**
     * Every session a person booked or listened to.
     *
     * @param user the person
     * @return their sessions, newest first
     */
    @Query("""
            select s from TalkSession s
            where s.owner = :user or s.listener = :user
            order by s.requestedAt desc""")
    List<TalkSession> findHistory(@Param("user") User user);

    /**
     * Checks whether a talker already has a session waiting or running.
     *
     * @param owner the talker
     * @return true if they have one open
     */
    @Query("""
            select count(s) > 0 from TalkSession s
            where s.owner = :owner and s.status in (com.unmute.model.SessionStatus.WAITING,
                                                    com.unmute.model.SessionStatus.ACTIVE)""")
    boolean hasOpenSession(@Param("owner") User owner);

    /**
     * A companion's sessions in one status, such as the one they're in now.
     *
     * @param listener the companion
     * @param status   the status to match
     * @return the matching sessions
     */
    List<TalkSession> findByListenerAndStatus(User listener, SessionStatus status);

    /**
     * Checks whether a talker has finished a session with a companion before, which is what
     * allows asking for that companion again.
     *
     * @param owner    the talker
     * @param listener the companion
     * @param status   the status to match, normally {@link SessionStatus#ENDED}
     * @return true if there is such a session
     */
    boolean existsByOwnerAndListenerAndStatus(User owner, User listener, SessionStatus status);

    /**
     * Requests a companion may take: ones asked for them by name (and not declined), and open
     * ones in a language they speak. Only requests whose talker is still watching are included, and
     * never from someone either of them has blocked.
     *
     * @param me         the companion
     * @param languages  the languages they listen in; must not be empty
     * @param freshSince a talker who last checked in before this has left
     * @return the requests, oldest first, so whoever has waited longest is first
     */
    @Query("""
            select s from TalkSession s
            where s.status = com.unmute.model.SessionStatus.WAITING
              and s.ownerSeenAt >= :freshSince
              and ((s.requestedListener = :me and (s.requestDeclined is null or s.requestDeclined = false))
                   or (s.requestedListener is null and s.language in :languages))
              and not exists (select b from Block b
                              where (b.blocker = s.owner and b.blocked = :me) or (b.blocker = :me and b.blocked = s.owner))
            order by s.requestedAt""")
    List<TalkSession> findRequestsFor(@Param("me") User me,
                                      @Param("languages") Collection<String> languages,
                                      @Param("freshSince") Instant freshSince);

    /**
     * Requests made for a companion by name and not declined. They see these even while away.
     *
     * @param me         the companion
     * @param freshSince a talker who last checked in before this has left
     * @return the requests, oldest first
     */
    @Query("""
            select s from TalkSession s
            where s.status = com.unmute.model.SessionStatus.WAITING
              and s.ownerSeenAt >= :freshSince
              and s.requestedListener = :me and (s.requestDeclined is null or s.requestDeclined = false)
              and not exists (select b from Block b
                              where (b.blocker = s.owner and b.blocked = :me) or (b.blocker = :me and b.blocked = s.owner))
            order by s.requestedAt""")
    List<TalkSession> findDirectRequestsFor(@Param("me") User me, @Param("freshSince") Instant freshSince);

    /**
     * Finished sessions a companion listened to: what they earned from.
     *
     * @param listener the companion
     * @return the sessions, most recently ended first
     */
    @Query("""
            select s from TalkSession s
            where s.listener = :listener and s.status = com.unmute.model.SessionStatus.ENDED
            order by s.endedAt desc""")
    List<TalkSession> findEarnings(@Param("listener") User listener);

    /**
     * How much a companion has earned in total across finished sessions.
     *
     * @param listener the companion
     * @return the total in cents; 0 if nothing yet
     */
    @Query("""
            select coalesce(sum(s.companionEarningsCents), 0) from TalkSession s
            where s.listener = :listener and s.status = com.unmute.model.SessionStatus.ENDED""")
    long totalEarned(@Param("listener") User listener);

    /**
     * Requests whose talker stopped checking in, so there's nobody left to connect to.
     *
     * @param freshSince a talker who last checked in before this has left
     * @return the abandoned requests
     */
    @Query("""
            select s from TalkSession s
            where s.status = com.unmute.model.SessionStatus.WAITING and s.ownerSeenAt < :freshSince""")
    List<TalkSession> findAbandoned(@Param("freshSince") Instant freshSince);

    /**
     * Takes a waiting session for a companion in a single update, so when two companions accept
     * at the same moment only one of them gets it.
     *
     * @param id       the session
     * @param listener the companion taking it
     * @param now      the time to record as when they joined
     * @return 1 if this companion got the session, 0 if it was no longer waiting
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TalkSession s
            set s.listener = :listener, s.status = com.unmute.model.SessionStatus.ACTIVE, s.connectedAt = :now
            where s.id = :id and s.status = com.unmute.model.SessionStatus.WAITING""")
    int claim(@Param("id") Long id, @Param("listener") User listener, @Param("now") Instant now);
}
