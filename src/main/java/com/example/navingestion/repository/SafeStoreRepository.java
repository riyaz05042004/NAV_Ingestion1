package com.example.navingestion.repository;

import com.example.navingestion.entity.SafeStore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SafeStoreRepository extends JpaRepository<SafeStore, Long> {
    boolean existsByS3Key(String s3Key);
}