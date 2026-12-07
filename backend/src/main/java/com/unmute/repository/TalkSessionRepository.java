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

public interface TalkSessionRepository extends JpaRepository<TalkSession, Long> {

    /** Sessions you booked or listened to, newest first. */
    @Query("""
            select s from TalkSession s
            where s.owner = :user or s.listener = :user
            order by s.requestedAt desc""")
    List<TalkSession> findHistory(@Param("user") User user);

    @Query("""
            select count(s) > 0 from TalkSession s
            where s.owner = :owner and s.status in (com.unmute.model.SessionStatus.WAITING,
                                                    com.unmute.model.SessionStatus.ACTIVE)""")
    boolean hasOpenSession(@Param("owner") User owner);

    List<TalkSession> findByListenerAndStatus(User listener, SessionStatus status);

    /** Has this talker finished a session with this companion before? */
    boolean existsByOwnerAndListenerAndStatus(User owner, User listener, SessionStatus status);

    /** Requests a companion may take: asked for them by name, or open and in a language they speak. */
    @Query("""
            select s from TalkSession s
            where s.status = com.unmute.model.SessionStatus.WAITING
              and s.ownerSeenAt >= :freshSince
              and ((s.requestedListener = :me and (s.requestDeclined is null or s.requestDeclined = false))
                   or (s.requestedListener is null and s.language in :languages))
            order by s.requestedAt""")
    List<TalkSession> findRequestsFor(@Param("me") User me,
                                      @Param("languages") Collection<String> languages,
                                      @Param("freshSince") Instant freshSince);

    /** Requests made for this companion by name, which they see even while away. */
    @Query("""
            select s from TalkSession s
            where s.status = com.unmute.model.SessionStatus.WAITING
              and s.ownerSeenAt >= :freshSince
              and s.requestedListener = :me and (s.requestDeclined is null or s.requestDeclined = false)
            order by s.requestedAt""")
    List<TalkSession> findDirectRequestsFor(@Param("me") User me, @Param("freshSince") Instant freshSince);

    /** Finished sessions a companion listened to, newest first: what they earned from. */
    @Query("""
            select s from TalkSession s
            where s.listener = :listener and s.status = com.unmute.model.SessionStatus.ENDED
            order by s.endedAt desc""")
    List<TalkSession> findEarnings(@Param("listener") User listener);

    @Query("""
            select coalesce(sum(s.companionEarningsCents), 0) from TalkSession s
            where s.listener = :listener and s.status = com.unmute.model.SessionStatus.ENDED""")
    long totalEarned(@Param("listener") User listener);

    /** Requests whose talker stopped watching: nobody is there to connect to. */
    @Query("""
            select s from TalkSession s
            where s.status = com.unmute.model.SessionStatus.WAITING and s.ownerSeenAt < :freshSince""")
    List<TalkSession> findAbandoned(@Param("freshSince") Instant freshSince);

    /** Takes a waiting session for a companion. Only one companion can win: 1 if this one did. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TalkSession s
            set s.listener = :listener, s.status = com.unmute.model.SessionStatus.ACTIVE, s.connectedAt = :now
            where s.id = :id and s.status = com.unmute.model.SessionStatus.WAITING""")
    int claim(@Param("id") Long id, @Param("listener") User listener, @Param("now") Instant now);
}
