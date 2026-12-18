package com.blanketrun.user;

import java.util.List;
import java.util.Optional;

public interface UserRepository {

    User saveWithUniqueEmail(User user);

    User save(User user);

    Optional<User> findById(String userId);

    Optional<User> findByEmail(String email);

    List<User> findByGeohash4(String geohash4);

    List<User> findAllActive();
}
