package com.unmute.repository;

import com.unmute.model.PushSubscription;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Reads and saves push subscriptions. Spring Data writes the implementation. */
public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    /**
     * Every browser subscribed for an account.
     *
     * @param user the account
     * @return its subscriptions
     */
    List<PushSubscription> findByUser(User user);

    /**
     * Finds a subscription by its push service address.
     *
     * @param endpoint the address
     * @return the subscription, or empty if there is none
     */
    Optional<PushSubscription> findByEndpoint(String endpoint);
}
