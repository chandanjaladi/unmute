package com.unmute.repository;

import com.unmute.model.Report;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Reads and saves reports. Spring Data writes the implementation. */
public interface ReportRepository extends JpaRepository<Report, Long> {

    /**
     * Reports in one status, for the admin review page.
     *
     * @param status the status
     * @return the reports, oldest first, so whatever has waited longest is first
     */
    List<Report> findByStatusOrderByCreatedAtAsc(Report.Status status);

    /**
     * Checks whether someone already reported a session.
     *
     * @param reporter who would be reporting
     * @param session  the session
     * @return true if they already did
     */
    boolean existsByReporterAndSession(User reporter, TalkSession session);

    /**
     * How many times an account has been reported, to give admins context.
     *
     * @param reported the account
     * @return the number of reports against it
     */
    long countByReported(User reported);
}
