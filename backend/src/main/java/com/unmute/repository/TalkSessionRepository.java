package com.unmute.repository;

import com.unmute.model.TalkSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TalkSessionRepository extends JpaRepository<TalkSession, Long> {

    List<TalkSession> findByOwnerUsernameOrderByStartedAtDesc(String username);

    Optional<TalkSession> findByIdAndOwnerUsername(Long id, String username);
}
